package com.abody.ps4transfer

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.io.*
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class SpeedGraph(context: Context) : View(context) {
    val points = mutableListOf<Float>()
    private val line = Paint().apply {
        color = Color.parseColor("#38bdf8"); strokeWidth = 5f
        style = Paint.Style.STROKE; isAntiAlias = true
    }
    private val fill = Paint().apply {
        color = Color.parseColor("#2238bdf8"); style = Paint.Style.FILL
    }
    private val grid = Paint().apply {
        color = Color.parseColor("#1e3a5f"); strokeWidth = 2f
    }
    fun addPoint(v: Float) {
        points.add(v)
        if (points.size > 60) points.removeAt(0)
        postInvalidate()
    }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        for (i in 1..3) c.drawLine(0f, h * i / 4, w, h * i / 4, grid)
        if (points.size < 2) return
        var max = 1f
        for (p in points) if (p > max) max = p
        val step = w / 59f
        val path = Path()
        for (i in points.indices) {
            val x = i * step
            val y = h - (points[i] / max) * (h - 20f) - 10f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val area = Path(path)
        area.lineTo((points.size - 1) * step, h)
        area.lineTo(0f, h); area.close()
        c.drawPath(area, fill)
        c.drawPath(path, line)
    }
}

class MainActivity : Activity() {
    private lateinit var ipInput: EditText
    private lateinit var portInput: EditText
    private lateinit var pathInput: EditText
    private lateinit var status: TextView
    private lateinit var logView: TextView
    private lateinit var progress: ProgressBar
    private lateinit var speedView: TextView
    private lateinit var connView: TextView
    private lateinit var queueView: TextView
    private lateinit var graph: SpeedGraph
    private lateinit var home: LinearLayout
    private lateinit var connect: LinearLayout
    private lateinit var files: LinearLayout
    private lateinit var settings: LinearLayout
    @Volatile private var paused = false
    @Volatile private var cancelled = false
    private val paths = arrayOf("/data", "/data/pkg", "/user/home",
        "/user/download", "/mnt/usb0", "/mnt/usb1", "/mnt/ext0", "/")

