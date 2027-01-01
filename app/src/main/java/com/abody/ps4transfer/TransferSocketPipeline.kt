package com.abody.ps4transfer

import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

object TransferSocketPipeline {
    fun connect(host: String, port: Int, timeoutMs: Int, onError: ((String, Throwable) -> Unit)? = null): Socket {
        require(host.isNotBlank()) { "FTP host is blank" }
        require(port in 1..65535) { "FTP data port is invalid" }
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(host, port), timeoutMs.coerceAtLeast(1000))
            socket.soTimeout = timeoutMs.coerceAtLeast(1000)
            socket.tcpNoDelay = true
            return socket
        } catch (error: Exception) {
            onError?.invoke("ftp-data-socket-connect", error)
            try { socket.close() } catch (closeError: Exception) { onError?.invoke("ftp-data-socket-close", closeError) }
            throw error
        }
    }

    fun copy(input: InputStream, output: OutputStream, bufferSize: Int = 128 * 1024): Long {
        require(bufferSize in 1024..(4 * 1024 * 1024)) { "Invalid transfer buffer size" }
        val buffer = ByteArray(bufferSize)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            output.write(buffer, 0, count)
            total += count
        }
        output.flush()
        return total
    }
}
