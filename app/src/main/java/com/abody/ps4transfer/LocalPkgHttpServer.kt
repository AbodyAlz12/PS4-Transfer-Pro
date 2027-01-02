package com.abody.ps4transfer

import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStream
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.TreeMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Small LAN HTTP server used only while PS4 Remote Package Installer fetches
 * one selected PKG from this phone. Supports HEAD and single-byte-range GETs.
 */
class LocalPkgHttpServer(
    private val fileName: String,
    private val fileSize: Long,
    private val openFile: (Long, Long) -> InputStream,
    private val onProgress: (Long, Long, Double, Double) -> Unit,
    private val onComplete: () -> Unit,
    private val onStopped: () -> Unit,
    private val onDiagnostic: (String, Throwable?, String) -> Unit = { _, _, _ -> },
    private val onFirstRange: () -> Unit = {}
) : Closeable {
    private val server = ServerSocket()
    private val workers = Executors.newFixedThreadPool(8) { runnable ->
        Thread(runnable, "pkg-http-client").apply { isDaemon = true }
    }
    private val progressTicker = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "pkg-progress-ticker").apply { isDaemon = true }
    }
    @Volatile private var serverStartedAt = 0L
    private val firstWireByteAt = java.util.concurrent.atomic.AtomicLong(0L)
    private val wireBytesTransferred = java.util.concurrent.atomic.AtomicLong(0L)
    private val lastWireSampleBytes = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile private var lastWireSampleAt = 0L
    private val rangeRequestCount = java.util.concurrent.atomic.AtomicLong(0L)
    private val firstRangeReported = java.util.concurrent.atomic.AtomicBoolean(false)
    private val coverage = TreeMap<Long, Long>()
    private val coverageLock = java.lang.Object()
    private val pauseLock = java.lang.Object()
    private val sourceInitLock = Any()
    @Volatile private var sharedSource: java.io.FileInputStream? = null
    private val activeSockets = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()
    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var lastActivity = System.currentTimeMillis()
    @Volatile private var completedAt = 0L
    @Volatile private var completionReported = false
    @Volatile private var stoppedReported = false
    @Volatile private var latestProgressBytes = 0L
    private val token = java.util.UUID.randomUUID().toString().replace("-", "")
    val requestPath: String = "/pkg/" + token + "/" +
        URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")

    fun start(): Int {
        require(fileSize > 0L) { "PKG file is empty" }
        server.reuseAddress = true
        server.bind(InetSocketAddress("0.0.0.0", 0))
        server.soTimeout = 30000
        running = true
        serverStartedAt = android.os.SystemClock.elapsedRealtime()
        firstWireByteAt.set(0L)
        wireBytesTransferred.set(0L)
        lastWireSampleBytes.set(0L)
        lastWireSampleAt = serverStartedAt
        progressTicker.scheduleAtFixedRate({
            if (!running) return@scheduleAtFixedRate
            val now = android.os.SystemClock.elapsedRealtime()
            val sampleElapsed = (now - lastWireSampleAt).coerceAtLeast(1L)
            val wireNow = wireBytesTransferred.get()
            val previousSampleBytes = lastWireSampleBytes.get()
            val currentSpeed = if (paused || TransferRuntime.paused) 0.0
                else ((wireNow - previousSampleBytes).coerceAtLeast(0L) * 1000.0) / sampleElapsed
            val firstByteAt = firstWireByteAt.get()
            val averageSpeed = if (firstByteAt > 0L) (wireNow * 1000.0) / (now - firstByteAt).coerceAtLeast(1L) else 0.0
            lastWireSampleAt = now
            lastWireSampleBytes.set(wireNow)
            try { onProgress(latestProgressBytes, fileSize, currentSpeed, averageSpeed) }
            catch (caughtError: Exception) { onDiagnostic("pkg-http-progress-callback", caughtError, "") }
        }, 0L, 1L, TimeUnit.SECONDS)
        Thread({ acceptLoop() }, "pkg-http-server").apply { isDaemon = true }.start()
        return server.localPort
    }

    private fun acceptLoop() {
        try {
            while (running && !TransferRuntime.cancelRequested) {
                try {
                    val socket = server.accept()
                    socket.tcpNoDelay = true
                    // A 1 MiB send window is ample for a low-latency LAN stream;
                    // avoid reserving multi-megabyte receive windows for tiny HTTP requests.
                    try { socket.sendBufferSize = 1024 * 1024 } catch (caughtError: Exception) { onDiagnostic("pkg-http-send-buffer", caughtError, "") }
                    try { socket.receiveBufferSize = 64 * 1024 } catch (caughtError: Exception) { onDiagnostic("pkg-http-receive-buffer", caughtError, "") }
                    lastActivity = System.currentTimeMillis()
                    activeSockets.add(socket)
                    try {
                        workers.execute { handle(socket) }
                    } catch (caughtError: Exception) {
                        onDiagnostic("pkg-http-worker-submit", caughtError, "")
                        try { socket.close() } catch (closeError: Exception) { onDiagnostic("pkg-http-worker-socket-close", closeError, "") }
                    }
                } catch (caughtError: SocketTimeoutException) {
                    onDiagnostic("pkg-http-accept-timeout", caughtError, "")
                    val now = System.currentTimeMillis()
                    if ((completedAt > 0L && now - completedAt >= 10000L) ||
                        now - lastActivity >= TimeUnit.MINUTES.toMillis(10)) break
                } catch (caughtError: Exception) {
                    onDiagnostic("pkg-http-accept-loop", caughtError, "")
                    if (running) break
                }
            }
        } finally {
            close()
        }
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = 15000
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.ISO_8859_1))
                val output = client.getOutputStream()
                while (running && !TransferRuntime.cancelRequested) {
                    val request = try { reader.readLine() } catch (_: SocketTimeoutException) { break } ?: break
                    if (request.isBlank()) continue
                    val parts = request.split(" ")
                    if (parts.size < 2) {
                        respond(client, 400, "Bad Request", "Invalid request")
                        break
                    }
                    val method = parts[0].uppercase()
                    val target = parts[1].substringBefore("?")
                    val headers = HashMap<String, String>()
                    var headerCount = 0
                    while (headerCount++ < 100) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        val colon = line.indexOf(':')
                        if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] =
                            line.substring(colon + 1).trim()
                    }
                    val http11 = parts.lastOrNull()?.equals("HTTP/1.1", true) == true
                    val keepAlive = headers["connection"]?.equals("close", true) != true &&
                        (http11 || headers["connection"]?.equals("keep-alive", true) == true)
                    lastActivity = System.currentTimeMillis()
                    if (target != requestPath) {
                        respond(client, 404, "Not Found", "Not found")
                        break
                    }
                    if (method != "GET" && method != "HEAD") {
                        respond(client, 405, "Method Not Allowed", "Only GET and HEAD are supported")
                        break
                    }
                    val range = parseRange(headers["range"])
                    if (range == null) {
                        respond(client, 416, "Range Not Satisfiable", "Invalid range")
                        break
                    }
                    val (start, end, partial) = range
                    if (method == "GET" && partial && firstRangeReported.compareAndSet(false, true)) {
                        try { onFirstRange() }
                        catch (caughtError: Exception) { onDiagnostic("pkg-http-first-range-callback", caughtError, "") }
                    }
                    val length = end - start + 1L
                    val status = if (partial) "206 Partial Content" else "200 OK"
                    val connectionHeader = if (keepAlive) "keep-alive" else "close"
                    val header = buildString {
                        append("HTTP/1.1 ").append(status).append("\r\n")
                        append("Content-Type: application/octet-stream\r\n")
                        append("Content-Length: ").append(length).append("\r\n")
                        append("Accept-Ranges: bytes\r\n")
                        if (partial) append("Content-Range: bytes ").append(start).append("-").append(end)
                            .append("/").append(fileSize).append("\r\n")
                        append("Cache-Control: no-store\r\n")
                        append("Connection: ").append(connectionHeader).append("\r\n")
                        if (keepAlive) append("Keep-Alive: timeout=15, max=100\r\n")
                        append("\r\n")
                    }
                    output.write(header.toByteArray(Charsets.ISO_8859_1))
                    output.flush()
                    if (method == "HEAD") {
                        if (!keepAlive) break
                        continue
                    }
                    val requestNumber = rangeRequestCount.incrementAndGet()
                    onDiagnostic("pkg-http-range-request", null,
                        "request=$requestNumber; method=$method; range_start=$start; range_end=$end; requested_bytes=$length; keep_alive=$keepAlive")
                    var rangeReadNanos = 0L
                    var rangeWriteNanos = 0L
                    var rangeReadCalls = 0L
                    var rangeWriteCalls = 0L
                    var rangeBytes = 0L
                    val rangeStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                    val sourceOpenStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                    val existingSource = sharedSource
                    var openedForThisServer = false
                    val source = existingSource ?: synchronized(sourceInitLock) {
                        sharedSource ?: run {
                            val opened = openFile(start, end)
                            val seekable = opened as? java.io.FileInputStream
                            if (seekable == null) {
                                try { opened.close() } catch (caughtError: Exception) { onDiagnostic("pkg-http-nonseekable-close", caughtError, "") }
                                throw IllegalStateException("PKG source must be staged as a seekable local file before serving ranges")
                            }
                            sharedSource = seekable
                            openedForThisServer = true
                            seekable
                        }
                    }
                    val sourceReused = !openedForThisServer
                    val rangeOpenNanos = if (sourceReused) 0L else android.os.SystemClock.elapsedRealtimeNanos() - sourceOpenStartedNanos
                    val sourceChannel = source.channel
                        val buffer = ByteArray(512 * 1024)
                        var remaining = length
                        var position = start
                        while (remaining > 0L && running) {
                            if (paused || TransferRuntime.paused) {
                                synchronized(pauseLock) {
                                    while ((paused || TransferRuntime.paused) && running && !TransferRuntime.cancelRequested)
                                        pauseLock.wait()
                                }
                            }
                            if (!running || TransferRuntime.cancelRequested) break
                            val readLimit = minOf(buffer.size.toLong(), remaining).toInt()
                            val readStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                            val count = sourceChannel.read(java.nio.ByteBuffer.wrap(buffer, 0, readLimit), position)
                            rangeReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStartedNanos
                            rangeReadCalls++
                            if (count < 0) throw IllegalStateException("Source PKG ended before expected size")
                            if (count == 0) { Thread.yield(); continue }
                            val writeStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                            output.write(buffer, 0, count)
                            rangeWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStartedNanos
                            rangeWriteCalls++
                            rangeBytes += count
                            firstWireByteAt.compareAndSet(0L, android.os.SystemClock.elapsedRealtime())
                            wireBytesTransferred.addAndGet(count.toLong())
                            position += count
                            remaining -= count
                            reportCoverage(position - count, position - 1L)
                        }
                        val flushStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                        output.flush()
                        rangeWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStartedNanos
                        if (remaining == 0L) lastActivity = System.currentTimeMillis()
                        onDiagnostic("pkg-http-range-io-metrics", null,
                            "request=$requestNumber; bytes=$rangeBytes; requested_bytes=$length; source_open_ms=${rangeOpenNanos / 1_000_000}; read_ms=${rangeReadNanos / 1_000_000}; write_ms=${rangeWriteNanos / 1_000_000}; read_calls=$rangeReadCalls; write_calls=$rangeWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - rangeStartedNanos) / 1_000_000}; range_start=$start; range_end=$end; buffer_bytes=524288; keep_alive=$keepAlive; source_reused=$sourceReused")
                    if (!keepAlive) break
                }
            } catch (caughtError: Exception) {
                if (caughtError !is SocketTimeoutException)
                    onDiagnostic("pkg-http-range-transfer", caughtError, "A client may close a range request early; a later range can retry it.")
            } finally {
                activeSockets.remove(client)
            }
        }
    }

    private fun parseRange(header: String?): Triple<Long, Long, Boolean>? {
        if (header.isNullOrBlank()) return Triple(0L, fileSize - 1L, false)
        if (!header.startsWith("bytes=", ignoreCase = true)) return null
        val value = header.substringAfter("=").trim()
        if (value.contains(",")) return null
        val pair = value.split("-", limit = 2)
        if (pair.size != 2) return null
        val start: Long
        val end: Long
        if (pair[0].isBlank()) {
            val suffix = pair[1].toLongOrNull() ?: return null
            if (suffix <= 0L) return null
            start = (fileSize - suffix).coerceAtLeast(0L)
            end = fileSize - 1L
        } else {
            start = pair[0].toLongOrNull() ?: return null
            end = if (pair[1].isBlank()) fileSize - 1L else pair[1].toLongOrNull() ?: return null
        }
        if (start < 0L || start >= fileSize || end < start) return null
        return Triple(start, end.coerceAtMost(fileSize - 1L), true)
    }

    private fun skipFully(input: InputStream, amount: Long) {
        var remaining = amount
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() < 0) throw IllegalStateException("Could not seek within PKG file")
                remaining--
            }
        }
    }

    private fun reportCoverage(start: Long, end: Long) {
        var completedNow = false
        synchronized(coverageLock) {
            var mergedStart = start
            var mergedEnd = end
            val overlaps = coverage.entries.filter { it.value + 1L >= mergedStart && it.key <= mergedEnd + 1L }
            for (entry in overlaps) {
                mergedStart = minOf(mergedStart, entry.key)
                mergedEnd = maxOf(mergedEnd, entry.value)
                coverage.remove(entry.key)
            }
            coverage[mergedStart] = mergedEnd
            val progressBytes = coverage.entries.sumOf { it.value - it.key + 1L }.coerceAtMost(fileSize)
            latestProgressBytes = progressBytes
            if (!completionReported && progressBytes >= fileSize) {
                completionReported = true
                completedAt = System.currentTimeMillis()
                completedNow = true
            }
        }
        if (completedNow) {
            try { onComplete() } catch (caughtError: Exception) { onDiagnostic("pkg-http-complete-callback", caughtError, "") }
        }
    }

    private fun respond(socket: Socket, code: Int, reason: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code $reason\r\nContent-Type: text/plain; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(header.toByteArray(Charsets.ISO_8859_1))
            write(bytes)
            flush()
        }
    }

    fun setPaused(value: Boolean) {
        synchronized(pauseLock) {
            paused = value
            if (!value) pauseLock.notifyAll()
        }
    }

    override fun close() {
        running = false
        synchronized(pauseLock) { paused = false; pauseLock.notifyAll() }
        activeSockets.forEach { try { it.close() } catch (caughtError: Exception) { onDiagnostic("pkg-http-active-socket-close", caughtError, "") } }
        activeSockets.clear()
        try { server.close() } catch (caughtError: Exception) { onDiagnostic("pkg-http-server-close", caughtError, "") }
        try { sharedSource?.close() } catch (caughtError: Exception) { onDiagnostic("pkg-http-shared-source-close", caughtError, "") }
        sharedSource = null
        workers.shutdownNow()
        progressTicker.shutdownNow()
        if (!stoppedReported) {
            stoppedReported = true
            try { onStopped() } catch (caughtError: Exception) { onDiagnostic("pkg-http-stopped-callback", caughtError, "") }
        }
    }
}
