package com.abody.ps4transfer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import java.io.*
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private lateinit var ipInput: EditText
    private lateinit var portInput: EditText
    private lateinit var pathInput: EditText
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var logView: TextView

    @Volatile private var paused = false
    @Volatile private var cancelled = false

    private val paths = arrayOf(
        "/data/pkg", "/data", "/user/home", "/user/download",
        "/mnt/usb0", "/mnt/usb1", "/mnt/ext0", "/"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
            setBackgroundColor(Color.parseColor("#050b16"))
        }
        fun card(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            background = GradientDrawable().apply {
                cornerRadius = 36f
                setColor(Color.parseColor("#0d1b30"))
                setStroke(2, Color.parseColor("#1d3a5f"))
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, 14, 0, 14)
            }
        }
        fun label(text: String, size: Float, color: String = "#ffffff"): TextView =
            TextView(this).apply {
                this.text = text; textSize = size
                setTextColor(Color.parseColor(color)); gravity = Gravity.CENTER
                setPadding(0, 10, 0, 10)
            }
        fun input(value: String): EditText = EditText(this).apply {
            setText(value); textSize = 19f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#12233d"))
            }
        }
        fun button(text: String, color: String, action: () -> Unit): Button =
            Button(this).apply {
                this.text = text; textSize = 17f; setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = 28f
                    setColor(Color.parseColor(color))
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    setMargins(0, 8, 0, 8)
                }
                setOnClickListener { action() }
            }

        root.addView(label("🎮 PS4 Transfer Pro", 32f, "#38bdf8"))
        root.addView(label("مدير نقل ملفات PS4", 17f, "#94a3b8"))

        val connCard = card()
        connCard.addView(label("📡 الاتصال", 20f, "#38bdf8"))
        connCard.addView(label("عنوان IP الخاص بـ PS4", 15f, "#cbd5e1"))
        ipInput = input(prefs.getString("ip", "192.168.0.103")!!)
        connCard.addView(ipInput)
        connCard.addView(label("منفذ FTP", 15f, "#cbd5e1"))
        portInput = input(prefs.getString("port", "2121")!!)
        connCard.addView(portInput)
        connCard.addView(button("🔍 اكتشاف PS4 تلقائياً", "#2563eb") { discover() })
        connCard.addView(button("✅ اختبار الاتصال", "#0891b2") { testConnection() })
        root.addView(connCard)

        val destCard = card()
        destCard.addView(label("📂 مسار الوجهة", 20f, "#38bdf8"))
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
        destCard.addView(pathSpinner)
        pathInput = input(prefs.getString("path", "/data/pkg")!!)
        destCard.addView(pathInput)
        destCard.addView(button("🗂️ تصفح ملفات PS4 واختيار المجلد", "#7c3aed") {
            browse(pathInput.text.toString().trim().ifEmpty { "/" })
        })
        root.addView(destCard)

        val sendCard = card()
        sendCard.addView(label("🚀 النقل", 20f, "#38bdf8"))
        sendCard.addView(button("📁 اختيار ملف أو أكثر وإرساله", "#16a34a") { pickFiles() })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply {
            text = "⏸️ إيقاف مؤقت"; setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#d97706"))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { paused = true; setStatus("تم الإيقاف المؤقت. اضغط استئناف للمتابعة.") }
        })
        row.addView(Button(this).apply {
            text = "▶️ استئناف"; setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0891b2"))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { paused = false; setStatus("تم الاستئناف...") }
        })
        row.addView(Button(this).apply {
            text = "✖️ إلغاء"; setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#dc2626"))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { cancelled = true; paused = false; setStatus("جارٍ الإلغاء...") }
        })
        sendCard.addView(row)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
        }
        sendCard.addView(progress)
        status = label("جاهز. تصفح واختر المجلد، ثم اختر الملف.", 17f, "#facc15")
        sendCard.addView(status)
        root.addView(sendCard)

        val logCard = card()
        logCard.addView(label("🧾 سجل العمليات", 20f, "#38bdf8"))
        logView = label("لا توجد عمليات بعد.", 14f, "#cbd5e1")
        logCard.addView(logView)
        root.addView(logCard)

        root.addView(label("🏠 الرئيسية   📡 الاتصال   📁 الملفات   ⚙️ الإعدادات", 15f, "#38bdf8"))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun savePrefs() {
        getSharedPreferences("ps4", MODE_PRIVATE).edit()
            .putString("ip", ps4Ip())
            .putString("port", portInput.text.toString())
            .putString("path", pathInput.text.toString())
            .apply()
    }

    private fun setStatus(text: String) = runOnUiThread { status.text = text }
    private fun addLog(text: String) = runOnUiThread {
        logView.text = text + "\n" + logView.text
    }
    private fun ps4Ip() = ipInput.text.toString().trim()
    private fun ftpPort() = portInput.text.toString().toIntOrNull() ?: 2121

    private class Ftp(val ip: String, val port: Int) : Closeable {
        private val control = Socket()
        private lateinit var reader: BufferedReader
        private lateinit var writer: BufferedWriter

        fun connect() {
            control.connect(InetSocketAddress(ip, port), 8000)
            reader = BufferedReader(InputStreamReader(control.getInputStream()))
            writer = BufferedWriter(OutputStreamWriter(control.getOutputStream()))
            readReply()
            send("USER anonymous")
            send("PASS anonymous@example.com")
            send("TYPE I")
        }

        fun readReply(): String {
            var line = reader.readLine() ?: ""
            while (line.length > 3 && line[3] == '-') line = reader.readLine() ?: break
            return line
        }

        fun send(cmd: String): String {
            writer.write(cmd + "\r\n"); writer.flush(); return readReply()
        }

        fun openData(): Socket {
            val pasv = send("PASV")
            val nums = Regex("\\((\\d+),(\\d+),(\\d+),(\\d+),(\\d+),(\\d+)\\)")
                .find(pasv)?.groupValues ?: throw Exception("رفض PASV: $pasv")
            val dataIp = "${nums[1]}.${nums[2]}.${nums[3]}.${nums[4]}"
            val dataPort = nums[5].toInt() * 256 + nums[6].toInt()
            return Socket().apply {
                connect(InetSocketAddress(dataIp, dataPort), 8000)
            }
        }

        override fun close() {
            try { send("QUIT") } catch (_: Exception) {}
            try { control.close() } catch (_: Exception) {}
        }
    }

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
                                runOnUiThread { ipInput.setText(prefix + i); savePrefs() }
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
        savePrefs()
        setStatus("جارٍ الاتصال بـ ${ps4Ip()}:${ftpPort()} ...")
        Thread {
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ps4Ip(), ftpPort()), 5000)
                    val greeting = BufferedReader(InputStreamReader(s.getInputStream())).readLine() ?: ""
                    setStatus("نجح الاتصال. رد PS4: $greeting")
                    addLog("✅ اتصال ناجح بـ ${ps4Ip()}")
                }
            } catch (e: Exception) { setStatus("فشل الاتصال: ${e.message}") }
        }.start()
    }

    private fun browse(path: String) {
        savePrefs()
        setStatus("جارٍ فتح $path ...")
        Thread {
            try {
                val names = mutableListOf<String>()
                val isDir = mutableListOf<Boolean>()
                Ftp(ps4Ip(), ftpPort()).use { ftp ->
                    ftp.connect()
                    val cwd = ftp.send("CWD $path")
                    if (!cwd.startsWith("2")) throw Exception("تعذر فتح $path ($cwd)")
                    ftp.openData().use { data ->
                        val list = ftp.send("LIST")
                        if (!list.startsWith("1")) throw Exception("رفض العرض: $list")
                        BufferedReader(InputStreamReader(data.getInputStream()))
                            .readLines().forEach { line ->
                                val parts = line.trim().split(Regex("\\s+"), 9)
                                if (parts.size == 9) {
                                    val name = parts[8]
                                    if (name != "." && name != "..") {
                                        names.add(name)
                                        isDir.add(line.startsWith("d"))
                                    }
                                }
                            }
                    }
                    ftp.readReply()
                }
                runOnUiThread {
                    val items = mutableListOf("✅ اختيار هذا المجلد: $path")
                    if (path != "/") items.add("⬆️ الرجوع للمجلد اللي قبله")
                    names.indices.sortedByDescending { isDir[it] }.forEach { i ->
                        items.add(if (isDir[i]) "📁 ${names[i]}" else "📄 ${names[i]}")
                    }
                    val sorted = names.indices.sortedByDescending { isDir[it] }
                    AlertDialog.Builder(this)
                        .setTitle(path)
                        .setItems(items.toTypedArray()) { _, which ->
                            when {
                                which == 0 -> {
                                    pathInput.setText(path); savePrefs()
                                    setStatus("تم اختيار المجلد: $path")
                                }
                                path != "/" && which == 1 -> {
                                    val parent = path.trimEnd('/').substringBeforeLast('/', "")
                                    browse(if (parent.isEmpty()) "/" else parent)
                                }
                                else -> {
                                    val offset = if (path != "/") 2 else 1
                                    val idx = sorted[which - offset]
                                    if (isDir[idx]) {
                                        browse(path.trimEnd('/') + "/" + names[idx])
                                    } else {
                                        setStatus("هذا ملف: ${names[idx]}. اختر مجلداً للوجهة.")
                                    }
                                }
                            }
                        }
                        .setNegativeButton("إغلاق", null)
                        .show()
                    setStatus("اختر مجلداً، أو اضغط اختيار هذا المجلد.")
                }
            } catch (e: Exception) { setStatus("فشل التصفح: ${e.message}") }
        }.start()
    }

    private fun pickFiles() {
        savePrefs()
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
        paused = false; cancelled = false
        Thread { uris.forEach { if (!cancelled) upload(it) } }.start()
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
            Ftp(ps4Ip(), ftpPort()).use { ftp ->
                ftp.connect()
                ftp.send("MKD $destPath")
                val cwd = ftp.send("CWD $destPath")
                if (!cwd.startsWith("2")) throw Exception("المسار غير متاح: $destPath ($cwd)")
                ftp.openData().use { dataSocket ->
                    val stor = ftp.send("STOR $name")
                    if (!stor.startsWith("1")) throw Exception("رفض PS4 الإرسال: $stor")
                    val total = fileSize(uri)
                    var activeMs = 0L
                    val input = contentResolver.openInputStream(uri)
                        ?: throw Exception("تعذر فتح الملف")
                    input.use { inp ->
                        dataSocket.getOutputStream().use { out ->
                            val buffer = ByteArray(262144)
                            var sent = 0L
                            while (true) {
                                if (cancelled) throw Exception("تم الإلغاء من المستخدم")
                                while (paused && !cancelled) Thread.sleep(300)
                                val t0 = System.currentTimeMillis()
                                val n = inp.read(buffer)
                                if (n <= 0) break
                                out.write(buffer, 0, n); sent += n
                                activeMs += System.currentTimeMillis() - t0
                                val sec = activeMs / 1000.0
                                val mbps = if (sec > 0) sent / 1048576.0 / sec else 0.0
                                if (total > 0) {
                                    val pct = (sent * 100 / total).toInt()
                                    val eta = if (mbps > 0)
                                        ((total - sent) / 1048576.0 / mbps).toInt() else 0
                                    runOnUiThread { progress.progress = pct }
                                    setStatus(
                                        "إرسال $name: $pct% | ${"%.1f".format(mbps)} MB/s | متبقي $eta ثانية"
                                    )
                                }
                            }
                            out.flush()
                        }
                    }
                }
                if (cancelled) throw Exception("تم الإلغاء من المستخدم")
                val done = ftp.readReply()
                runOnUiThread { progress.progress = 100 }
                setStatus("اكتمل إرسال $name إلى $destPath. رد PS4: $done")
                addLog("✅ $name ← $destPath")
            }
        } catch (e: Exception) {
            setStatus("توقف إرسال $name: ${e.message}")
            addLog("⚠️ $name: ${e.message}")
        }
    }
}
