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
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.net.*
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private lateinit var ipInput: EditText
    private lateinit var portInput: EditText
    private lateinit var pathInput: EditText
    private lateinit var modeSpinner: Spinner
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar

    private val paths = arrayOf(
        "/data/pkg", "/data", "/user/home", "/user/download",
        "/mnt/usb0", "/mnt/usb1", "/mnt/ext0", "/"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 56, 44, 44)
            setBackgroundColor(Color.parseColor("#07111f"))
        }
        fun label(text: String, size: Float, color: String = "#ffffff"): TextView =
            TextView(this).apply {
                this.text = text; textSize = size
                setTextColor(Color.parseColor(color)); gravity = Gravity.CENTER
                setPadding(0, 14, 0, 14)
            }
        fun input(value: String): EditText = EditText(this).apply {
            setText(value); textSize = 19f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#12233d"))
        }
        fun button(text: String, color: String, action: () -> Unit): Button =
            Button(this).apply {
                this.text = text; textSize = 17f; setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor(color))
                setOnClickListener { action() }
            }

        root.addView(label("🎮 PS4 Transfer Pro", 31f, "#38bdf8"))
        root.addView(label("نقل وتثبيت ملفات PS4 من الهاتف", 17f, "#cbd5e1"))
        root.addView(label("عنوان IP الخاص بـ PS4", 16f))
        ipInput = input("192.168.0.103"); root.addView(ipInput)
        root.addView(label("منفذ FTP", 16f))
        portInput = input("2121"); root.addView(portInput)
        root.addView(button("🔍 اكتشاف PS4 تلقائياً", "#2563eb") { discover() })
        root.addView(button("✅ اختبار الاتصال", "#0891b2") { testConnection() })

        root.addView(label("طريقة النقل", 16f, "#38bdf8"))
        modeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                arrayOf("نقل FTP إلى مسار أختاره", "تثبيت PKG مباشرة على PS4")
            )
            setBackgroundColor(Color.parseColor("#12233d"))
        }
        root.addView(modeSpinner)

        root.addView(label("مسار الوجهة على PS4", 16f, "#38bdf8"))
        val pathSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity, android.R.layout.simple_spinner_dropdown_item, paths
            )
            setBackgroundColor(Color.parseColor("#12233d"))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                    if (::pathInput.isInitialized) pathInput.setText(paths[pos])
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        root.addView(pathSpinner)
        pathInput = input("/data/pkg"); root.addView(pathInput)
        root.addView(label("تقدر تعدّل المسار يدوياً في المربع اللي فوق", 14f, "#94a3b8"))

        root.addView(button("📁 اختيار ملف أو أكثر وإرساله", "#16a34a") { pickFiles() })
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
        }
        root.addView(progress)
        status = label("جاهز. اختر المسار ثم اختر الملف.", 17f, "#facc15")
        root.addView(status)
        root.addView(label(
            "الميزات الجاية: متصفح ملفات PS4، حذف وإعادة تسمية، استكمال النقل، " +
            "قائمة انتظار، سجل عمليات، ألوان ولغات، أيقونة احترافية.",
            14f, "#94a3b8"
        ))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun setStatus(text: String) = runOnUiThread { status.text = text }
    private fun ps4Ip() = ipInput.text.toString().trim()
    private fun ftpPort() = portInput.text.toString().toIntOrNull() ?: 2121

    private fun discover() {
        setStatus("جارٍ البحث عن PS4...")
        Thread {
            try {
                val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
                val ipInt = wifi.connectionInfo.ipAddress
                val prefix = "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}."
                val found = AtomicBoolean(false)
                val pool = Executors.newFixedThreadPool(50)
                for (i in 1..254) pool.execute {
                    if (found.get()) return@execute
                    try {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(prefix + i, ftpPort()), 350)
                            if (found.compareAndSet(false, true)) {
                                runOnUiThread { ipInput.setText(prefix + i) }
                                setStatus("تم العثور على PS4: ${prefix + i}")
                            }
                        }
                    } catch (_: Exception) {}
                }
                pool.shutdown()
                pool.awaitTermination(20, java.util.concurrent.TimeUnit.SECONDS)
                if (!found.get()) setStatus("لم يتم العثور على PS4. تأكد أن FTP شغال.")
            } catch (e: Exception) { setStatus("خطأ في الاكتشاف: ${e.message}") }
        }.start()
    }

    private fun testConnection() {
        setStatus("جارٍ الاتصال بـ ${ps4Ip()}:${ftpPort()} ...")
        Thread {
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ps4Ip(), ftpPort()), 5000)
                    val greeting = BufferedReader(InputStreamReader(s.getInputStream())).readLine() ?: ""
                    setStatus("نجح الاتصال. رد PS4: $greeting")
                }
            } catch (e: Exception) { setStatus("فشل الاتصال: ${e.message}") }
        }.start()
    }

    private fun pickFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(intent, 100)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 100 || resultCode != RESULT_OK || data == null) return
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        }
        data.data?.let { if (uris.isEmpty()) uris.add(it) }
        if (uris.isEmpty()) return
        if (modeSpinner.selectedItemPosition == 1) directInstall(uris[0])
        else Thread { uris.forEach { upload(it) } }.start()
    }

    private fun fileName(uri: Uri): String {
        var name = "file.bin"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) name = c.getString(idx)
        }
        return name
    }

    private fun fileSize(uri: Uri): Long = try {
        contentResolver.openAssetFileDescriptor(uri, "r")?.length ?: -1L
    } catch (_: Exception) { -1L }

    private fun upload(uri: Uri) {
        val name = fileName(uri)
        val destPath = pathInput.text.toString().trim().ifEmpty { "/data" }
        setStatus("جارٍ إرسال $name إلى $destPath ...")
        try {
            Socket().use { control ->
                control.connect(InetSocketAddress(ps4Ip(), ftpPort()), 8000)
                val reader = BufferedReader(InputStreamReader(control.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(control.getOutputStream()))
                fun readReply(): String {
                    var line = reader.readLine() ?: ""
                    while (line.length > 3 && line[3] == '-') line = reader.readLine() ?: break
                    return line
                }
                fun send(cmd: String): String {
                    writer.write(cmd + "\r\n"); writer.flush(); return readReply()
                }
                readReply()
                send("USER anonymous")
                send("PASS anonymous@example.com")
                send("TYPE I")
                send("MKD $destPath")
                val cwd = send("CWD $destPath")
                if (!cwd.startsWith("2")) throw Exception("المسار غير متاح: $destPath ($cwd)")
                val pasv = send("PASV")
                val nums = Regex("\\((\\d+),(\\d+),(\\d+),(\\d+),(\\d+),(\\d+)\\)")
                    .find(pasv)?.groupValues ?: throw Exception("رفض PASV: $pasv")
                val dataIp = "${nums[1]}.${nums[2]}.${nums[3]}.${nums[4]}"
                val dataPort = nums[5].toInt() * 256 + nums[6].toInt()
                Socket().use { dataSocket ->
                    dataSocket.connect(InetSocketAddress(dataIp, dataPort), 8000)
                    val stor = send("STOR $name")
                    if (!stor.startsWith("1")) throw Exception("رفض PS4 الإرسال: $stor")
                    val total = fileSize(uri)
                    val start = System.currentTimeMillis()
                    val input = contentResolver.openInputStream(uri)
                        ?: throw Exception("تعذر فتح الملف")
                    input.use { inp ->
                        dataSocket.getOutputStream().use { out ->
                            val buffer = ByteArray(262144)
                            var sent = 0L
                            while (true) {
                                val n = inp.read(buffer)
                                if (n <= 0) break
                                out.write(buffer, 0, n); sent += n
                                val sec = (System.currentTimeMillis() - start) / 1000.0
                                val mbps = if (sec > 0) sent / 1048576.0 / sec else 0.0
                                if (total > 0) {
                                    val pct = (sent * 100 / total).toInt()
                                    runOnUiThread { progress.progress = pct }
                                    setStatus("إرسال $name: $pct% | السرعة ${"%.1f".format(mbps)} MB/s")
                                }
                            }
                            out.flush()
                        }
                    }
                }
                val done = readReply()
                runOnUiThread { progress.progress = 100 }
                setStatus("اكتمل إرسال $name إلى $destPath. رد PS4: $done")
                send("QUIT")
            }
        } catch (e: Exception) { setStatus("فشل إرسال $name: ${e.message}") }
    }

    private fun directInstall(uri: Uri) {
        val name = fileName(uri)
        if (!name.lowercase().endsWith(".pkg")) {
            setStatus("التثبيت المباشر لملفات PKG فقط. اختر ملف .pkg")
            return
        }
        setStatus("جارٍ تجهيز التثبيت المباشر لـ $name ...")
        Thread {
            try {
                val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
                val ipInt = wifi.connectionInfo.ipAddress
                val phoneIp = "${ipInt and 0xff}.${ipInt shr 8 and 0xff}." +
                    "${ipInt shr 16 and 0xff}.${ipInt shr 24 and 0xff}"
                val server = ServerSocket(8080)
                Thread {
                    try {
                        server.accept().use { client ->
                            val req = BufferedReader(InputStreamReader(client.getInputStream()))
                            req.readLine()
                            while (true) {
                                val line = req.readLine()
                                if (line.isNullOrEmpty()) break
                            }
                            val total = fileSize(uri)
                            val out = client.getOutputStream()
                            val header = "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\n" +
                                "Content-Length: $total\r\nConnection: close\r\n\r\n"
                            out.write(header.toByteArray())
                            contentResolver.openInputStream(uri)?.use { inp ->
                                val buffer = ByteArray(262144)
                                var sent = 0L
                                while (true) {
                                    val n = inp.read(buffer)
                                    if (n <= 0) break
                                    out.write(buffer, 0, n); sent += n
                                    if (total > 0) {
                                        val pct = (sent * 100 / total).toInt()
                                        runOnUiThread { progress.progress = pct }
                                        setStatus("PS4 يثبّت $name: $pct%")
                                    }
                                }
                            }
                            out.flush()
                        }
                        setStatus("أرسل الهاتف $name كاملاً. تابع التثبيت على شاشة PS4.")
                    } catch (e: Exception) {
                        setStatus("توقف خادم التثبيت: ${e.message}")
                    } finally {
                        try { server.close() } catch (_: Exception) {}
                    }
                }.start()

                val pkgUrl = "http://$phoneIp:8080/${URLEncoder.encode(name, "UTF-8")}"
                val body = JSONObject().apply {
                    put("type", "direct")
                    put("packages", JSONArray().put(pkgUrl))
                }.toString()
                val conn = URL("http://${ps4Ip()}:12800/api/install")
                    .openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 8000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
                val code = conn.responseCode
                val reply = try {
                    (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.readText() ?: ""
                } catch (_: Exception) { "" }
                if (code in 200..299) {
                    setStatus("بدأ التثبيت المباشر على PS4. خلي التطبيق مفتوح لين يكمل.")
                } else {
                    setStatus("رفض PS4 التثبيت ($code): $reply. تأكد أن Remote Package Installer شغال.")
                    server.close()
                }
            } catch (e: Exception) {
                setStatus("فشل التثبيت المباشر: ${e.message}. تأكد أن Remote Package Installer شغال على PS4.")
            }
        }.start()
    }
}
