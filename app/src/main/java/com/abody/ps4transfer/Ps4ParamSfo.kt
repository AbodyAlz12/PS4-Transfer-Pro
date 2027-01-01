package com.abody.ps4transfer

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads the unencrypted param.sfo entry embedded in a PS4 PKG. */
internal object Ps4ParamSfo {
    data class Metadata(val title: String?, val appVersion: String?, val category: String?)

    fun readFromPkg(file: File, onError: ((String, Throwable) -> Unit)? = null): Metadata? = try {
        RandomAccessFile(file, "r").use { pkg ->
            if (pkg.length() < 0x64L) return null
            val header = ByteArray(0x64)
            pkg.seek(0)
            pkg.readFully(header)
            if (header[0] != 0x7f.toByte() || header[1] != 0x43.toByte() ||
                header[2] != 0x4e.toByte() || header[3] != 0x54.toByte()) return null
            val h = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
            val count = h.getInt(0x10).toLong() and 0xffffffffL
            val tableOffset = h.getInt(0x18).toLong() and 0xffffffffL
            if (count !in 1L..4096L) return null
            val tableLength = count * 0x20L
            if (tableOffset < 0L || tableOffset + tableLength > pkg.length()) return null
            val table = ByteArray(tableLength.toInt())
            pkg.seek(tableOffset)
            pkg.readFully(table)
            val entries = ByteBuffer.wrap(table).order(ByteOrder.BIG_ENDIAN)
            var sfoOffset = -1L
            var sfoSize = -1L
            for (i in 0 until count.toInt()) {
                val p = i * 0x20
                if ((entries.getInt(p).toLong() and 0xffffffffL) == 0x1000L) {
                    sfoOffset = entries.getInt(p + 16).toLong() and 0xffffffffL
                    sfoSize = entries.getInt(p + 20).toLong() and 0xffffffffL
                    break
                }
            }
            if (sfoOffset < 0L || sfoSize !in 20L..(2L * 1024L * 1024L) ||
                sfoOffset + sfoSize > pkg.length()) return null
            val sfo = ByteArray(sfoSize.toInt())
            pkg.seek(sfoOffset)
            pkg.readFully(sfo)
            parse(sfo, onError)
        }
    } catch (caughtError: Exception) { onError?.invoke("pkg-sfo-file-read", caughtError); null }

    internal fun parse(bytes: ByteArray, onError: ((String, Throwable) -> Unit)? = null): Metadata? {
        return try {
        if (bytes.size < 20) return null
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (b.getInt(0) != 0x46535000) return null // "\u0000PSF"
        val keyBase = b.getInt(8).toLong() and 0xffffffffL
        val dataBase = b.getInt(12).toLong() and 0xffffffffL
        val count = b.getInt(16).toLong() and 0xffffffffL
        if (count > 4096L || 20L + count * 16L > bytes.size) return null
        val values = HashMap<String, String>()
        for (i in 0 until count.toInt()) {
            val p = 20 + i * 16
            val keyOffset = b.getShort(p).toInt() and 0xffff
            val format = b.getShort(p + 2).toInt() and 0xffff
            val length = b.getInt(p + 4).toLong() and 0xffffffffL
            val dataOffset = b.getInt(p + 12).toLong() and 0xffffffffL
            val keyAt = keyBase + keyOffset
            val valueAt = dataBase + dataOffset
            if (keyAt < 0L || keyAt >= bytes.size.toLong() || length > bytes.size.toLong() ||
                valueAt < 0L || valueAt + length > bytes.size.toLong()) continue
            var keyEnd = keyAt.toInt()
            while (keyEnd < bytes.size && bytes[keyEnd] != 0.toByte()) keyEnd++
            if (keyEnd == bytes.size) continue
            val key = String(bytes, keyAt.toInt(), keyEnd - keyAt.toInt(), Charsets.UTF_8)
            if (format == 0x0204 || format == 0x0004) {
                val start = valueAt.toInt()
                var end = start
                val limit = start + length.toInt()
                while (end < limit && bytes[end] != 0.toByte()) end++
                values[key] = String(bytes, start, end - start, Charsets.UTF_8).trim()
            }
        }
        Metadata(values["TITLE"]?.takeIf { it.isNotBlank() },
            values["APP_VER"]?.takeIf { it.isNotBlank() },
            values["CATEGORY"]?.takeIf { it.isNotBlank() })
        } catch (caughtError: Exception) { onError?.invoke("pkg-sfo-parse", caughtError); null }
    }
}
