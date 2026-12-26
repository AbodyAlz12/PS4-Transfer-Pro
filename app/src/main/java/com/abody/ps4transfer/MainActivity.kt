package com.abody.ps4transfer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.ServerSocket
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.Locale

class MainActivity : Activity() {

    private val bg = Color.parseColor("#0B1220")
    private val cardColor = Color.parseColor("#16213A")
    private val blue = Color.parseColor("#1E88E5")
    private val gray = Color.parseColor("#9FB3C8")

    private lateinit var pages: MutableList<LinearLayout>
    private lateinit var navBtns: MutableList<TextView>
    private lateinit var ipInput: EditText
    private lateinit var portInput: EditText
    private lateinit var destInput: EditText
    private lateinit var statusText: TextView
    private lateinit var connText: TextView
    private lateinit var speedText: TextView
    private lateinit var pickedBox: LinearLayout
    private lateinit var filesBox: LinearLayout
    private lateinit var pathText: TextView
    private lateinit var progress: ProgressBar
    private var picked: List<Uri> = emptyList()
    private var currentPath = "/data/pkg"
    private var pendingDownloadName = ""
    private var sortBySize = false
    private var searchTerm = ""
    private lateinit var installUrlInput: EditText
    private lateinit var downloadUrlInput: EditText
    private var pendingDirectDownloadUrl: String = ""
    private var installPkgUri: Uri? = null
    private var installPkgName: String = ""
    @Volatile private var installRemoteUrl: String = ""
    @Volatile private var pkgServer: ServerSocket? = null
    @Volatile private var pkgServerToken: String = ""

