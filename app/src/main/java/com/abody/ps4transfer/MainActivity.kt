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
    private val linePaint = Paint().apply {
        color = Color.parseColor("#38bdf8"); strokeWidth = 5f
        style = Paint.Style.STROKE; isAntiAlias = true
    }
    private val fillPaint = Paint().apply {
        color = Color.parseColor("#2238bdf8"); style = Paint.Style.FILL
    }
    private val gridPaint = Paint().apply {
        color = Color.parseColor("#1e3a5f"); strokeWidth = 2f
    }
    fun addPoint(value: Float) {
        points.add(value)
        if (points.size > 60) points.removeAt(0)
        postInvalidate()
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        for (i in 1..3) canvas.drawLine(0f, h * i / 4, w, h * i / 4, gridPaint)
        if (points.size < 2) return
        val max = maxOf(points.maxOrNull() ?: 1f, 1f)
        val stepX = w / 59f
        val path = Path()
        points.forEachIndexed { i, v ->
            val x = i * stepX
            val y = h - (v / max) * (h - 20f) - 10f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val fill = Path(path)
        fill.lineTo((points.size - 1) * stepX, h)
        fill.lineTo(0f, h); fill.close()
        canvas.drawPath(fill, fillPaint)
        canvas.drawPath(path, linePaint)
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
    private lateinit var homeSection: LinearLayout
    private lateinit var connectSection: LinearLayout
    private lateinit var filesSection: LinearLayout
    private lateinit var settingsSection: LinearLayout

    @Volatile private var paused = false
    @Volatile private var cancelled = false

    private val paths = arrayOf(
        "/data", "/data/pkg", "/user/home", "/user/download",
        "/mnt/usb0", "/mnt/usb1", "/mnt/ext0", "/"
    )

    private fun bg(color: String, radius: Float = 36f): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor(color)); cornerRadius = radius
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
            setBackgroundColor(Color.parseColor("#050b16"))
        }
        fun label(text: String, size: Float, color: String = "#ffffff"): TextView =
            TextView(this).apply {
                this.text = text; textSize = size
                setTextColor(Color.parseColor(color)); gravity = Gravity.CENTER
                setPadding(0, 12, 0, 12)
            }
        fun input(value: String): EditText = EditText(this).apply {
            setText(value); textSize = 19f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); background = bg("#0e1e36", 28f)
            setPadding(20, 24, 20, 24)
        }
        fun button(text: String, color: String, action: () -> Unit): Button =
            Button(this).apply {
                this.text = text; textSize = 17f; setTextColor(Color.WHITE)
                background = bg(color)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ); lp.setMargins(0, 10, 0, 10); layoutParams = lp
                setOnClickListener { action() }
            }
        fun card(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg("#0a1628", 44f)
            setPadding(34, 28, 34, 28)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ); lp.setMargins(0, 14, 0, 14); layoutParams = lp
        }

        root.addView(label("PS4 Transfer Pro", 32f, "#38bdf8"))
        root.addView(label("لوحة التحكم", 16f, "#94a3b8"))

        homeSection = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        connectSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }
        filesSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }
        settingsSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }

        val statusCard = card()
        connView = label("غير متصل بعد", 19f, "#facc15")
        statusCard.addView(connView)
        statusCard.addView(button("اختبار الاتصال الآن", "#0891b2") { testConnection() })
        homeSection.addView(statusCard)

        val transferCard = card()
        transferCard.addView(label("مركز النقل", 21f, "#38bdf8"))
        graph = SpeedGraph(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 360
            )
            background = bg("#071426", 32f)
        }
        transferCard.addView(graph)
        speedView = label("السرعة: 0.0 MB/s", 17f, "#38bdf8")
        transferCard.addView(speedView)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
        }
        transferCard.addView(progress)
        status = label("جاهز للنقل", 17f, "#facc15")
        transferCard.addView(status)
        queueView = label("قائمة الانتظار فارغة", 14f, "#94a3b8")
        transferCard.addView(queueView)
        homeSection.addView(transferCard)

        val quickCard = card()
        quickCard.addView(label("مسار الوجهة على PS4", 15f, "#cbd5e1"))
        val pathSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity, android.R.layout.simple_spinner_dropdown_item, paths
            )
            background = bg("#0e1e36", 28f)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    if (::pathInput.isInitialized) pathInput.setText(paths[pos])
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        quickCard.addView(pathSpinner)
        pathInput = input(prefs.getString("path", "/data") ?: "/data")
        quickCard.addView(pathInput)
        quickCard.addView(button("إضافة نقل جديد", "#16a34a") { pickFiles() })
        quickCard.addView(button("مسح الشبكة", "#2563eb") { discover() })
        val controlRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun smallBtn(text: String, color: String, action: () -> Unit): Button =
            Button(this).apply {
                this.text = text; setTextColor(Color.WHITE); background = bg(color)
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
                setOnClickListener { action() }
            }
        controlRow.addView(smallBtn("إيقاف مؤقت", "#d97706") {
            paused = true; setStatus("تم الإيقاف المؤقت. اضغط استئناف للمتابعة.")
        })
        controlRow.addView(smallBtn("استئناف", "#2563eb") {
            paused = false; setStatus("تم الاستئناف...")
        })
        controlRow.addView(smallBtn("إلغاء", "#dc2626") {
            cancelled = true; paused = false; setStatus("جارٍ إلغاء النقل...")
        })
        quickCard.addView(controlRow)
        homeSection.addView(quickCard)

        val connectCard = card()
        connectCard.addView(label("اتصال جديد", 21f, "#38bdf8"))
        connectCard.addView(label("عنوان IP الخاص بـ PS4", 15f, "#cbd5e1"))
        ipInput = input(prefs.getString("ip", "192.168.0.103") ?: "192.168.0.103")
        connectCard.addView(ipInput)
        connectCard.addView(label("منفذ FTP", 15f, "#cbd5e1"))
        portInput = input(prefs.getString("port", "2121") ?: "2121")
        connectCard.addView(portInput)
        connectCard.addView(button("اختبار الاتصال", "#0891b2") { testConnection() })
        connectCard.addView(button("مسح الشبكة تلقائياً", "#2563eb") { discover() })
        connectCard.addView(button("حفظ هذا الجهاز", "#7c3aed") {
            prefs.edit()
                .putString("ip", ps4Ip())
                .putString("port", portInput.text.toString())
                .putString("path", pathInput.text.toString())
                .apply()
            setStatus("تم حفظ الجهاز ${ps4Ip()}")
            showSection(homeSection)
        })
        connectCard.addView(label(
            "الجهاز المحفوظ: " + (prefs.getString("ip", "لا يوجد") ?: "لا يوجد"),
            15f, "#94a3b8"
        ))
        connectSection.addView(connectCard)

        val filesCard = card()
        filesCard.addView(label("مدير الملفات", 21f, "#38bdf8"))
        filesCard.addView(label("يعرض ملفات المسار المكتوب في الرئيسية", 14f, "#94a3b8"))
        filesCard.addView(button("عرض ملفات PS4", "#7c3aed") { listFiles() })
        filesCard.addView(button("مجلد جديد", "#0891b2") { askName("اسم المجلد") { mkdir(it) } })
        filesCard.addView(button("حذف ملف بالاسم", "#dc2626") { askName("اسم الملف للحذف") { deleteFile(it) } })
        filesSection.addView(filesCard)

        val settingsCard = card()
        settingsCard.addView(label("الإعدادات المتقدمة", 21f, "#38bdf8"))
        settingsCard.addView(label(
            "وضع السرعة القصوى مفعّل: قطعة نقل 1MB وذاكرة شبكة 4MB",
            15f, "#cbd5e1"
        ))
        settingsCard.addView(label(
            "منع إطفاء الشاشة أثناء النقل مفعّل",
            15f, "#cbd5e1"
        ))
        settingsCard.addView(button("حفظ الإعدادات", "#2563eb") {
            prefs.edit()
                .putString("ip", ps4Ip())
                .putString("port", portInput.text.toString())
                .putString("path", pathInput.text.toString())
                .apply()
            setStatus("تم حفظ الإعدادات")
            showSection(homeSection)
        })
        logView = label("سجل العمليات حيظهر هنا", 14f, "#cbd5e1")
        settingsCard.addView(logView)
        settingsSection.addView(settingsCard)

        root.addView(homeSection)
        root.addView(connectSection)
        root.addView(filesSection)
        root.addView(settingsSection)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = bg("#0a1628", 44f); setPadding(12, 12, 12, 12)
        }
        fun navBtn(text: String, section: LinearLayout): Button = Button(this).apply {
            this.text = text; textSize = 14f
            setTextColor(Color.WHITE); background = bg("#12233d", 32f)
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
            setOnClickListener { showSection(section) }
        }
        nav.addView(navBtn("الرئيسية", homeSection))
        nav.addView(navBtn("الاتصال", connectSection))
        nav.addView(navBtn("الملفات", filesSection))
        nav.addView(navBtn("الإعدادات", settingsSection))
        root.addView(nav)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun showSection(section: LinearLayout) {
        homeSection.visibility = View.GONE
        connectSection.visibility = View.GONE
        filesSection.visibility = View.GONE
        settingsSection.visibility = View.GONE
        section.visibility = View.VISIBLE
    }

    private fun setStatus(text: String) = runOnUiThread {
        status.text = text
        if (::logView.isInitialized) logView.text = text + "\n" + logView.text
    }

    private fun setConnected(ok: Boolean, text: String) = runOnUiThread {
        connView.text = if (ok) "متصل  ●  $text" else text
        connView.setTextColor(
            Color.parseColor(if (ok) "#22c55e" else "#facc15")
        )
    }

    private fun ps4Ip() = ipInput.text.toString().trim()
    private fun ftpPort() = portInput.text.toString().toIntOrNull() ?: 2121
    private fun destPath() = pathInput.text.toString().trim().ifEmpty { "/data" }

    private fun askName(title: String, action: (String) -> Unit) {
        val edit = EditText(this)
        AlertDialog.Builder(this)
            .setTitle(title).setView(edit)
            .setPositiveButton("تنفيذ") { _, _ ->
                val name = edit.text.toString().trim()
                if (name.isNotEmpty()) action(name)
            }
            .setNegativeButton("إلغاء", null)
            .show()
        showSection(homeSection)
    }

    private fun discover() {
        setStatus("جارٍ مسح الشبكة...")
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
                                setConnected(true, "PS4 ${prefix + i}")
                                setStatus("تم العثور على PS4: ${prefix + i}")
                            }
                        }
                    } catch (_: Exception) {}
                }
                pool.shutdown()
                pool.awaitTermination(20, java.util.concurrent.TimeUnit.SECONDS)
                if (!found.get()) setStatus("لم يتم العثور على PS4. تأكد أن FTP شغال.")
            } catch (e: Exception) { setStatus("خطأ في المسح: ${e.message}") }
        }.start()
    }

    private fun testConnection() {
        setStatus("جارٍ الاتصال بـ ${ps4Ip()}:${ftpPort()} ...")
        Thread {
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ps4Ip(), ftpPort()), 5000)
                    val greeting = BufferedReader(
                        InputStreamReader(s.getInputStream())
                    ).readLine() ?: ""
                    setConnected(true, "PS4 ${ps4Ip()}")
                    setStatus("نجح الاتصال. رد PS4: $greeting")
                }
            } catch (e: Exception) {
                setConnected(false, "غير متصل")
                setStatus("فشل الاتصال: ${e.message}")
            }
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
        paused = false; cancelled = false
        runOnUiThread {
            queueView.text = "قائمة الانتظار:\n" +
                uris.joinToString("\n") { fileName(it) }
            graph.points.clear(); graph.invalidate()
        }
        Thread {
            for (uri in uris) {
                if (cancelled) break
                upload(uri)
            }
            runOnUiThread { queueView.text = "قائمة الانتظار فارغة" }
        }.start()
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

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1073741824 -> "%.2f GB".format(bytes / 1073741824.0)
        bytes >= 1048576 -> "%.1f MB".format(bytes / 1048576.0)
        else -> "$bytes B"
    }

    private class Ftp(
        val reader: BufferedReader,
        val writer: BufferedWriter
    ) {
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
                sendBufferSize = 4194304
                receiveBufferSize = 4194304
                tcpNoDelay = true
                connect(InetSocketAddress(dataIp, dataPort), 8000)
            }
        }
    }

    private fun connectFtp(block: (Ftp) -> Unit) {
        Socket().use { control ->
            control.tcpNoDelay = true
            control.connect(InetSocketAddress(ps4Ip(), ftpPort()), 8000)
            val ftp = Ftp(
                BufferedReader(InputStreamReader(control.getInputStream())),
                BufferedWriter(OutputStreamWriter(control.getOutputStream()))
            )
            ftp.readReply()
            ftp.send("USER anonymous")
            ftp.send("PASS anonymous@example.com")
            ftp.send("TYPE I")
            block(ftp)
            try { ftp.send("QUIT") } catch (_: Exception) {}
        }
    }

    private fun upload(uri: Uri) {
        val name = fileName(uri)
        val dest = destPath()
        setStatus("جارٍ إرسال $name إلى $dest ...")
        try {
            connectFtp { ftp ->
                ftp
