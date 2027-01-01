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
    private val onProgress: (Long, Long, Double) -> Unit,
    private val onComplete: () -> Unit,
    private val onStopped: () -> Unit,
    private val onDiagnostic: (String, Throwable?, String) -> Unit = { _, _, _ -> }
) : Closeable {
    private val server = ServerSocket()
    private val workers = Executors.newFixedThreadPool(4) { runnable ->
        Thread(runnable, "pkg-http-client").apply { isDaemon = true }
    }
    private val progressTicker = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "pkg-progress-ticker").apply { isDaemon = true }
    }
    private val coverage = TreeMap<Long, Long>()
    private val coverageLock = java.lang.Object()
    private val activeSockets = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()
    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var lastActivity = System.currentTimeMillis()
    @Volatile private var completedAt = 0L
    @Volatile private var completionReported = false
    @Volatile private var stoppedReported = false
    private var lastProgressTime = android.os.SystemClock.elapsedRealtime()
    private var lastProgressBytes = 0L
    @Volatile private var latestProgressBytes = 0L
    @Volatile private var latestSpeedBytesPerSecond = 0.0
    @Volatile private var lastUniqueProgressAt = android.os.SystemClock.elapsedRealtime()
    private val token = java.util.UUID.randomUUID().toString().replace("-", "")
    val requestPath: String = "/pkg/" + token + "/" +
        URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")

    fun start(): Int {
        require(fileSize > 0L) { "PKG file is empty" }
        server.reuseAddress = true
        server.bind(InetSocketAddress("0.0.0.0", 0))
        server.soTimeout = 30000
        running = true
        progressTicker.scheduleAtFixedRate({
            if (!running) return@scheduleAtFixedRate
            val now = android.os.SystemClock.elapsedRealtime()
            val speed = if (now - lastUniqueProgressAt >= 650L || paused || TransferRuntime.paused) 0.0
                else latestSpeedBytesPerSecond
            try { onProgress(latestProgressBytes, fileSize, speed) } catch (caughtError: Exception) { onDiagnostic("pkg-http-progress-callback", caughtError, "") }
        }, 0L, 200L, TimeUnit.MILLISECONDS)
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
                client.soTimeout = 30000
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.ISO_8859_1))
                val request = reader.readLine() ?: return
                val parts = request.split(" ")
                if (parts.size < 2) {
                    respond(client, 400, "Bad Request", "Invalid request")
                    return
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
                lastActivity = System.currentTimeMillis()
                if (target != requestPath) {
                    respond(client, 404, "Not Found", "Not found")
                    return
                }
                if (method != "GET" && method != "HEAD") {
                    respond(client, 405, "Method Not Allowed", "Only GET and HEAD are supported")
                    return
                }

                val range = parseRange(headers["range"])
                if (range == null) {
                    val output = client.getOutputStream()
                    val header = "HTTP/1.1 416 Range Not Satisfiable\r\n" +
                        "Content-Range: bytes */$fileSize\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    output.write(header.toByteArray(Charsets.ISO_8859_1))
                    output.flush()
                    return
                }
                val (start, end, partial) = range
                val length = end - start + 1L
                val status = if (partial) "206 Partial Content" else "200 OK"
                val output = client.getOutputStream()
                val header = buildString {
                    append("HTTP/1.1 ").append(status).append("\r\n")
                    append("Content-Type: application/octet-stream\r\n")
                    append("Content-Length: ").append(length).append("\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    if (partial) append("Content-Range: bytes ").append(start).append("-").append(end)
                        .append("/").append(fileSize).append("\r\n")
                    append("Cache-Control: no-store\r\n")
                    append("Connection: close\r\n\r\n")
                }
                output.write(header.toByteArray(Charsets.ISO_8859_1))
                output.flush()
                if (method == "HEAD") return

                var rangeReadNanos = 0L
                var rangeWriteNanos = 0L
                var rangeReadCalls = 0L
                var rangeWriteCalls = 0L
                var rangeBytes = 0L
                val rangeStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                val sourceOpenStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                val source = openFile(start, end)
                val rangeOpenNanos = android.os.SystemClock.elapsedRealtimeNanos() - sourceOpenStartedNanos
                source.use { input ->
                    val buffer = ByteArray(512 * 1024)
                    var remaining = length
                    var position = start
                    while (remaining > 0L && running) {
                        synchronized(coverageLock) {
                            while ((paused || TransferRuntime.paused) && running && !TransferRuntime.cancelRequested) coverageLock.wait(500L)
                        }
                        if (!running || TransferRuntime.cancelRequested) break
                        val readStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                        val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        rangeReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStartedNanos
                        rangeReadCalls++
                        if (count < 0) throw IllegalStateException("Source PKG ended before expected size")
                        val writeStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                        output.write(buffer, 0, count)
                        rangeWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStartedNanos
                        rangeWriteCalls++
                        rangeBytes += count
                        position += count
                        remaining -= count
                        reportCoverage(position - count, position - 1L)
                    }
                    val flushStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                    output.flush()
                    rangeWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStartedNanos
                    if (remaining == 0L) lastActivity = System.currentTimeMillis()
                    onDiagnostic("pkg-http-range-io-metrics", null,
                        "bytes=$rangeBytes; open_ms=${rangeOpenNanos / 1_000_000}; read_ms=${rangeReadNanos / 1_000_000}; write_ms=${rangeWriteNanos / 1_000_000}; read_calls=$rangeReadCalls; write_calls=$rangeWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - rangeStartedNanos) / 1_000_000}; range_start=$start; range_end=$end; buffer_bytes=524288")
                }
            } catch (caughtError: Exception) {
                onDiagnostic("pkg-http-range-transfer", caughtError, "A client may close a range request early; a later range can retry it.")
                // A client may close a range request early; a later range can retry it.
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
        var progressBytes = 0L
        var speed = 0.0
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
            progressBytes = coverage.entries.sumOf { it.value - it.key + 1L }.coerceAtMost(fileSize)
            val now = android.os.SystemClock.elapsedRealtime()
            if (progressBytes > latestProgressBytes) lastUniqueProgressAt = now
            latestProgressBytes = progressBytes
            val elapsed = now - lastProgressTime
            if (elapsed >= 200L || progressBytes >= fileSize) {
                speed = if (elapsed > 0L) ((progressBytes - lastProgressBytes).coerceAtLeast(0L) / 1_048_576.0) /
                    (elapsed / 1000.0) else 0.0
                lastProgressBytes = progressBytes
                lastProgressTime = now
                latestSpeedBytesPerSecond = speed
            } else {
                speed = -1.0
            }
            if (!completionReported && progressBytes >= fileSize) {
                completionReported = true
                completedAt = System.currentTimeMillis()
                completedNow = true
            }
        }
        // UI updates are delivered by the fixed 200 ms ticker, not by every socket read.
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
        synchronized(coverageLock) {
            if (paused && !value) {
                // Exclude paused time from the next throughput sample and ETA.
                lastProgressTime = android.os.SystemClock.elapsedRealtime()
                lastProgressBytes = coverage.entries.sumOf { it.value - it.key + 1L }
            }
            paused = value
            coverageLock.notifyAll()
        }
    }

    override fun close() {
        running = false
        synchronized(coverageLock) { paused = false; coverageLock.notifyAll() }
        activeSockets.forEach { try { it.close() } catch (caughtError: Exception) { onDiagnostic("pkg-http-active-socket-close", caughtError, "") } }
        activeSockets.clear()
        try { server.close() } catch (caughtError: Exception) { onDiagnostic("pkg-http-server-close", caughtError, "") }
        workers.shutdownNow()
        progressTicker.shutdownNow()
        if (!stoppedReported) {
            stoppedReported = true
            try { onStopped() } catch (caughtError: Exception) { onDiagnostic("pkg-http-stopped-callback", caughtError, "") }
        }
    }
}