    private fun bg(color: String, r: Float = 36f) = GradientDrawable().apply {
        setColor(Color.parseColor(color)); cornerRadius = r
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
            setBackgroundColor(Color.parseColor("#050b16"))
        }
        fun label(t: String, s: Float, c: String = "#ffffff") = TextView(this).apply {
            text = t; textSize = s; setTextColor(Color.parseColor(c))
            gravity = Gravity.CENTER; setPadding(0, 12, 0, 12)
        }
        fun input(v: String) = EditText(this).apply {
            setText(v); textSize = 19f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); background = bg("#0e1e36", 28f)
            setPadding(20, 24, 20, 24)
        }
        fun btn(t: String, c: String, a: () -> Unit) = Button(this).apply {
            text = t; textSize = 17f; setTextColor(Color.WHITE); background = bg(c)
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.setMargins(0, 10, 0, 10); layoutParams = lp
            setOnClickListener { a() }
        }
        fun card() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg("#0a1628", 44f); setPadding(34, 28, 34, 28)
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.setMargins(0, 14, 0, 14); layoutParams = lp
        }
        fun section() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }

        root.addView(label("PS4 Transfer Pro", 32f, "#38bdf8"))
        root.addView(label("لوحة التحكم", 16f, "#94a3b8"))
        home = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        connect = section(); files = section(); settings = section()

        val sc = card()
        connView = label("غير متصل بعد", 19f, "#facc15")
        sc.addView(connView)
        sc.addView(btn("اختبار الاتصال الآن", "#0891b2") { testConnection() })
        home.addView(sc)

        val tc = card()
        tc.addView(label("مركز النقل", 21f, "#38bdf8"))
        graph = SpeedGraph(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 360)
            background = bg("#071426", 32f)
        }
        tc.addView(graph)
        speedView = label("السرعة: 0.0 MB/s", 17f, "#38bdf8")
        tc.addView(speedView)
        progress = ProgressBar(this, null,
            android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        tc.addView(progress)
        status = label("جاهز للنقل", 17f, "#facc15")
        tc.addView(status)
        queueView = label("قائمة الانتظار فارغة", 14f, "#94a3b8")
        tc.addView(queueView)
        home.addView(tc)

        val qc = card()
        qc.addView(label("مسار الوجهة على PS4", 15f, "#cbd5e1"))
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item, paths)
            background = bg("#0e1e36", 28f)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    if (::pathInput.isInitialized) pathInput.setText(paths[pos])
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        qc.addView(spinner)
        pathInput = input(prefs.getString("path", "/data") ?: "/data")
        qc.addView(pathInput)
        qc.addView(btn("إضافة نقل جديد", "#16a34a") { pickFiles() })
        qc.addView(btn("مسح الشبكة", "#2563eb") { discover() })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun small(t: String, c: String, a: () -> Unit) = Button(this).apply {
            text = t; setTextColor(Color.WHITE); background = bg(c)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { a() }
        }
        row.addView(small("إيقاف مؤقت", "#d97706") {
            paused = true; setStatus("تم الإيقاف المؤقت")
        })
        row.addView(small("استئناف", "#2563eb") {
            paused = false; setStatus("تم الاستئناف")
        })
        row.addView(small("إلغاء", "#dc2626") {
            cancelled = true; paused = false; setStatus("جارٍ إلغاء النقل")
        })
        qc.addView(row)
        home.addView(qc)

        val cc = card()
        cc.addView(label("اتصال جديد", 21f, "#38bdf8"))
        cc.addView(label("عنوان IP الخاص بـ PS4", 15f, "#cbd5e1"))
        ipInput = input(prefs.getString("ip", "192.168.0.103") ?: "192.168.0.103")
        cc.addView(ipInput)
        cc.addView(label("منفذ FTP", 15f, "#cbd5e1"))
        portInput = input(prefs.getString("port", "2121") ?: "2121")
        cc.addView(portInput)
        cc.addView(btn("اختبار الاتصال", "#0891b2") { testConnection() })
        cc.addView(btn("مسح الشبكة تلقائياً", "#2563eb") { discover() })
        cc.addView(btn("حفظ هذا الجهاز", "#7c3aed") { saveAll(); show(home) })
        connect.addView(cc)

        val fc = card()
        fc.addView(label("مدير الملفات", 21f, "#38bdf8"))
        fc.addView(label("يعرض ملفات المسار المكتوب في الرئيسية", 14f, "#94a3b8"))
        fc.addView(btn("عرض ملفات PS4", "#7c3aed") { listFiles() })
        fc.addView(btn("مجلد جديد", "#0891b2") { askName("اسم المجلد") { mkdir(it) } })
        fc.addView(btn("حذف ملف بالاسم", "#dc2626") {
            askName("اسم الملف للحذف") { deleteFile(it) }
        })
        files.addView(fc)

        val stc = card()
        stc.addView(label("الإعدادات المتقدمة", 21f, "#38bdf8"))
        stc.addView(label("وضع السرعة القصوى مفعّل", 15f, "#cbd5e1"))
        stc.addView(label("منع إطفاء الشاشة أثناء النقل مفعّل", 15f, "#cbd5e1"))
        stc.addView(btn("حفظ الإعدادات", "#2563eb") { saveAll(); show(home) })
        logView = label("سجل العمليات حيظهر هنا", 14f, "#cbd5e1")
        stc.addView(logView)
        settings.addView(stc)

        root.addView(home); root.addView(connect)
        root.addView(files); root.addView(settings)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = bg("#0a1628", 44f); setPadding(12, 12, 12, 12)
        }
        fun navBtn(t: String, s: LinearLayout) = Button(this).apply {
            text = t; textSize = 14f; setTextColor(Color.WHITE)
            background = bg("#12233d", 32f)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { show(s) }
        }
        nav.addView(navBtn("الرئيسية", home))
        nav.addView(navBtn("الاتصال", connect))
        nav.addView(navBtn("الملفات", files))
        nav.addView(navBtn("الإعدادات", settings))
        root.addView(nav)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun saveAll() {
        getSharedPreferences("ps4", MODE_PRIVATE).edit()
            .putString("ip", ps4Ip())
            .putString("port", portInput.text.toString())
            .putString("path", pathInput.text.toString()).apply()
        setStatus("تم الحفظ")
    }
    private fun show(s: LinearLayout) {
        home.visibility = View.GONE; connect.visibility = View.GONE
        files.visibility = View.GONE; settings.visibility = View.GONE
        s.visibility = View.VISIBLE
    }
    private fun setStatus(t: String) = runOnUiThread {
        status.text = t
        if (::logView.isInitialized) logView.text = t + "\n" + logView.text
    }
    private fun setConnected(ok: Boolean, t: String) = runOnUiThread {
        connView.text = t
        connView.setTextColor(Color.parseColor(if (ok) "#22c55e" else "#facc15"))
    }
    private fun ps4Ip() = ipInput.text.toString().trim()
    private fun ftpPort() = portInput.text.toString().toIntOrNull() ?: 2121
    private fun destPath() = pathInput.text.toString().trim().ifEmpty { "/data" }

    private fun askName(title: String, a: (String) -> Unit) {
        val e = EditText(this)
        AlertDialog.Builder(this).setTitle(title).setView(e)
            .setPositiveButton("تنفيذ") { _, _ ->
                val n = e.text.toString().trim()
                if (n.isNotEmpty()) a(n)
            }.setNegativeButton("إلغاء", null).show()
        show(home)
    }

    private fun discover() {
        setStatus("جارٍ مسح الشبكة")
        Thread {
            try {
                val wifi = applicationContext
                    .getSystemService(WIFI_SERVICE) as WifiManager
                val v = wifi.connectionInfo.ipAddress
                val prefix = "${v and 0xff}.${v shr 8 and 0xff}.${v shr 16 and 0xff}."
                val found = AtomicBoolean(false)
                val pool = Executors.newFixedThreadPool(50)
                for (i in 1..254) pool.execute {
                    if (found.get()) return@execute
                    try {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(prefix + i, ftpPort()), 350)
                            if (found.compareAndSet(false, true)) {
                                runOnUiThread { ipInput.setText(prefix + i) }
                                setConnected(true, "متصل: PS4 ${prefix + i}")
                                setStatus("تم العثور على PS4: ${prefix + i}")
                            }
                        }
                    } catch (_: Exception) {}
                }
                pool.shutdown()
                pool.awaitTermination(20, java.util.concurrent.TimeUnit.SECONDS)
                if (!found.get()) setStatus("لم يتم العثور على PS4")
            } catch (e: Exception) { setStatus("خطأ في المسح: ${e.message}") }
        }.start()
    }

    private fun testConnection() {
        setStatus("جارٍ الاتصال بـ ${ps4Ip()}")
        Thread {
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ps4Ip(), ftpPort()), 5000)
                    val g = BufferedReader(
                        InputStreamReader(s.getInputStream())).readLine() ?: ""
                    setConnected(true, "متصل: PS4 ${ps4Ip()}")
                    setStatus("نجح الاتصال. رد PS4: $g")
                }
            } catch (e: Exception) {
                setConnected(false, "غير متصل")
                setStatus("فشل الاتصال: ${e.message}")
            }
        }.start()
    }

    private fun pickFiles() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(i, 100)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc != 100 || res != RESULT_OK || data == null) return
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        }
        data.data?.let { if (uris.isEmpty()) uris.add(it) }
        if (uris.isEmpty()) return
        paused = false; cancelled = false
        runOnUiThread {
            queueView.text = "قائمة الانتظار:\n" +
                uris.joinToString("\n") { fileName(it) }
            graph.points.clear(); graph.invalidate()
        }
        Thread {
            for (u in uris) {
                if (cancelled) break
                upload(u)
            }
            runOnUiThread { queueView.text = "قائمة الانتظار فارغة" }
        }.start()
    }

    private fun fileName(uri: Uri): String {
        var name = "file.bin"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) name = c.getString(i)
        }
        return name
    }
    private fun fileSize(uri: Uri): Long = try {
        contentResolver.openAssetFileDescriptor(uri, "r")?.length ?: -1L
    } catch (_: Exception) { -1L }
    private fun fmt(bytes: Long): String = when {
        bytes >= 1073741824 -> "%.2f GB".format(bytes / 1073741824.0)
        bytes >= 1048576 -> "%.1f MB".format(bytes / 1048576.0)
        else -> "$bytes B"
    }

    private class Ftp(val reader: BufferedReader, val writer: BufferedWriter) {
        fun reply(): String {
            var line = reader.readLine() ?: ""
            while (line.length > 3 && line[3] == '-') {
                line = reader.readLine() ?: break
            }
            return line
        }
        fun send(cmd: String): String {
            writer.write(cmd + "\r\n"); writer.flush(); return reply()
        }
        fun data(): Socket {
            val pasv = send("PASV")
            val n = Regex("\\((\\d+),(\\d+),(\\d+),(\\d+),(\\d+),(\\d+)\\)")
                .find(pasv)?.groupValues ?: throw Exception("رفض PASV: $pasv")
            val ip = "${n[1]}.${n[2]}.${n[3]}.${n[4]}"
            val port = n[5].toInt() * 256 + n[6].toInt()
            return Socket().apply {
                sendBufferSize = 4194304; receiveBufferSize = 4194304
                tcpNoDelay = true
                connect(InetSocketAddress(ip, port), 8000)
            }
        }
    }

    private fun ftp(block: (Ftp) -> Unit) {
        Socket().use { control ->
            control.tcpNoDelay = true
            control.connect(InetSocketAddress(ps4Ip(), ftpPort()), 8000)
            val f = Ftp(
                BufferedReader(InputStreamReader(control.getInputStream())),
                BufferedWriter(OutputStreamWriter(control.getOutputStream()))
            )
            f.reply()
            f.send("USER anonymous")
            f.send("PASS anonymous@example.com")
            f.send("TYPE I")
            block(f)
            try { f.send("QUIT") } catch (_: Exception) {}
        }
    }

    private fun upload(uri: Uri) {
        val name = fileName(uri); val dest = destPath()
        setStatus("جارٍ إرسال $name إلى $dest")
        try {
            ftp { f ->
                f.send("MKD $dest")
                val cwd = f.send("CWD $dest")
                if (!cwd.startsWith("2")) throw Exception("المسار غير متاح: $cwd")
                f.data().use { ds ->
                    val stor = f.send("STOR $name")
                    if (!stor.startsWith("1")) throw Exception("رفض الإرسال: $stor")
                    val total = fileSize(uri)
                    var active = 0L
                    var last = System.currentTimeMillis()
                    var lastUi = 0L; var lastSent = 0L
                    val raw = contentResolver.openInputStream(uri)
                        ?: throw Exception("تعذر فتح الملف")
                    BufferedInputStream(raw, 1048576).use { inp ->
                        BufferedOutputStream(ds.getOutputStream(), 1048576).use { out ->
                            val buf = ByteArray(1048576)
                            var sent = 0L
                            while (true) {
                                while (paused && !cancelled) {
                                    Thread.sleep(250)
                                    last = System.currentTimeMillis()
                                }
                                if (cancelled) throw Exception("ألغيت النقل")
                                val n = inp.read(buf)
                                if (n <= 0) break
                                out.write(buf, 0, n); sent += n
                                val now = System.currentTimeMillis()
                                active += now - last; last = now
                                if (total > 0 && now - lastUi >= 500) {
                                    val dt = (now - lastUi) / 1000.0
                                    val instant = if (lastUi > 0 && dt > 0)
                                        (sent - lastSent) / 1048576.0 / dt else 0.0
                                    lastUi = now; lastSent = sent
                                    val avg = if (active > 0)
                                        sent / 1048576.0 / (active / 1000.0) else 0.0
                                    val pct = (sent * 100 / total).toInt()
                                    val remain = if (avg > 0)
                                        ((total - sent) / 1048576.0 / avg).toInt() else 0
                                    runOnUiThread {
                                        progress.progress = pct
                                        graph.addPoint(instant.toFloat())
                                        speedView.text =
                                            "السرعة ${"%.1f".format(instant)} MB/s | " +
                                            "المتوسط ${"%.1f".format(avg)} MB/s\n" +
    
