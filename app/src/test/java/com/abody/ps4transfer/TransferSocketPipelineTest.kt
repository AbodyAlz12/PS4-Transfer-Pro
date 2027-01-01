package com.abody.ps4transfer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class TransferSocketPipelineTest {
    @Test
    fun copiesDummyPkgThroughLocalSocketWithoutCrashing() {
        val dummyPkg = ByteArray(256 * 1024) { index -> (index % 251).toByte() }
        val file = File.createTempFile("ps4-transfer-test-", ".pkg")
        val server = ServerSocket(0)
        val executor = Executors.newSingleThreadExecutor()
        try {
            file.writeBytes(dummyPkg)
            val receivedFuture = executor.submit<ByteArray> {
                server.accept().use { client ->
                    client.soTimeout = 5000
                    client.getInputStream().readBytes()
                }
            }
            TransferSocketPipeline.connect("127.0.0.1", server.localPort, 5000).use { socket ->
                file.inputStream().use { input ->
                    socket.getOutputStream().use { output ->
                        val sent = TransferSocketPipeline.copy(input, output)
                        assertEquals(dummyPkg.size.toLong(), sent)
                    }
                }
            }
            val received = receivedFuture.get(8, TimeUnit.SECONDS)
            assertArrayEquals(dummyPkg, received)
        } finally {
            try { server.close() } catch (cleanupError: Exception) { System.err.println("TransferSocketPipelineTest: server cleanup failed: ${cleanupError.message}") }
            executor.shutdownNow()
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidDataPortBeforeOpeningSocket() {
        TransferSocketPipeline.connect("127.0.0.1", 70000, 1000)
    }

    @Test
    fun copyHandlesEmptyFile() {
        val output = ByteArrayOutputStream()
        val count = TransferSocketPipeline.copy(ByteArrayInputStream(ByteArray(0)), output)
        assertEquals(0L, count)
        assertEquals(0, output.size())
    }
}