    private fun rounded(color: Int, radius: Float): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = radius
        return d
    }

    private fun text(t: String, size: Float, color: Int, bold: Boolean): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size
        v.setTextColor(color)
        if (bold) v.typeface = Typeface.DEFAULT_BOLD
        return v
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = rounded(cardColor, 36f)
        c.setPadding(36, 30, 36, 30)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 0, 0, 28)
        c.layoutParams = lp
        return c
    }

    private fun smallBtn(t: String, action: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.textSize = 14f
        b.setTextColor(Color.WHITE)
        b.background = rounded(blue, 30f)
        b.setPadding(10, 26, 10, 26)
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.setMargins(8, 8, 8, 8)
        b.layoutParams = lp
        b.setOnClickListener { action() }
        return b
    }

    private fun row(): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        return r
    }

    private fun input(value: String): EditText {
        val v = EditText(this)
        v.setText(value)
        v.setTextColor(Color.WHITE)
        v.setHintTextColor(gray)
        v.background = rounded(Color.parseColor("#0F1A2E"), 24f)
        v.setPadding(30, 26, 30, 26)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 10, 0, 20)
        v.layoutParams = lp
        return v
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        currentPath = prefs.getString("dest", "/data/pkg") ?: "/data/pkg"

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.setPadding(40, 36, 40, 20)
        header.addView(text("⚙", 22f, Color.WHITE, false))
        val title = text("PS4 Transfer Pro", 21f, Color.WHITE, true)
        title.gravity = Gravity.CENTER
        title.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        header.addView(title)
        header.addView(text("🎮", 20f, Color.WHITE, false))
        root.addView(header)

        val frame = FrameLayout(this)
        frame.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        )
        root.addView(frame)

        pages = mutableListOf()
        fun page(): LinearLayout {
            val scroll = ScrollView(this)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.setPadding(36, 20, 36, 36)
            scroll.addView(col)
            frame.addView(scroll)
            pages.add(col)
            return col
        }

        // ===== الرئيسية =====
        val home = page()
        val connCard = card()
        connText = text("🔴 غير متصل", 17f, Color.WHITE, true)
        connCard.addView(connText)
        connCard.addView(text("اضغط اختبار الاتصال من قائمة الاتصال", 13f, gray, false))
        home.addView(connCard)

        home.addView(text("مركز النقل", 19f, Color.WHITE, true))
        val transferCard = card()
        statusText = text("الحالة: جاهز", 15f, Color.WHITE, false)
        transferCard.addView(statusText)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        progress.max = 100
        transferCard.addView(progress)
        speedText = text("", 14f, gray, false)
        transferCard.addView(speedText)
        home.addView(transferCard)

        val r1 = row()
        r1.addView(smallBtn("➕ نقل جديد") { pickFiles() })
        r1.addView(smallBtn("📡 مسح الشبكة") { discover() })
        home.addView(r1)
        val r2 = row()
        r2.addView(smallBtn("⬆ بدء الرفع") { upload() })
        r2.addView(smallBtn("📁 ملفات PS4") { showPage(2) })
        home.addView(r2)

        home.addView(text("الملفات المختارة", 17f, Color.WHITE, true))
        pickedBox = LinearLayout(this)
        pickedBox.orientation = LinearLayout.VERTICAL
        pickedBox.addView(text("ما اخترت شيء بعد، اضغط نقل جديد", 13f, gray, false))
        home.addView(pickedBox)

        home.addView(text("تنزيل مباشر من رابط", 19f, Color.WHITE, true))
        val directDownloadCard = card()
        directDownloadCard.addView(text("الصق رابط الملف لتحميله إلى ذاكرة الهاتف. يدعم روابط HTTP وHTTPS.", 13f, gray, false))
        downloadUrlInput = input("")
        downloadUrlInput.hint = "https://example.com/file.pkg"
        directDownloadCard.addView(downloadUrlInput)
        val directDownloadRow = row()
        directDownloadRow.addView(smallBtn("⬇ تنزيل إلى الهاتف") { startDirectDownload() })
        directDownloadCard.addView(directDownloadRow)
        home.addView(directDownloadCard)

        home.addView(text("تثبيت PKG على PS4", 19f, Color.WHITE, true))
        val installCard = card()
        installCard.addView(text("اختر ملف PKG من الهاتف أو أدخل رابط تحميل مباشر. يجب تشغيل Remote Package Installer على PS4.", 13f, gray, false))
        val installPickRow = row()
        installPickRow.addView(smallBtn("📦 اختيار ملف PKG") { pickInstallPkg() })
        installCard.addView(installPickRow)
        val selectedPkgLabel = text("لم يتم اختيار ملف PKG", 12f, gray, false)
        selectedPkgLabel.tag = "install_pkg_label"
        installCard.addView(selectedPkgLabel)
        installCard.addView(text("أو رابط مباشر يبدأ بـ http:// أو https://", 13f, gray, false))
        installUrlInput = input("")
        installUrlInput.hint = "https://example.com/game.pkg"
        installCard.addView(installUrlInput)
        val installActions = row()
        installActions.addView(smallBtn("🚀 بدء التثبيت") { installPkg() })
        installActions.addView(smallBtn("⏹ إيقاف خادم الملف") { stopPkgServer() })
        installCard.addView(installActions)
        home.addView(installCard)

        // ===== الاتصال =====
        val conn = page()
        conn.addView(text("اتصال جديد", 19f, Color.WHITE, true))
        val connForm = card()
        connForm.addView(text("عنوان IP متاع PS4", 14f, gray, false))
        ipInput = input(prefs.getString("ip", "192.168.1.50") ?: "192.168.1.50")
        connForm.addView(ipInput)
        connForm.addView(text("منفذ FTP", 14f, gray, false))
        portInput = input(prefs.getString("port", "2121") ?: "2121")
        connForm.addView(portInput)
        connForm.addView(text("مسار الوجهة على PS4", 14f, gray, false))
        destInput = input(currentPath)
        connForm.addView(destInput)
        conn.addView(connForm)
        val r3 = row()
        r3.addView(smallBtn("🔌 اختبار الاتصال") { testConnection() })
        r3.addView(smallBtn("📡 مسح تلقائي") { discover() })
        conn.addView(r3)
        val savedCard = card()
        savedCard.addView(text("🎮 الجهاز المحفوظ", 16f, Color.WHITE, true))
        savedCard.addView(text("يتحفظ IP والمنفذ والمسار تلقائياً بعد كل عملية", 13f, gray, false))
        conn.addView(savedCard)

        // ===== الملفات =====
        val files = page()
        files.addView(text("مدير الملفات", 19f, Color.WHITE, true))
        val pathCard = card()
        pathText = text("📂 " + currentPath, 15f, Color.WHITE, true)
        pathCard.addView(pathText)
        pathCard.addView(text("اضغط على مجلد للدخول، واضغط مطولاً على ملف للحذف", 12f, gray, false))
        files.addView(pathCard)
        val r4 = row()
        r4.addView(smallBtn("🔄 عرض الملفات") { showFiles() })
        r4.addView(smallBtn("⬆ المجلد الأعلى") { goUp() })
        files.addView(r4)
        val r5 = row()
        r5.addView(smallBtn("➕ مجلد جديد") {
            askName("اسم المجلد الجديد") { makeFolder(it) }
        })
        r5.addView(smallBtn("🏠 /data/pkg") {
            currentPath = "/data/pkg"
            destInput.setText(currentPath)
            pathText.text = "📂 " + currentPath
            showFiles()
        })
        files.addView(r5)
        val r6 = row()
        r6.addView(smallBtn("🔎 بحث") { askName("ابحث عن ملف أو مجلد") { searchTerm = it.trim(); showFiles() } })
        r6.addView(smallBtn("↕ ترتيب: " + if (sortBySize) "الحجم" else "الاسم") { sortBySize = !sortBySize; showFiles() })
        files.addView(r6)
        filesBox = LinearLayout(this)
        filesBox.orientation = LinearLayout.VERTICAL
        filesBox.addView(text("اضغط عرض الملفات باش تظهر هنا", 13f, gray, false))
        files.addView(filesBox)

        // ===== الإعدادات =====
        val settings = page()
        settings.addView(text("الإعدادات والميزات", 19f, Color.WHITE, true))
        val perf = card()
        perf.addView(text("إعدادات الأداء", 16f, Color.WHITE, true))
        perf.addView(switchRow("منع إطفاء الشاشة أثناء النقل", "awake"))
        perf.addView(text("أزلت الخيارات الوهمية التي لم تكن تغيّر أداء النقل فعلياً. ستظهر هنا فقط الإعدادات التي تم ربطها بوظائف حقيقية.", 12f, gray, false))
        settings.addView(perf)
        val info = card()
        info.addView(text("ℹ عن التطبيق", 16f, Color.WHITE, true))
        info.addView(text("PS4 Transfer Pro\nنقل ملفات PKG من الهاتف إلى PS4 عبر FTP\nالمنفذ الافتراضي 2121", 13f, gray, false))
        settings.addView(info)
        val historyRow = row()
        historyRow.addView(smallBtn("📜 سجل النقل") { showHistory() })
        settings.addView(historyRow)

        // ===== شريط القوائم تحت =====
        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(Color.parseColor("#0F1A2E"))
        nav.setPadding(10, 14, 10, 14)
        navBtns = mutableListOf()
        val labels = listOf("🏠\nالرئيسية", "🔌\nالاتصال", "📁\nالملفات", "⚙\nالإعدادات")
        for (i in labels.indices) {
            val b = text(labels[i], 13f, gray, false)
            b.gravity = Gravity.CENTER
            b.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            b.setPadding(0, 10, 0, 10)
            val index = i
            b.setOnClickListener { showPage(index) }
            navBtns.add(b)
            nav.addView(b)
        }
        root.addView(nav)

        setContentView(root)
        showPage(0)
    }

    private fun switchRow(label: String, key: String): LinearLayout {
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val r = row()
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, 14, 0, 14)
        val t = text(label, 14f, Color.WHITE, false)
        t.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        r.addView(t)
        val s = Switch(this)
        s.isChecked = prefs.getBoolean(key, false)
        s.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(key, checked).apply()
            if (key == "awake") {
                if (checked) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        r.addView(s)
        return r
    }

    private fun showPage(index: Int) {
        for (i in pages.indices) {
            val scroll = pages[i].parent as View
            scroll.visibility = if (i == index) View.VISIBLE else View.GONE
            navBtns[i].setTextColor(if (i == index) blue else gray)
        }
    }

    private fun saveAll() {
        currentPath = destPath()
        pathText.text = "📂 " + currentPath
        getSharedPreferences("ps4", MODE_PRIVATE).edit()
            .putString("ip", ipInput.text.toString())
            .putString("port", portInput.text.toString())
            .putString("dest", destInput.text.toString()).apply()
    }

    private fun setStatus(t: String) {
        runOnUiThread { statusText.text = "الحالة: " + t }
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
                socket.send(DatagramPacket(msg, msg.size, InetAddress.getByName("255.255.255.255"), 987))
                val buf = ByteArray(1024)
                val reply = DatagramPacket(buf, buf.size)
                socket.receive(reply)
                val ip = reply.address.hostAddress ?: ""
                runOnUiThread { ipInput.setText(ip); saveAll() }
                setStatus("تم العثور على PS4: " + ip)
                socket.close()
            } catch (e: Exception) {
                setStatus("لم يتم العثور، أدخل IP يدوياً من قائمة الاتصال")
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
                    runOnUiThread {
                        connText.text = "🟢 متصل بـ PS4\n" + ps4Ip() + ":" + ftpPort()
                    }
                    setStatus("الاتصال ناجح: " + r)
                }
            } catch (e: Exception) {
                runOnUiThread { connText.text = "🔴 غير متصل" }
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
            for (uri in list) {
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            }
            picked = list
            pickedBox.removeAllViews()
            for (uri in list) {
                pickedBox.addView(fileCard("📦", fileName(uri), fmt(fileSize(uri))))
            }
            setStatus("تم اختيار " + list.size + " ملف، اضغط بدء الرفع")
        } else if (requestCode == 102 && resultCode == RESULT_OK && data?.data != null) {
            installPkgUri = data.data!!
            try { contentResolver.takePersistableUriPermission(installPkgUri!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            installPkgName = fileName(installPkgUri!!)
            val label = pages.firstOrNull()?.findViewWithTag<TextView>("install_pkg_label")
            label?.text = "الملف المختار: " + installPkgName + " • " + fmt(fileSize(installPkgUri!!))
            setStatus("تم اختيار ملف PKG للتثبيت")
        } else if (requestCode == 103 && resultCode == RESULT_OK && data?.data != null) {
            val targetUri = data.data!!
            try { contentResolver.takePersistableUriPermission(targetUri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (_: Exception) {}
            val sourceUrl = pendingDirectDownloadUrl
            Thread { downloadUrlToUri(sourceUrl, targetUri) }.start()
        } else if (requestCode == 101 && resultCode == RESULT_OK && data?.data != null) {
            val targetUri = data.data!!
            val remoteName = pendingDownloadName
            Thread {
                try {
                    ftp { f ->
                        val remotePath = currentPath.trimEnd('/') + "/" + remoteName
                        val ds = f.data()
                        val response = f.send("RETR " + remotePath)
                        if (!response.startsWith("1")) { ds.close(); throw Exception("تعذر بدء التنزيل: " + response) }
                        val output = contentResolver.openOutputStream(targetUri) ?: throw Exception("تعذر إنشاء الملف على الهاتف")
                        var received = 0L
                        ds.getInputStream().use { input ->
                            output.use { out ->
                                val buffer = ByteArray(262144)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    out.write(buffer, 0, count)
                                    received += count
                                    if (received % (4L * 1024 * 1024) < count) setStatus("جاري تنزيل " + remoteName + " • " + fmt(received))
                                }
                                out.flush()
                            }
                        }
                        ds.close()
                        val completed = f.readReply()
                        if (!completed.startsWith("2")) throw Exception("اكتمل النقل بشكل غير مؤكد: " + completed)
                        recordTransfer("تنزيل", remoteName)
                        setStatus("تم تنزيل " + remoteName + " بنجاح • " + fmt(received))
                    }
                } catch (e: Exception) { setStatus("فشل التنزيل: " + e.message) }
            }.start()
        }
    }

    private fun fileCard(icon: String, name: String, sub: String): LinearLayout {
        val c = card()
        val r = row()
        r.gravity = Gravity.CENTER_VERTICAL
        val iconView = text(icon, 30f, Color.WHITE, false)
        iconView.setPadding(0, 0, 24, 0)
        r.addView(iconView)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        col.addView(text(name, 15f, Color.WHITE, true))
        col.addView(text(sub, 12f, gray, false))
        r.addView(col)
        c.addView(r)
        return c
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
        if (bytes < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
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
            val greeting = readReply()
            if (!greeting.startsWith("2")) throw Exception("رفض خادم FTP الاتصال: $greeting")
            val userReply = send("USER anonymous")
            if (userReply.startsWith("3")) {
                val passReply = send("PASS anonymous@")
                if (!passReply.startsWith("2")) throw Exception("فشل تسجيل الدخول إلى FTP: $passReply")
            } else if (!userReply.startsWith("2")) {
                throw Exception("رفض اسم المستخدم في FTP: $userReply")
            }
            val typeReply = send("TYPE I")
            if (!typeReply.startsWith("2")) throw Exception("تعذر تفعيل النقل الثنائي: $typeReply")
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
        try { block(f) } finally { f.close() }
    }

    private fun upload() {
        if (picked.isEmpty()) {
            setStatus("اختر ملفات أولاً من نقل جديد")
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
                        val buffer = ByteArray(262144)
                        var sent = 0L
                        val startTime = System.currentTimeMillis()
                        while (true) {
                            val n = input.read(buffer)
                            if (n <= 0) break
                            out.write(buffer, 0, n)
                            sent += n
                            if (total > 0) {
                                val pct = (sent * 100 / total).toInt()
                                val secs = (System.currentTimeMillis() - startTime) / 1000.0
                                val speed = if (secs > 0) sent / secs else 0.0
                                val remain = if (speed > 0) ((total - sent) / speed).toLong() else 0L
                                runOnUiThread {
                                    progress.progress = pct
                                    speedText.text = pct.toString() + "%  •  " +
                                        fmt(sent) + " / " + fmt(total) + "\n" +
                                        String.format(Locale.US, "%.1f MB/s", speed / 1048576.0) +
                                        "  •  المتبقي " + (remain / 60) + " د " + (remain % 60) + " ث"
                                }
                            }
                        }
                        out.flush(); out.close(); input.close(); ds.close()
                        val done = f.readReply()
                        if (!done.startsWith("2")) throw Exception("الرفع فشل: " + done)
                    }
                    runOnUiThread { progress.progress = 100 }
                    for (uri in picked) recordTransfer("رفع", fileName(uri))
                    setStatus("اكتمل الرفع بنجاح ✅")
                }
            } catch (e: Exception) {
                setStatus("فشل الرفع: " + e.message)
            }
        }.start()
    }

    private fun startDirectDownload() {
        val source = downloadUrlInput.text.toString().trim()
        if (!(source.startsWith("http://", true) || source.startsWith("https://", true))) {
            setStatus("أدخل رابط HTTP أو HTTPS صحيحاً")
            return
        }
        val suggestedName = try {
            val pathName = URL(source).path.substringAfterLast('/').ifBlank { "download.bin" }
            pathName.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "download.bin" }
        } catch (_: Exception) { "download.bin" }
        pendingDirectDownloadUrl = source
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "application/octet-stream"
        intent.putExtra(Intent.EXTRA_TITLE, suggestedName)
        startActivityForResult(intent, 103)
    }

    private fun downloadUrlToUri(source: String, target: Uri) {
        var connection: HttpURLConnection? = null
        try {
            setStatus("جاري الاتصال برابط التحميل...")
            connection = (URL(source).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000
                readTimeout = 30000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PS4-Transfer-Pro/1.1")
            }
            val code = connection.responseCode
            if (code !in 200..299) throw Exception("خادم التحميل رد HTTP $code")
            val total = connection.contentLengthLong
            var received = 0L
            val started = System.currentTimeMillis()
            val input = connection.inputStream
            val output = contentResolver.openOutputStream(target, "w")
                ?: throw Exception("تعذر إنشاء الملف في الهاتف")
            input.use { sourceStream ->
                output.use { targetStream ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val count = sourceStream.read(buffer)
                        if (count < 0) break
                        targetStream.write(buffer, 0, count)
                        received += count
                        val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L) / 1000.0
                        val bytesPerSecond = received / elapsed
                        val percent = if (total > 0L) (received * 100L / total).toInt().coerceIn(0, 100) else -1
                        val remainingSeconds = if (total > received && bytesPerSecond > 0.0) ((total - received) / bytesPerSecond).toLong() else 0L
                        runOnUiThread {
                            if (percent >= 0) progress.progress = percent
                            speedText.text = (if (percent >= 0) "$percent% • " else "") +
                                fmt(received) + (if (total > 0L) " / " + fmt(total) else "") +
                                " • " + String.format(Locale.US, "%.2f MB/s", bytesPerSecond / 1048576.0) +
                                (if (total > received) " • متبقٍ ${remainingSeconds / 60} د ${remainingSeconds % 60} ث" else "")
                        }
                    }
                    targetStream.flush()
                }
            }
            if (total > 0L && received != total) throw Exception("انقطع التحميل قبل اكتمال الملف: $received من $total بايت")
            recordTransfer("تنزيل رابط", source.substringBefore('?').substringAfterLast('/').ifBlank { "download.bin" })
            runOnUiThread { progress.progress = 100 }
            setStatus("اكتمل تنزيل الرابط بنجاح • " + fmt(received))
        } catch (e: Exception) {
            setStatus("فشل تنزيل الرابط: " + (e.message ?: "خطأ غير معروف"))
        } finally {
            connection?.disconnect()
        }
    }

    private fun pickInstallPkg() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        startActivityForResult(intent, 102)
    }

    private fun stopPkgServer() {
        try { pkgServer?.close() } catch (_: Exception) {}
        pkgServer = null
        pkgServerToken = ""
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setStatus("تم إيقاف خادم ملف PKG")
    }

    private fun installPkg() {
        saveAll()
        val directUrl = installUrlInput.text.toString().trim()
        val localUri = installPkgUri
        if (directUrl.isBlank() && localUri == null) { setStatus("اختر ملف PKG أو أدخل رابطاً مباشراً"); return }
        if (directUrl.isNotBlank() && !(directUrl.startsWith("http://", true) || directUrl.startsWith("https://", true))) { setStatus("الرابط يجب أن يبدأ بـ http:// أو https://"); return }
        if (directUrl.isBlank() && !installPkgName.lowercase(Locale.ROOT).endsWith(".pkg")) { setStatus("اختر ملفاً ينتهي اسمه بـ .pkg"); return }
        Thread {
            try {
                if (directUrl.isNotBlank()) {
                    installRemoteUrl = directUrl
                    installPkgUri = null
                } else {
                    val uri = localUri!!
                    if (fileSize(uri) <= 0L) throw Exception("تعذر معرفة حجم ملف PKG")
                    installRemoteUrl = ""
                    installPkgUri = uri
                }
                val server = ensurePkgServer()
                val token = UUID.randomUUID().toString().replace("-", "")
                pkgServerToken = token
                val probe = Socket()
                val phoneIp = try { probe.connect(InetSocketAddress(ps4Ip(), 12800), 5000); probe.localAddress.hostAddress } finally { probe.close() }
                val packageUrl = "http://$phoneIp:${server.localPort}/pkg/$token"
                val body = "{\"type\":\"direct\",\"packages\":[\"${jsonEscape(packageUrl)}\"]}"
                val conn = URL("http://${ps4Ip()}:12800/api/install").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.connectTimeout = 10000; conn.readTimeout = 15000; conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val response = try { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: "" } finally { conn.disconnect() }
                if (code !in 200..299) throw Exception("رفض PS4 أمر التثبيت (HTTP $code): $response")
                val result = try { org.json.JSONObject(response) } catch (_: Exception) {
                    throw Exception("وصل رد HTTP ناجح لكن صيغة رد RPI غير مفهومة؛ لم أعتبر التثبيت ناجحاً: $response")
                }
                val installStatus = result.optString("status", "").lowercase(Locale.ROOT)
                if (installStatus == "fail" || installStatus == "failed" || installStatus == "error") {
                    val message = result.optString("message", "فشل تسجيل الحزمة")
                    val error = if (result.has("error")) " • رمز الخطأ: " + result.opt("error").toString() else ""
                    throw Exception("رفض RPI تسجيل الحزمة: $message$error")
                }
                if (installStatus != "success") {
                    throw Exception("رد RPI غير مؤكد (status=$installStatus). لم أعتبره تثبيتاً ناجحاً: $response")
                }
                val taskId = if (result.has("task_id")) result.optString("task_id") else "غير متاح"
                val title = result.optString("title", installPkgName.ifBlank { "الحزمة" })
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("تم قبول طلب التثبيت")
                        .setMessage("قبل Remote Package Installer الطلب وأنشأ المهمة رقم $taskId للحزمة $title. هذا لا يعني أن التثبيت اكتمل بعد. تابع النتيجة على شاشة PS4.\n\n$response")
                        .setPositiveButton("حسناً", null).show()
                    setStatus("قبل RPI الطلب • المهمة $taskId • جاري متابعة تقدم PS4")
                }
                monitorInstallTask(taskId)
            } catch (e: Exception) { setStatus("تعذر بدء التثبيت: " + (e.message ?: "خطأ غير معروف")) }
        }.start()
    }

    private fun jsonEscape(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")

    @Synchronized private fun ensurePkgServer(): ServerSocket {
        pkgServer?.let { if (!it.isClosed) return it }
        val server = ServerSocket(0, 8, InetAddress.getByName("0.0.0.0"))
        pkgServer = server
        Thread { while (!server.isClosed) { try { val client = server.accept(); Thread { servePkgRequest(client) }.start() } catch (_: Exception) { break } } }.start()
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        return server
    }

    private fun servePkgRequest(client: Socket) {
        client.use { socket ->
            var sourceConnection: HttpURLConnection? = null
            try {
                socket.soTimeout = 60000
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
                val request = reader.readLine() ?: return
                var range: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", true)) range = line.substringAfter(":").trim()
                }
                val method = request.substringBefore(" ").uppercase(Locale.ROOT)
                val reqPath = request.split(" ").getOrNull(1) ?: ""
                val out = socket.getOutputStream()
                if ((method != "GET" && method != "HEAD") || reqPath != "/pkg/$pkgServerToken") {
                    val msg = "Not Found"
                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: ${msg.length}\r\nConnection: close\r\n\r\n$msg".toByteArray())
                    out.flush()
                    return
                }
                val remote = installRemoteUrl
                if (remote.isNotBlank()) {
                    val conn = (URL(remote).openConnection() as HttpURLConnection)
                    sourceConnection = conn
                    conn.instanceFollowRedirects = true
                    conn.connectTimeout = 20000
                    conn.readTimeout = 60000
                    conn.requestMethod = method
                    conn.setRequestProperty("User-Agent", "PS4-Transfer-Pro/1.0")
                    if (!range.isNullOrBlank()) conn.setRequestProperty("Range", range)
                    val code = conn.responseCode
                    val reason = when (code) {
                        200 -> "OK"; 206 -> "Partial Content"; 301 -> "Moved Permanently"
                        302 -> "Found"; 403 -> "Forbidden"; 404 -> "Not Found"
                        416 -> "Range Not Satisfiable"; else -> "Upstream Response"
                    }
                    val length = conn.getHeaderFieldLong("Content-Length", -1L)
                    val contentRange = conn.getHeaderField("Content-Range")
                    val headers = StringBuilder("HTTP/1.1 $code $reason\r\n")
                        .append("Content-Type: application/octet-stream\r\n")
                        .append("Accept-Ranges: bytes\r\n")
                    if (length >= 0) headers.append("Content-Length: $length\r\n")
                    if (!contentRange.isNullOrBlank()) headers.append("Content-Range: $contentRange\r\n")
                    headers.append("Connection: close\r\n\r\n")
                    out.write(headers.toString().toByteArray(Charsets.US_ASCII))
                    out.flush()
                    if (method != "HEAD" && code in 200..299) {
                        val input = conn.inputStream
                        input.use { stream ->
                            val buffer = ByteArray(256 * 1024)
                            while (true) {
                                val count = stream.read(buffer)
                                if (count < 0) break
                                out.write(buffer, 0, count)
                            }
                            out.flush()
                        }
                    }
                    runOnUiThread { setStatus("PS4 طلب الرابط من الهاتف • HTTP $code") }
                } else {
                    val uri = installPkgUri ?: throw Exception("ملف PKG غير متاح على الهاتف")
                    val total = fileSize(uri)
                    if (total <= 0L) throw Exception("حجم ملف PKG غير صالح")
                    var start = 0L
                    var end = total - 1
                    if (!range.isNullOrBlank() && range.startsWith("bytes=")) {
                        val parts = range.removePrefix("bytes=").substringBefore(",").trim().split("-", limit = 2)
                        if (parts.size != 2) throw Exception("طلب Range غير صالح")
                        val first = parts[0].toLongOrNull()
                        val last = parts[1].toLongOrNull()
                        if (first == null && last != null && last > 0L) {
                            start = (total - last).coerceAtLeast(0L)
                        } else {
                            start = first ?: 0L
                            end = last ?: (total - 1)
                        }
                        if (start < 0L || start >= total || end < start) {
                            out.write("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$total\r\nConnection: close\r\n\r\n".toByteArray())
                            out.flush()
                            return
                        }
                        end = minOf(end, total - 1)
                    }
                    val partial = !range.isNullOrBlank()
                    val length = end - start + 1
                    val headers = StringBuilder(if (partial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                        .append("Content-Type: application/octet-stream\r\n")
                        .append("Accept-Ranges: bytes\r\n")
                        .append("Content-Length: $length\r\n")
                    if (partial) headers.append("Content-Range: bytes $start-$end/$total\r\n")
                    headers.append("Connection: close\r\n\r\n")
                    out.write(headers.toString().toByteArray(Charsets.US_ASCII))
                    out.flush()
                    if (method != "HEAD") {
                        contentResolver.openInputStream(uri)?.use { input ->
                            var skipped = 0L
                            while (skipped < start) {
                                val n = input.skip(start - skipped)
                                if (n <= 0L) break
                                skipped += n
                            }
                            if (skipped != start) throw Exception("تعذر الوصول إلى موضع الملف")
                            val buffer = ByteArray(256 * 1024)
                            var remaining = length
                            while (remaining > 0L) {
                                val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                if (n < 0) throw Exception("انتهى ملف الهاتف قبل اكتمال الإرسال")
                                out.write(buffer, 0, n)
                                remaining -= n
                            }
                            out.flush()
                        } ?: throw Exception("تعذر فتح ملف PKG من الهاتف")
                    }
                    runOnUiThread { setStatus("PS4 يقرأ ملف PKG من الهاتف") }
                }
            } catch (e: Exception) {
                runOnUiThread { setStatus("خطأ أثناء تسليم PKG إلى PS4: ${e.message ?: "اتصال غير معروف"}") }
            } finally {
                try { sourceConnection?.disconnect() } catch (_: Exception) {}
            }
        }
    }

    private fun monitorInstallTask(taskId: String) {
        val id = taskId.toLongOrNull() ?: return
        if (id <= 0L) return
        val started = System.currentTimeMillis()
        var zeroProgressChecks = 0
        while (System.currentTimeMillis() - started < 10 * 60 * 1000L) {
            try {
                val conn = URL("http://${ps4Ip()}:12800/api/get_task_progress").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 5000
                conn.readTimeout = 7000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write("{\"task_id\":$id}".toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                conn.disconnect()
                if (code in 200..299 && body.isNotBlank()) {
                    val data = org.json.JSONObject(body)
                    val error = data.optLong("error", 0L)
                    val transferred = data.optLong("transferred_total", data.optLong("transferred", 0L))
                    val total = data.optLong("length_total", data.optLong("length", 0L))
                    if (error != 0L) {
                        setStatus("PS4 أبلغ عن فشل المهمة $id • رمز الخطأ: $error")
                        return
                    }
                    if (transferred > 0L) {
                        zeroProgressChecks = 0
                        val detail = if (total > 0L) " • ${(transferred * 100 / total).coerceIn(0, 100)}%" else " • تم نقل ${fmt(transferred)}"
                        setStatus("PS4 ينزّل الحزمة • المهمة $id$detail")
                    } else {
                        zeroProgressChecks++
                        if (zeroProgressChecks == 8) setStatus("المهمة $id مقبولة لكن PS4 لم يبدأ نقل بيانات الحزمة بعد؛ تحقق من ظهور طلب الملف على الهاتف")
                    }
                    val preparing = data.optLong("preparing_percent", -1L)
                    val localCopy = data.optLong("local_copy_percent", -1L)
                    if ((total > 0L && transferred >= total) || (preparing >= 100L && localCopy >= 100L)) {
                        setStatus("اكتمل نقل بيانات المهمة $id إلى PS4؛ تحقق من اكتمال التثبيت على الجهاز")
                        return
                    }
                }
            } catch (_: Exception) {
                // The RPI task-progress endpoint is optional across versions.
            }
            try { Thread.sleep(2000L) } catch (_: InterruptedException) { return }
        }
        setStatus("انتهت متابعة المهمة $id؛ راجع حالة التثبيت على شاشة PS4")
    }
    private fun goUp() {
        val p = currentPath.trimEnd('/')
        val idx = p.lastIndexOf('/')
        currentPath = if (idx <= 0) "/" else p.substring(0, idx)
        destInput.setText(currentPath)
        pathText.text = "📂 " + currentPath
        showFiles()
    }

    private fun showFiles() {
        saveAll()
        setStatus("جاري جلب قائمة الملفات...")
        Thread {
            try {
                ftp { f ->
                    val text = f.data().use { ds ->
                        val r = f.send("LIST " + currentPath)
                        if (!r.startsWith("1")) throw Exception(r)
                        ds.getInputStream().bufferedReader().readText()
                    }
                    f.readReply()
                    val entries = mutableListOf<Triple<String, Boolean, Long>>()
                    for (line in text.lines()) {
                        if (line.isBlank()) continue
                        val parts = line.trim().split(Regex("\\s+"), 9)
                        if (parts.size < 9) continue
                        val name = parts[8]
                        if (name == "." || name == "..") continue
                        val isDir = line.startsWith("d")
                        val size = parts[4].toLongOrNull() ?: 0L
                        entries.add(Triple(name, isDir, size))
                    }
                    entries.sortWith(compareByDescending<Triple<String, Boolean, Long>> { it.second }
                        .thenBy { it.first.lowercase() })
                    if (sortBySize) entries.sortByDescending { it.third }
                    val visibleEntries = entries.filter { it.first.contains(searchTerm, ignoreCase = true) }
                    runOnUiThread {
                        filesBox.removeAllViews()
                        if (visibleEntries.isEmpty()) {
                            filesBox.addView(text(if (searchTerm.isBlank()) "المجلد فارغ" else "لا توجد نتائج للبحث", 14f, gray, false))
                        }
                        for (e in visibleEntries) {
                            val icon = when {
                                e.second -> "📁"
                                e.first.lowercase().endsWith(".pkg") -> "📦"
                                e.first.lowercase().endsWith(".png") ||
                                    e.first.lowercase().endsWith(".jpg") -> "🖼"
                                else -> "📄"
                            }
                            val sub = if (e.second) "مجلد، اضغط للدخول" else fmt(e.third)
                            val c = fileCard(icon, e.first, sub)
                            val entryName = e.first
                            val entryDir = e.second
                            val entrySize = e.third
                            c.setOnClickListener {
                                if (entryDir) {
                                    currentPath = currentPath.trimEnd('/') + "/" + entryName
                                    destInput.setText(currentPath)
                                    pathText.text = "📂 " + currentPath
                                    showFiles()
                                } else {
                                    AlertDialog.Builder(this@MainActivity)
                                        .setTitle(entryName)
                                        .setMessage("الحجم: " + fmt(entrySize) + "\nالمسار: " + currentPath)
                                        .setPositiveButton("تنزيل") { _, _ -> startDownload(entryName) }
                                        .setNeutralButton("إعادة تسمية") { _, _ -> askName("الاسم الجديد") { newName -> renameRemote(entryName, newName) } }
                                        .setNegativeButton("حذف") { _, _ -> deleteRemote(entryName) }
                                        .show()
                                }
                            }
                            c.setOnLongClickListener {
                                AlertDialog.Builder(this@MainActivity)
                                    .setTitle("حذف " + entryName + "؟")
                                    .setPositiveButton("حذف") { _, _ -> deleteRemote(entryName) }
                                    .setNegativeButton("إلغاء", null)
                                    .show()
                                true
                            }
                            filesBox.addView(c)
                        }
                    }
                    setStatus("تم جلب " + visibleEntries.size + " عنصر")
                }
            } catch (e: Exception) {
                setStatus("فشل جلب القائمة: " + e.message)
            }
        }.start()
    }

    private fun startDownload(name: String) {
        pendingDownloadName = name
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        intent.putExtra(Intent.EXTRA_TITLE, name)
        startActivityForResult(intent, 101)
    }

    private fun renameRemote(oldName: String, newName: String) {
        val safeName = newName.trim()
        if (safeName.isEmpty() || safeName.contains("/") || safeName.contains("\\") || safeName.contains("\r") || safeName.contains("\n")) {
            setStatus("اسم الملف غير صالح"); return
        }
        Thread {
            try {
                ftp { f ->
                    val oldPath = currentPath.trimEnd('/') + "/" + oldName
                    val newPath = currentPath.trimEnd('/') + "/" + safeName
                    val from = f.send("RNFR " + oldPath)
                    if (!from.startsWith("3")) throw Exception("تعذر تحديد الملف: " + from)
                    val to = f.send("RNTO " + newPath)
                    if (!to.startsWith("2")) throw Exception("فشلت إعادة التسمية: " + to)
                    recordTransfer("إعادة تسمية", oldName + " ← " + safeName)
                    setStatus("تمت إعادة التسمية بنجاح")
                }
                showFiles()
            } catch (e: Exception) { setStatus("فشلت إعادة التسمية: " + e.message) }
        }.start()
    }

    private fun recordTransfer(action: String, name: String) {
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val history = prefs.getStringSet("transfer_history", emptySet())?.toMutableSet() ?: mutableSetOf()
        history.add(System.currentTimeMillis().toString() + " | " + action + " | " + name)
        prefs.edit().putStringSet("transfer_history", history).apply()
    }

    private fun showHistory() {
        val history = getSharedPreferences("ps4", MODE_PRIVATE).getStringSet("transfer_history", emptySet())?.toList()?.sortedDescending() ?: emptyList()
        AlertDialog.Builder(this).setTitle("سجل عمليات النقل")
            .setMessage(if (history.isEmpty()) "لا توجد عمليات مسجلة بعد" else history.joinToString("\n"))
            .setPositiveButton("إغلاق", null)
            .setNeutralButton("مسح السجل") { _, _ -> getSharedPreferences("ps4", MODE_PRIVATE).edit().remove("transfer_history").apply(); setStatus("تم مسح سجل النقل") }
            .show()
    }

    private fun makeFolder(name: String) {
        Thread {
            try {
                ftp { f ->
                    val dest = currentPath.trimEnd('/') + "/" + name
                    val r = f.send("MKD " + dest)
                    setStatus(if (r.startsWith("2")) "تم إنشاء المجلد: " + name else "فشل: " + r)
                }
                showFiles()
            } catch (e: Exception) {
                setStatus("فشل إنشاء المجلد: " + e.message)
            }
        }.start()
    }

    private fun deleteRemote(name: String) {
        Thread {
            try {
                ftp { f ->
                    val dest = currentPath.trimEnd('/') + "/" + name
                    var r = f.send("DELE " + dest)
                    if (!r.startsWith("2")) r = f.send("RMD " + dest)
                    setStatus(if (r.startsWith("2")) "تم الحذف: " + name else "فشل الحذف: " + r)
                }
                showFiles()
            } catch (e: Exception) {
                setStatus("فشل الحذف: " + e.message)
            }
        }.start()
    }
}
