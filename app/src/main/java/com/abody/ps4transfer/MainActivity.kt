package com.abody.ps4transfer

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.*
import java.io.*
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private lateinit var ipInput: EditText
    private lateinit var portInput: EditText
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            setBackgroundColor(Color.parseColor("#0b1220"))
        }
        fun label(text: String, size: Float, color: String = "#ffffff"): TextView =
            TextView(this).apply {
                this.text = text; textSize = size
                setTextColor(Color.parseColor(color)); gravity = Gravity.CENTER
                setPadding(0, 16, 0, 16)
            }
        fun input(hint: String, value: String): EditText =
            EditText(this).apply {
                this.hint = hint; setText(value); textSize = 20f
                setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
                gravity = Gravity.CENTER
            }
        fun button(text: String, color: String, action: () -> Unit): Button =
            Button(this).apply {
                this.text = text; textSize = 18f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor(color))
                setOnClickListener { action() }
            }

        root.addView(label("PS4 Transfer Pro", 32f, "#38bdf8"))
        root.addView(label("نقل الملفات إلى PS4 عبر FTP", 18f, "#cbd5e1"))
        root.addView(label("عنوان IP الخاص بـ PS4", 16f))
        ipInput = input("192.168.1.10", "192.168.1.")
        root.addView(ipInput)
        root.addView(label("المنفذ", 16f))
        portInput = input("2121", "2121")
        root.addView(portInput)
        root.addView(button("اكتشاف PS4 تلقائياً", "#2563eb") { discover() })
        root.addView(button("اختبار الاتصال", "#0891b2") { testConnection() })
        root.addView(button("اختيار ملف وإرساله إلى PS4", "#16a34a") { pickFile() })
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
        }
        root.addView(progress)
        status = label("جاهز. شغّل FTP على PS4 ثم اكتشف الجهاز أو اكتب IP.", 17f, "#facc15")
        root.addView(status)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun setStatus(text: String) = runOnUiThread { status.text = text }

    private fun discover() {
        setStatus("جارٍ البحث عن PS4 في الشبكة...")
        Thread {
            try {
                val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
                val ipInt = wifi.connectionInfo.ipAddress
                val prefix = "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}."
                val port = portInput.text.toString().toIntOrNull() ?: 2121
                val found = AtomicBoolean(false)
                val pool = Executors.newFixedThreadPool(50)
                for (i in 1..254) {
                    pool.execute {
                        if (found.get()) return@execute
                        try {
                            Socket().use { s ->
                                s.connect(InetSocketAddress(prefix + i, port), 350)
                                if (found.compareAndSet(false, true)) {
                                    runOnUiThread { ipInput.setText(prefix + i) }
                                    setStatus("تم العثور على جهاز FTP: ${prefix + i}")
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }
                pool.shutdown()
                pool.awaitTermination(20, java.util.concurrent.TimeUnit.SECONDS)
                if (!found.get()) setStatus("لم يتم العثور على PS4. تأكد أن FTP شغال وأن الجهازين على نفس الشبكة.")
            } catch (e: Exception) {
                setStatus("خطأ في الاكتشاف: ${e.message}")
            }
        }.start()
    }

    private fun testConnection() {
        val ip = ipInput.text.toString().trim()
        val port = portInput.text.toString().toIntOrNull() ?: 2121
        setStatus("جارٍ الاتصال بـ $ip:$port ...")
        Thread {
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ip, port), 5000)
                    val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                    val greeting = reader.readLine() ?: ""
                    setStatus("نجح الاتصال. رد PS4: $greeting")
                }
            } catch (e: Exception) {
                setStatus("فشل الاتصال: ${e.message}")
            }
        }.start()
    }

    private fun pickFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, 100)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK) {
            data?.data?.let { upload(it) }
        }
    }

    private fun fileName(uri: Uri): String {
        var name = "file.bin"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) name = c.getString(idx)
        }
        return name
    }

    private fun upload(uri: Uri) {
        val ip = ipInput.text.toString().trim()
        val port = portInput.text.toString().toIntOrNull() ?: 2121
        val name = fileName(uri)
        setStatus("جارٍ إرسال $name إلى $ip ...")
        Thread {
            try {
                Socket().use { control ->
                    control.connect(InetSocketAddress(ip, port), 8000)
                    val reader = BufferedReader(InputStreamReader(control.getInputStream()))
                    val writer = BufferedWriter(OutputStreamWriter(control.getOutputStream()))
                    fun readReply(): String {
                        var line = reader.readLine() ?: ""
                        while (line.length > 3 && line[3] == '-') {
                            line = reader.readLine() ?: break
                        }
                        return line
                    }
                    fun send(cmd: String): String {
                        writer.write(cmd + "\r\n"); writer.flush()
                        return readReply()
                    }
                    readReply()
                    send("USER anonymous")
                    send("PASS anonymous@example.com")
                    send("TYPE I")
                    val pasv = send("PASV")
                    val nums = Regex("\\((\\d+),(\\d+),(\\d+),(\\d+),(\\d+),(\\d+)\\)")
                        .find(pasv)?.groupValues
                        ?: throw Exception("لم يقبل PS4 وضع PASV: $pasv")
                    val dataIp = "${nums[1]}.${nums[2]}.${nums[3]}.${nums[4]}"
                    val dataPort = nums[5].toInt() * 256 + nums[6].toInt()
                    Socket().use { dataSocket ->
                        dataSocket.connect(InetSocketAddress(dataIp, dataPort), 8000)
                        val storReply = send("STOR $name")
                        if (!storReply.startsWith("1")) throw Exception("رفض PS4 الإرسال: $storReply")
                        val input = contentResolver.openInputStream(uri)
                            ?: throw Exception("تعذر فتح الملف")
                        val total = try {
                            contentResolver.openAssetFileDescriptor(uri, "r")?.length ?: -1L
                        } catch (_: Exception) { -1L }
                        input.use { inp ->
                            dataSocket.getOutputStream().use { out ->
                                val buffer = ByteArray(65536)
                                var sent = 0L
                                while (true) {
                                    val n = inp.read(buffer)
                                    if (n <= 0) break
                                    out.write(buffer, 0, n)
                                    sent += n
                                    if (total > 0) {
                                        val pct = (sent * 100 / total).toInt()
                                        runOnUiThread { progress.progress = pct }
                                        setStatus("جارٍ الإرسال: $pct%")
                                    }
                                }
                                out.flush()
                            }
                        }
                    }
                    val done = readReply()
                    runOnUiThread { progress.progress = 100 }
                    setStatus("اكتمل إرسال $name. رد PS4: $done")
                    send("QUIT")
                }
            } catch (e: Exception) {
                setStatus("فشل الإرسال: ${e.message}")
            }
        }.start()
    }
}
