package com.abody.ps4transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Ps4ParamSfoTest {
    private fun makeSfo(): ByteArray {
        val entries = listOf(
            "TITLE" to "Sample Game",
            "APP_VER" to "1.12",
            "CATEGORY" to "gd"
        )
        val keyBytes = entries.joinToString("") { it.first + "\u0000" }.toByteArray(Charsets.UTF_8)
        val dataBytes = entries.joinToString("") { it.second + "\u0000" }.toByteArray(Charsets.UTF_8)
        val keyBase = 20 + entries.size * 16
        val dataBase = keyBase + keyBytes.size
        val out = ByteBuffer.allocate(dataBase + dataBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(0x46535000)
        out.putInt(0x00000101)
        out.putInt(keyBase)
        out.putInt(dataBase)
        out.putInt(entries.size)
        var keyOffset = 0
        var dataOffset = 0
        entries.forEach { (key, value) ->
            val keyLength = key.toByteArray(Charsets.UTF_8).size + 1
            val valueBytes = (value + "\u0000").toByteArray(Charsets.UTF_8)
            out.putShort(keyOffset.toShort())
            out.putShort(0x0204.toShort())
            out.putInt(valueBytes.size)
            out.putInt(valueBytes.size)
            out.putInt(dataOffset)
            keyOffset += keyLength
            dataOffset += valueBytes.size
        }
        out.position(keyBase)
        out.put(keyBytes)
        out.put(dataBytes)
        return out.array()
    }

    private fun makePkg(sfo: ByteArray): File {
        val headerSize = 0x64
        val tableSize = 0x20
        val sfoOffset = headerSize + tableSize
        val pkg = ByteBuffer.allocate(sfoOffset + sfo.size).order(ByteOrder.BIG_ENDIAN)
        pkg.put(0, 0x7f.toByte())
        pkg.put(1, 0x43.toByte())
        pkg.put(2, 0x4e.toByte())
        pkg.put(3, 0x54.toByte())
        pkg.putInt(0x10, 1)
        pkg.putInt(0x18, headerSize)
        pkg.position(headerSize)
        pkg.putInt(0x1000)
        pkg.position(headerSize + 16)
        pkg.putInt(sfoOffset)
        pkg.putInt(sfo.size)
        pkg.position(sfoOffset)
        pkg.put(sfo)
        return File.createTempFile("valid-param", ".pkg").apply {
            writeBytes(pkg.array())
            deleteOnExit()
        }
    }

    @Test fun readsParamSfoFromPkgEndToEnd() {
        val file = makePkg(makeSfo())
        val metadata = Ps4ParamSfo.readFromPkg(file)
        assertEquals("Sample Game", metadata?.title)
        assertEquals("1.12", metadata?.appVersion)
        assertEquals("gd", metadata?.category)
    }

    @Test fun malformedPkgReturnsNullInsteadOfThrowing() {
        val file = File.createTempFile("invalid-param", ".pkg").apply {
            writeBytes(ByteArray(128))
            deleteOnExit()
        }
        assertNull(Ps4ParamSfo.readFromPkg(file))
    }

    @Test fun malformedSfoReturnsNullInsteadOfThrowing() {
        assertNull(Ps4ParamSfo.parse(ByteArray(32)))
    }
}
