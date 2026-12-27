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
    private var installPkgUri: Uri? = null
    private var installPkgName: String = ""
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

        // ===== مكتبة تطبيقات PS4 =====
        val apps = page()
        apps.addView(text("مكتبة تطبيقات PS4", 19f, Color.WHITE, true))
        apps.addView(text("روابط مشاريع معروفة. افتح صفحة المشروع لمراجعة الإصدار والمتطلبات قبل تنزيل PKG.", 13f, gray, false))
        apps.addView(text("مديرو الألعاب والملفات", 16f, Color.WHITE, true))
        apps.addView(libraryCard("🛍 Homebrew Store", "متجر لتصفح تطبيقات وأدوات Homebrew على PS4.", "https://github.com/LightningMods/PS4-Store"))
        apps.addView(libraryCard("🎮 Itemzflow", "إدارة الألعاب والتطبيقات وقائمة تشغيل بديلة على PS4.", "https://github.com/LightningMods/Itemzflow"))
        apps.addView(libraryCard("📁 PS4-Xplorer", "مدير ملفات لاستعراض ملفات ومجلدات جهاز PS4.", "https://github.com/Lapy055/PS4-Xplorer"))
        apps.addView(text("الحفظ والأدوات المساعدة", 16f, Color.WHITE, true))
        apps.addView(libraryCard("💾 Apollo Save Tool", "إدارة النسخ المحفوظة وتصديرها واستيرادها.", "https://github.com/bucanero/apollo-ps4"))
        apps.addView(libraryCard("🎯 PS4 Cheats Manager", "إدارة ملفات الغش والتحديثات المتوافقة مع GoldHEN.", "https://github.com/bucanero/PS4CheatsManager"))
        apps.addView(libraryCard("🧩 GoldHEN Cheats Manager", "مدير ملفات الغش الخاصة بـ GoldHEN.", "https://github.com/GoldHEN/GoldHEN_Cheat_Manager"))
        apps.addView(text("النظام ومصادر التطوير", 16f, Color.WHITE, true))
        apps.addView(libraryCard("⚙ GoldHEN", "مشروع Homebrew Enabler ومصدره الرسمي.", "https://github.com/GoldHEN/GoldHEN"))
        apps.addView(libraryCard("📚 Apollo Saves Database", "قاعدة بيانات مجتمعية لملفات الحفظ المستخدمة مع Apollo.", "https://github.com/bucanero/apollo-saves"))

        // ===== الإعدادات =====
        val settings = page()
        settings.addView(text("الإعدادات والميزات", 19f, Color.WHITE, true))
        val perf = card()
        perf.addView(text("الأداء والاتصال", 16f, Color.WHITE, true))
        perf.addView(switchRow("وضع السرعة القصوى (مخزن نقل أكبر)", "fast"))
        perf.addView(switchRow("وضع الاستقرار (مهلة اتصال أطول)", "stable"))
        perf.addView(switchRow("منع إطفاء الشاشة أثناء النقل", "awake"))
        perf.addView(switchRow("التحقق من حجم الملف بعد الرفع", "check"))
        perf.addView(switchRow("إعادة المحاولة عند فشل اتصال FTP", "retry"))
        settings.addView(perf)
        val display = card()
        display.addView(text("العرض والسجل", 16f, Color.WHITE, true))
        display.addView(switchRow("إظهار سرعة وتقدم النقل", "show_speed"))
        display.addView(switchRow("حفظ سجل عمليات النقل", "history_enabled"))
        display.addView(switchRow("تأكيد قبل حذف ملفات PS4", "confirm_delete"))
        display.addView(switchRow("اختبار الاتصال تلقائياً عند فتح التطبيق", "auto_test"))
        settings.addView(display)
        val toolsCard = card()
        toolsCard.addView(text("أدوات الصيانة", 16f, Color.WHITE, true))
        val toolsRow = row()
        toolsRow.addView(smallBtn("📜 سجل النقل") { showHistory() })
        toolsRow.addView(smallBtn("🧹 مسح السجل") {
            AlertDialog.Builder(this).setTitle("مسح سجل النقل؟")
                .setMessage("سيتم حذف سجل العمليات المحفوظ على الهاتف.")
                .setPositiveButton("مسح") { _, _ -> getSharedPreferences("ps4", MODE_PRIVATE).edit().remove("transfer_history").apply(); setStatus("تم مسح السجل") }
                .setNegativeButton("إلغاء", null).show()
        })
        toolsCard.addView(toolsRow)
        toolsCard.addView(smallBtn("↩ استعادة إعدادات الأداء الافتراضية") {
            AlertDialog.Builder(this).setTitle("استعادة الإعدادات")
                .setMessage("سيتم إرجاع مفاتيح الأداء والعرض إلى قيمها الافتراضية.")
                .setPositiveButton("استعادة") { _, _ ->
                    getSharedPreferences("ps4", MODE_PRIVATE).edit().remove("fast").remove("stable")
                        .remove("awake").remove("check").remove("retry").remove("show_speed")
                        .remove("history_enabled").remove("confirm_delete").remove("auto_test").apply()
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    AlertDialog.Builder(this).setMessage("أعد فتح صفحة الإعدادات لتحديث القيم الافتراضية.").setPositiveButton("حسناً", null).show()
                }.setNegativeButton("إلغاء", null).show()
        })
        settings.addView(toolsCard)
        val info = card()
        info.addView(text("ℹ عن التطبيق", 16f, Color.WHITE, true))
        info.addView(text("PS4 Transfer Pro\\nنقل الملفات إلى PS4 عبر FTP والتثبيت عبر Remote Package Installer\\nمنفذ FTP الافتراضي 2121", 13f, gray, false))
        settings.addView(info)

        // ===== شريط القوائم تحت =====
        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(Color.parseColor("#0F1A2E"))
        nav.setPadding(8, 10, 8, 10)
        navBtns = mutableListOf()
        val labels = listOf("🏠\nالرئيسية", "🔌\nالاتصال", "📁\nالملفات", "🎮\nتطبيقات PS4", "⚙\nالإعدادات")
        for (i in labels.indices) {
            val b = text(labels[i], 15f, gray, true)
            b.gravity = Gravity.CENTER
            b.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            b.setPadding(0, 16, 0, 16)
            val index = i
            b.setOnClickListener { showPage(index) }
            navBtns.add(b)
            nav.addView(b)
        }
        root.addView(nav)

        setContentView(root)
        showPage(0)
        if (prefs.getBoolean("awake", false)) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (prefs.getBoolean("auto_test", false)) testConnection()
    }

    private fun libraryCard(title: String, description: String, url: String): LinearLayout {
        val c = card()
        c.addView(text(title, 16f, Color.WHITE, true))
        c.addView(text(description, 13f, gray, false))
        val r = row()
        r.addView(smallBtn("فتح صفحة المشروع") {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            catch (e: Exception) { setStatus("تعذر فتح الرابط: " + e.message) }
        })
        c.addView(r)
        return c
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
            when (key) {
                "awake" -> {
                    if (checked) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                "show_speed" -> speedText.visibility = if (checked) View.VISIBLE else View.GONE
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
                                val fastMode = getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("fast", false)
                        val buffer = ByteArray(if (fastMode) 524288 else 131072)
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

    inner class Ftp(private val host: String, private val port: Int, private val ioTimeout: Int) {
        private val socket = Socket()
        private lateinit var reader: BufferedReader
        private lateinit var writer: OutputStream

        fun connect() {
            if (host.isBlank() || port !in 1..65535) throw Exception("عنوان PS4 أو منفذ FTP غير صالح")
            socket.connect(InetSocketAddress(host, port), 10000)
            socket.soTimeout = ioTimeout
            socket.tcpNoDelay = true
            reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.US_ASCII))
            writer = socket.getOutputStream()
            val welcome = readReply()
            if (!welcome.startsWith("2")) throw Exception("خادم FTP لم يقبل الاتصال: " + welcome)
            val userReply = send("USER anonymous")
            if (userReply.startsWith("3")) {
                val passReply = send("PASS anonymous@")
                if (!passReply.startsWith("2")) throw Exception("فشل تسجيل الدخول إلى FTP: " + passReply)
            } else if (!userReply.startsWith("2")) {
                throw Exception("رفض خادم FTP تسجيل الدخول: " + userReply)
            }
            val typeReply = send("TYPE I")
            if (!typeReply.startsWith("2")) throw Exception("تعذر تفعيل النقل الثنائي: " + typeReply)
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
            val reply = send("PASV")
            if (!reply.startsWith("2")) throw Exception("فشل فتح قناة بيانات FTP: " + reply)
            val match = Regex("""\((\d{1,3}(?:,\d{1,3}){5})\)""").find(reply)
                ?: throw Exception("رد PASV غير مفهوم من PS4: " + reply)
            val parts = match.groupValues[1].split(",").mapNotNull { it.trim().toIntOrNull() }
            if (parts.size != 6 || parts.any { it !in 0..255 }) throw Exception("عنوان PASV غير صالح: " + reply)
            val advertisedIp = parts.take(4).joinToString(".")
            val dataPort = parts[4] * 256 + parts[5]
            if (dataPort !in 1..65535) throw Exception("منفذ بيانات FTP غير صالح")
            // بعض خوادم FTP على PS4 تعيد عنوان PASV داخلياً أو 0.0.0.0؛
            // نستخدم عنوان PS4 الذي اتصلنا به بدلاً من عنوان غير قابل للوصول.
            val targetIp = if (advertisedIp == "0.0.0.0" || advertisedIp.startsWith("127.") ||
                advertisedIp.startsWith("169.254.") || advertisedIp != host) host else advertisedIp
            val ds = Socket()
            try {
                ds.connect(InetSocketAddress(targetIp, dataPort), 10000)
                ds.soTimeout = ioTimeout
                ds.tcpNoDelay = true
                return ds
            } catch (e: Exception) {
                try { ds.close() } catch (_: Exception) {}
                throw Exception("تعذر فتح قناة بيانات FTP على $targetIp:$dataPort: ${e.message}", e)
            }
        }

        fun close() {
            try { send("QUIT") } catch (e: Exception) { }
            try { socket.close() } catch (e: Exception) { }
        }
    }

    private fun ftp(block: (Ftp) -> Unit) {
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val timeout = if (prefs.getBoolean("stable", false)) 120000 else 60000
        val retries = if (prefs.getBoolean("retry", false)) 2 else 0
        var connected: Ftp? = null
        var lastError: Exception? = null
        for (attempt in 0..retries) {
            val candidate = Ftp(ps4Ip(), ftpPort(), timeout)
            try {
                candidate.connect()
                connected = candidate
                break
            } catch (e: Exception) {
                lastError = e
                candidate.close()
                if (attempt < retries) Thread.sleep(700L * (attempt + 1))
            }
        }
        val f = connected ?: throw Exception("تعذر الاتصال بعد ${retries + 1} محاولة: ${lastError?.message}")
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
                        val verifySize = getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("check", false)
                        if (verifySize && total > 0L && sent != total) throw Exception("فشل التحقق من حجم الملف: أُرسل $sent من $total بايت")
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
                val packageUrl = if (directUrl.isNotBlank()) directUrl else {
                    val uri = localUri!!
                    if (fileSize(uri) <= 0L) throw Exception("تعذر معرفة حجم ملف PKG")
                    val server = ensurePkgServer()
                    val token = UUID.randomUUID().toString().replace("-", "")
                    pkgServerToken = token
                    val probe = Socket()
                    val phoneIp = try { probe.connect(InetSocketAddress(ps4Ip(), 12800), 5000); probe.localAddress.hostAddress } finally { probe.close() }
                    "http://$phoneIp:${server.localPort}/pkg/$token"
                }
                val body = "{\"type\":\"direct\",\"packages\":[\"${jsonEscape(packageUrl)}\"]}"
                val conn = URL("http://${ps4Ip()}:12800/api/install").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.connectTimeout = 10000; conn.readTimeout = 15000; conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val response = try { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: "" } finally { conn.disconnect() }
                if (code !in 200..299) throw Exception("رفض PS4 أمر التثبيت (HTTP $code): $response")
                runOnUiThread { AlertDialog.Builder(this).setTitle("تم إرسال الطلب").setMessage("استقبل PS4 أمر التثبيت. اترك التطبيق مفتوحاً أثناء قراءة ملف الهاتف، وتأكد أن Remote Package Installer يعمل على الجهاز.\n\n$response").setPositiveButton("حسناً", null).show(); setStatus("تم إرسال أمر التثبيت إلى PS4") }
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
        client.use { socket -> try {
            socket.soTimeout = 15000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val request = reader.readLine() ?: return
            var range: String? = null
            while (true) { val line = reader.readLine() ?: break; if (line.isEmpty()) break; if (line.startsWith("Range:", true)) range = line.substringAfter(":").trim() }
            val method = request.substringBefore(" ").uppercase(Locale.ROOT)
            val reqPath = request.split(" ").getOrNull(1) ?: ""
            if ((method != "GET" && method != "HEAD") || reqPath != "/pkg/$pkgServerToken") {
                val msg = "Not Found"; socket.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: ${msg.length}\r\nConnection: close\r\n\r\n$msg".toByteArray()); return
            }
            val uri = installPkgUri ?: return
            val total = fileSize(uri); var start = 0L; var end = total - 1
            if (range != null && range.startsWith("bytes=")) {
                val parts = range.removePrefix("bytes=").split("-", limit = 2); start = parts[0].toLongOrNull() ?: 0L; end = parts.getOrNull(1)?.toLongOrNull() ?: total - 1
                if (start < 0 || start >= total || end < start) { socket.getOutputStream().write("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$total\r\nConnection: close\r\n\r\n".toByteArray()); return }
                end = minOf(end, total - 1)
            }
            val length = end - start + 1; val status = if (range == null) "200 OK" else "206 Partial Content"
            val headers = StringBuilder().append("HTTP/1.1 $status\r\nContent-Type: application/octet-stream\r\nAccept-Ranges: bytes\r\nContent-Length: $length\r\n")
            if (range != null) headers.append("Content-Range: bytes $start-$end/$total\r\n")
            headers.append("Connection: close\r\n\r\n"); val out = socket.getOutputStream(); out.write(headers.toString().toByteArray(Charsets.US_ASCII)); out.flush()
            if (method == "HEAD") return
            contentResolver.openInputStream(uri)?.use { input ->
                var skipped = 0L; while (skipped < start) { val n = input.skip(start - skipped); if (n <= 0) break; skipped += n }
                if (skipped != start) throw Exception("تعذر الوصول إلى موضع الملف")
                val buffer = ByteArray(512 * 1024); var remaining = length
                while (remaining > 0) { val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt()); if (n < 0) break; out.write(buffer, 0, n); remaining -= n }
                out.flush()
            }
        } catch (_: Exception) {} }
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
                                        .setNegativeButton("حذف") { _, _ -> requestDeleteRemote(entryName) }
                                        .show()
                                }
                            }
                            c.setOnLongClickListener {
                                AlertDialog.Builder(this@MainActivity)
                                    .setTitle("حذف " + entryName + "؟")
                                    .setPositiveButton("حذف") { _, _ -> requestDeleteRemote(entryName) }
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
        if (!prefs.getBoolean("history_enabled", true)) return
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

    private fun requestDeleteRemote(name: String) {
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        if (prefs.getBoolean("confirm_delete", true)) {
            AlertDialog.Builder(this).setTitle("تأكيد الحذف")
                .setMessage("هل تريد حذف $name من جهاز PS4؟")
                .setPositiveButton("حذف") { _, _ -> deleteRemote(name) }
                .setNegativeButton("إلغاء", null).show()
        } else deleteRemote(name)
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
