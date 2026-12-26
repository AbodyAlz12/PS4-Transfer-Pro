package com.abody.ps4transfer

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var ipInput: EditText
    private lateinit var portInput: EditText
    private lateinit var destInput: EditText
    private lateinit var statusText: TextView
    private lateinit var filesText: TextView
    private lateinit var progress: ProgressBar
    private var picked: List<Uri> = emptyList()
    private var connected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(40, 40, 40, 40)
        root.setBackgroundColor(Color.parseColor("#0B1220"))

        fun label(t: String): TextView {
            val v = TextView(this)
            v.text = t
            v.setTextColor(Color.WHITE)
            v.textSize = 15f
            v.setPadding(0, 24, 0, 8)
            return v
        }
        fun input(hint: String, value: String): EditText {
            val v = EditText(this)
            v.hint = hint
            v.setText(value)
            v.setTextColor(Color.WHITE)
            v.setHintTextColor(Color.GRAY)
            return v
        }
        fun btn(t: String, action: () -> Unit): Button {
            val b = Button(this)
            b.text = t
            b.setOnClickListener { action() }
            return b
        }

        val title = TextView(this)
        title.text = "PS4 Transfer Pro"
        title.textSize = 26f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER
        root.addView(title)

        root.addView(label("عنوان IP متاع PS4"))
        ipInput = input("192.168.1.50", "192.168.1.50")
        root.addView(ipInput)

        root.addView(label("منفذ FTP"))
        portInput = input("2121", "2121")
        root.addView(portInput)

        root.addView(btn("اكتشاف PS4 تلقائياً") { discover() })
        root.addView(btn("اختبار الاتصال") { testConnection() })

        root.addView(label("مسار الوجهة على PS4"))
        destInput = input("/data/pkg", "/data/pkg")
        root.addView(destInput)

        root.addView(btn("اختيار ملفات من الهاتف") { pickFiles() })
        root.addView(btn("بدء الرفع إلى PS4") { upload() })
        root.addView(btn("عرض ملفات PS4") { showFiles() })
        root.addView(btn("إنشاء مجلد جديد") {
            askName("اسم المجلد الجديد") { makeFolder(it) }
        })
        root.addView(btn("حذف ملف أو مجلد") {
            askName("اسم الملف أو المجلد للحذف") { deleteFile(it) }
        })

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        progress.max = 100
        root.addView(progress)

        statusText = label("الحالة: جاهز")
        root.addView(statusText)

        filesText = label("")
        root.addView(filesText)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
        loadSaved()
    }

    private fun saveAll() {
        val p = getSharedPreferences("ps4", MODE_PRIVATE)
        p.edit().putString("ip", ipInput.text.toString())
            .putString("port", portInput.text.toString())
            .putString("dest", destInput.text.toString()).apply()
    }

    private fun loadSaved() {
        val p = getSharedPreferences("ps4", MODE_PRIVATE)
        ipInput.setText(p.getString("ip", "192.168.1.50"))
        portInput.setText(p.getString("port", "2121"))
        destInput.setText(p.getString("dest", "/data/pkg"))
    }

    private fun setStatus(t: String) {
        runOnUiThread { statusText.text = "الحالة: " + t }
    }

    private fun setConnected(v: Boolean) {
        connected = v
        setStatus(if (v) "متصل بـ PS4" else "غير متصل")
    }

    private fun ps4Ip(): String = ipInput.text.toString().trim()
    private fun ftpPort(): Int = portInput.text.toString().trim().toIntOrNull() ?: 2121
    private fun destPath(): String {
        val d = destInput.text.toString().trim()
        return if (d.isEmpty()) "/" else d
    }

    private fun askName(title: String, action: (String) -> Unit) {
        val input = EditText(this)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton("موافق") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) action(name)
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun discover() {
        setStatus("جاري البحث عن PS4...")
        Thread {
            try {
                val socket = DatagramSocket()
                socket.broadcast = true
                socket.soTimeout = 3000
                val msg = "SRCH".toByteArray()
                val packet = DatagramPacket(
                    msg, msg.size,
                    InetAddress.getByName("255.255.255.255"), 987
                )
                socket.send(packet)
                val buf = ByteArray(1024)
                val reply = DatagramPacket(buf, buf.size)
                socket.receive(reply)
                val ip = reply.address.hostAddress ?: ""
                runOnUiThread {
                    ipInput.setText(ip)
                    saveAll()
                }
                setStatus("تم العثور على PS4: " + ip)
                socket.close()
            } catch (e: Exception) {
                setStatus("لم يتم العثور على PS4، أدخل IP يدوياً")
            }
        }.start()
    }

    private fun testConnection() {
        saveAll()
        setStatus("جاري اختبار الاتصال...")
        Thread {
            try {
                ftp { f ->
                    val r = f.send("PWD")
                    setConnected(r.startsWith("2"))
                    setStatus("الاتصال ناجح: " + r)
                }
            } catch (e: Exception) {
                setConnected(false)
                setStatus("فشل الاتصال: " + e.message)
            }
        }.start()
    }

    private fun pickFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.type = "*/*"
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        startActivityForResult(intent, 100)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            val list = mutableListOf<Uri>()
            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) list.add(clip.getItemAt(i).uri)
            } else {
                data.data?.let { list.add(it) }
            }
            picked = list
            setStatus("تم اختيار " + list.size + " ملف")
        }
    }

    private fun fileName(uri: Uri): String {
        var name = "file.bin"
        val cursor = contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = it.getString(idx) ?: name
            }
        }
        return name
    }

    private fun fileSize(uri: Uri): Long {
        var size = 0L
        val cursor = contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val idx = it.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0) size = it.getLong(idx)
            }
        }
        return size
    }

    private fun fmt(bytes: Long): String {
        if (bytes < 1024) return bytes.toString() + " B"
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        if (bytes < 1024 * 1024 * 1024) return String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
        return String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
    }

    inner class Ftp(private val host: String, private val port: Int) {
        private val socket = Socket()
        private lateinit var reader: BufferedReader
        private lateinit var writer: OutputStream

        fun connect() {
            socket.connect(InetSocketAddress(host, port), 10000)
            socket.soTimeout = 30000
            reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            writer = socket.getOutputStream()
            readReply()
            send("USER anonymous")
            send("PASS anonymous@")
            send("TYPE I")
        }

        fun readReply(): String {
            var line = reader.readLine() ?: return ""
            if (line.length > 3 && line[3] == '-') {
                val code = line.substring(0, 3)
                while (true) {
                    val next = reader.readLine() ?: break
                    line = next
                    if (next.length > 3 && next.substring(0, 3) == code && next[3] == ' ') break
                }
            }
            return line
        }

        fun send(cmd: String): String {
            writer.write((cmd + "\r\n").toByteArray())
            writer.flush()
            return readReply()
        }

        fun data(): Socket {
            val r = send("PASV")
            val start = r.indexOf('(')
            val end = r.indexOf(')', start)
            if (start < 0 || end < 0) throw Exception("PASV failed: " + r)
            val parts = r.substring(start + 1, end).split(",")
            val ip = parts[0] + "." + parts[1] + "." + parts[2] + "." + parts[3]
            val p = parts[4].trim().toInt() * 256 + parts[5].trim().toInt()
            val ds = Socket()
            ds.connect(InetSocketAddress(ip, p), 10000)
            ds.soTimeout = 30000
            return ds
        }

        fun close() {
            try { send("QUIT") } catch (e: Exception) { }
            try { socket.close() } catch (e: Exception) { }
        }
    }

    private fun ftp(block: (Ftp) -> Unit) {
        val f = Ftp(ps4Ip(), ftpPort())
        f.connect()
        try {
            block(f)
        } finally {
            f.close()
        }
    }

    private fun upload() {
        if (picked.isEmpty()) {
            setStatus("اختر ملفات أولاً")
            return
        }
        saveAll()
        Thread {
            try {
                ftp { f ->
                    for (uri in picked) {
                        val name = fileName(uri)
                        val total = fileSize(uri)
                        val dest = destPath().trimEnd('/') + "/" + name
                        setStatus("جاري رفع: " + name)
                        val ds = f.data()
                        val r = f.send("STOR " + dest)
                        if (!r.startsWith("1")) throw Exception("STOR failed: " + r)
                        val input: InputStream = contentResolver.openInputStream(uri)
                            ?: throw Exception("لا يمكن فتح الملف")
                        val out = ds.getOutputStream()
                        val buffer = ByteArray(65536)
                        var sent = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n <= 0) break
                            out.write(buffer, 0, n)
                            sent += n
                            if (total > 0) {
                                val pct = (sent * 100 / total).toInt()
                                runOnUiThread { progress.progress = pct }
                                setStatus("رفع " + name + " : " + fmt(sent) + " / " + fmt(total))
                            }
                        }
                        out.flush()
                        out.close()
                        input.close()
                        ds.close()
                        val done = f.readReply()
                        if (!done.startsWith("2")) throw Exception("الرفع فشل: " + done)
                    }
                    runOnUiThread { progress.progress = 100 }
                    setStatus("اكتمل الرفع بنجاح")
                }
            } catch (e: Exception) {
                setStatus("فشل الرفع: " + e.message)
            }
        }.start()
    }

    private fun showFiles() {
        saveAll()
        setStatus("جاري جلب قائمة الملفات...")
        Thread {
            try {
                ftp { f ->
                    val text = f.data().use { ds ->
                        val r = f.send("LIST " + destPath())
                        if (!r.startsWith("1")) throw Exception(r)
                        ds.getInputStream().bufferedReader().readText()
                    }
                    val done = f.readReply()
                    runOnUiThread {
                        filesText.text = if (text.isBlank()) "المجلد فارغ" else text
                    }
                    setStatus("تم جلب القائمة: " + done)
                }
            } catch (e: Exception) {
                setStatus("فشل جلب القائمة: " + e.message)
            }
        }.start()
    }

    private fun makeFolder(name: String) {
        Thread {
            try {
                ftp { f ->
                    val dest = destPath().trimEnd('/') + "/" + name
                    val r = f.send("MKD " + dest)
                    setStatus(if (r.startsWith("2")) "تم إنشاء المجلد: " + name else "فشل إنشاء المجلد: " + r)
                }
            } catch (e: Exception) {
                setStatus("فشل إنشاء المجلد: " + e.message)
            }
        }.start()
    }

    private fun deleteFile(name: String) {
        Thread {
            try {
                ftp { f ->
                    val dest = destPath().trimEnd('/') + "/" + name
                    var r = f.send("DELE " + dest)
                    if (!r.startsWith("2")) r = f.send("RMD " + dest)
                    setStatus(if (r.startsWith("2")) "تم الحذف: " + name else "فشل الحذف: " + r)
                }
            } catch (e: Exception) {
                setStatus("فشل الحذف: " + e.message)
            }
        }.start()
    }
}
