#!/usr/bin/env python3
"""Idempotent source patch for PS4 Transfer Pro UI, discovery and app catalog."""
from pathlib import Path

path = Path("app/src/main/java/com/abody/ps4transfer/MainActivity.kt")
src = path.read_text(encoding="utf-8")
MARKER = "PS4_TRANSFER_PRO_UI_FIXES_2026_12_27"
if MARKER in src:
    bad_marker = "class MainActivity : Activity() {" + chr(92) + "n    // " + MARKER
    good_marker = "class MainActivity : Activity() {" + "\n    // " + MARKER
    if bad_marker in src:
        src = src.replace(bad_marker, good_marker, 1)
        path.write_text(src, encoding="utf-8")
        print("Corrected marker newline in patched Kotlin source")
    else:
        print("UI fixes already applied")
    raise SystemExit(0)
def replace_once(old, new, label):
    global src
    count = src.count(old)
    if count != 1:
        raise SystemExit(f"Patch stopped: expected one occurrence for {label}, found {count}")
    src = src.replace(old, new, 1)

# 1-8: compact file toolbar, no large button rows or empty placeholder text.
start = src.index("        val pathCard = card()")
end = src.index("        fun settingAction", start)
toolbar = '''        // PS4_TRANSFER_PRO_FILE_TOOLBAR: compact icon-only controls.
        val pathCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 3, 8, 3)
        }
        pathText = text("📂 " + currentPath, 12f, Color.WHITE, true).apply {
            maxLines = 1
            includeFontPadding = true
        }
        pathCard.addView(pathText)
        files.addView(pathCard)

        val fileToolbar = row().apply {
            gravity = Gravity.CENTER
            setPadding(0, 2, 0, 4)
        }
        fun fileIcon(symbol: String, description: String, action: () -> Unit): TextView {
            return text(symbol, 22f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                contentDescription = tr(description)
                layoutParams = LinearLayout.LayoutParams(0, 42, 1f)
                setPadding(1, 0, 1, 0)
                setOnClickListener { action() }
            }
        }
        filesBackButton = Button(this).apply {
            text = "↑"
            textSize = 18f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(Color.TRANSPARENT, 0f)
            minimumWidth = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, 42, 1f)
            visibility = View.GONE
            contentDescription = tr("الرجوع للمجلد السابق")
            setOnClickListener { goUp() }
        }
        fileToolbar.addView(filesBackButton)
        fileToolbar.addView(fileIcon("⌂", "المجلد الرئيسي") {
            if (showingPhoneFiles) {
                val tree = phoneTreeUri
                if (tree != null) {
                    phoneCurrentDocId = DocumentsContract.getTreeDocumentId(tree)
                    phoneFolderStack.clear()
                    showPhoneFiles()
                } else pickPhoneFolder()
            } else {
                currentPath = "/"
                pathText.text = "📂 " + currentPath
                showFiles()
            }
        })
        fileToolbar.addView(fileIcon("↻", "تحديث") { if (showingPhoneFiles) showPhoneFiles() else showFiles() })
        fileViewModeButton = Button(this).apply {
            text = if (fileGridMode) "▦" else "☰"
            textSize = 19f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(Color.TRANSPARENT, 0f)
            minimumWidth = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, 42, 1f)
            contentDescription = tr("تغيير طريقة عرض الملفات")
            setOnClickListener {
                fileGridMode = !fileGridMode
                getSharedPreferences("ps4", MODE_PRIVATE).edit().putBoolean("file_grid_mode", fileGridMode).apply()
                text = if (fileGridMode) "▦" else "☰"
                if (showingPhoneFiles) showPhoneFiles() else showFiles()
            }
        }
        fileToolbar.addView(fileViewModeButton)
        fileToolbar.addView(fileIcon("🔍", "بحث") { showFileSearchDialog() })
        fileToolbar.addView(fileIcon("↕", "ترتيب") { chooseFileSort() })
        fileToolbar.addView(fileIcon("+", "مجلد جديد") {
            askName("اسم المجلد الجديد") { if (showingPhoneFiles) makePhoneFolder(it) else makeFolder(it) }
        })
        phoneFolderSelectButton = Button(this).apply {
            text = "📂"
            textSize = 16f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(Color.TRANSPARENT, 0f)
            minimumWidth = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, 42, 1f)
            contentDescription = tr("اختيار مجلد الهاتف")
            visibility = View.GONE
            setOnClickListener { pickPhoneFolder() }
        }
        fileToolbar.addView(phoneFolderSelectButton)
        pasteButton = Button(this).apply {
            text = "📋"
            textSize = 16f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(Color.TRANSPARENT, 0f)
            minimumWidth = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, 42, 1f)
            contentDescription = tr("لصق الملف المنسوخ")
            visibility = View.GONE
            setOnClickListener { if (showingPhoneFiles) pastePhoneCopy() else pasteRemoteCopy() }
        }
        fileToolbar.addView(pasteButton)
        files.addView(fileToolbar)

        filesBox = LinearLayout(this)
        filesBox.orientation = LinearLayout.VERTICAL
        files.addView(filesBox)
        files.setPadding(16, 8, 16, 88)

'''
src = src[:start] + toolbar + src[end:]

# Do not float a full-width back button over the page.
replace_once("        frame.addView(filesBackButton, backParams)\n", "", "remove floating back button")
# First-open SAF prompt is required once; after permission is persisted the listing opens automatically.
replace_once('''        if (prefs.getBoolean("auto_connect", true) && prefs.getString("ip", "").orEmpty().isNotBlank()) {
            window.decorView.postDelayed({ if (!isFinishing) testConnection() }, 450L)
        }''', '''        // Automatic LAN discovery starts on launch; no need to open the connection tab.
        if (prefs.getBoolean("auto_discover_ps4", true)) {
            window.decorView.postDelayed({ if (!isFinishing && !discoveryRunning) discover() }, 900L)
        } else if (prefs.getBoolean("auto_connect", true) && prefs.getString("ip", "").orEmpty().isNotBlank()) {
            window.decorView.postDelayed({ if (!isFinishing) testConnection() }, 450L)
        }''', "automatic PS4 discovery")

# 9-12: compact plus/search, readable categories and centered empty state.
replace_once('''            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(surfaceAlt, 14f)
            layoutParams = LinearLayout.LayoutParams(50, 46)''', '''            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = null
            includeFontPadding = true
            layoutParams = LinearLayout.LayoutParams(44, 48)''', "apps plus icon")
replace_once('''        apps.addView(appsSearch)
        ps4AppsCategoryBar = row().apply { gravity = Gravity.CENTER }
        apps.addView(ps4AppsCategoryBar)''', '''        val appsSearchRow = row().apply {
            gravity = Gravity.CENTER
            setPadding(24, 0, 24, 0)
        }
        appsSearch.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 46).apply {
            setMargins(0, 2, 0, 4)
        }
        appsSearch.textSize = 13f
        appsSearchRow.addView(appsSearch)
        apps.addView(appsSearchRow)
        ps4AppsCategoryBar = row().apply { gravity = Gravity.CENTER }
        apps.addView(ps4AppsCategoryBar)''', "apps search sizing")
replace_once('''                val tab = text(category, 12f, if (ps4AppsCategory == category) Color.WHITE else gray, ps4AppsCategory == category)
                tab.gravity = Gravity.CENTER
                tab.setPadding(4, 12, 4, 12)
                tab.layoutParams = LinearLayout.LayoutParams(0, 44, 1f)''', '''                val tab = text(category, 10.5f, if (ps4AppsCategory == category) Color.WHITE else gray, ps4AppsCategory == category)
                tab.gravity = Gravity.CENTER
                tab.includeFontPadding = true
                tab.minHeight = 52
                tab.setPadding(2, 8, 2, 8)
                tab.layoutParams = LinearLayout.LayoutParams(0, 52, 1f)''', "apps category labels")
replace_once('''                ps4AppsBox.addView(text(if (all.isEmpty()) "لا توجد تطبيقات، اضغط + لإضافة أول تطبيق" else "لا توجد نتائج مطابقة",
                    14f, gray, false).apply { setPadding(8, 24, 8, 24) })''', '''                ps4AppsBox.addView(text(if (all.isEmpty()) "لا توجد تطبيقات" else "لا توجد نتائج مطابقة",
                    14f, gray, false).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    includeFontPadding = true
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 260)
                    setPadding(8, 40, 8, 40)
                })''', "apps empty state")
# Bottom navigation labels: fit all five destinations without clipping.
replace_once('''        for (i in labels.indices) {
            val b = text(labels[i], 13f, gray, false)
            b.gravity = Gravity.CENTER
            b.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            b.setPadding(0, 8, 0, 8)''', '''        for (i in labels.indices) {
            val b = text(labels[i], 9.5f, gray, false)
            b.gravity = Gravity.CENTER
            b.includeFontPadding = true
            b.maxLines = 2
            b.minLines = 2
            b.layoutParams = LinearLayout.LayoutParams(0, 54, 1f)
            b.setPadding(1, 4, 1, 4)''', "bottom navigation sizing")

# Add seeded, metadata-only catalogue; PKG payloads are fetched only when the user downloads/installs.
replace_once('''        return result
    }

    private fun savePs4Apps(items: List<Ps4AppEntry>) {''', '''        if (result.isEmpty()) {
            result.addAll(listOf(
                Ps4AppEntry("apollo", "Apollo Save Tool", "إدارة وحفظ ونسخ واستعادة ملفات حفظ الألعاب. المصدر الرسمي: bucanero/apollo-ps4.", "أدوات", "v2.5.0", 23330816L, "", "https://github.com/bucanero/apollo-ps4/releases/latest/download/IV0000-APOL00004_00-APOLLO0000000PS4.pkg"),
                Ps4AppEntry("sspi", "SSPI Package Installer", "مدير حزم homebrew مع تنزيلات قابلة للاستئناف. يتطلب PS4 مفعلاً لتشغيل homebrew.", "متاجر", "v5.11.7", 157351936L, "", "https://github.com/Xyhlo/SSPI/releases/latest/download/sspi5.11.7.pkg"),
                Ps4AppEntry("orbiskit", "OrbisKit", "أدوات إدارة الملفات والخدمات والنسخ الاحتياطي على PS4.", "أدوات", "v1.04", 6619136L, "", "https://github.com/hiya1985/OrbisKit/releases/latest/download/OrbisKit-v1.04.pkg")
            ))
            savePs4Apps(result)
        }
        return result
    }

    @Volatile private var catalogRefreshRunning = false
    @Volatile private var lastCatalogRefreshAt = 0L

    private fun refreshPs4AppCatalog(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (catalogRefreshRunning || (!force && now - lastCatalogRefreshAt < TimeUnit.HOURS.toMillis(6))) return
        catalogRefreshRunning = true
        Thread {
            try {
                val repos = mapOf(
                    "apollo" to "bucanero/apollo-ps4",
                    "sspi" to "Xyhlo/SSPI",
                    "orbiskit" to "hiya1985/OrbisKit"
                )
                val current = loadPs4Apps().toMutableList()
                for ((id, repository) in repos) {
                    var connection: HttpURLConnection? = null
                    try {
                        connection = (URL("https://api.github.com/repos/" + repository + "/releases/latest").openConnection() as HttpURLConnection).apply {
                            connectTimeout = 8000
                            readTimeout = 10000
                            setRequestProperty("Accept", "application/vnd.github+json")
                            setRequestProperty("User-Agent", "PS4-Transfer-Pro")
                        }
                        if (connection.responseCode !in 200..299) continue
                        val release = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
                        val assets = release.optJSONArray("assets") ?: continue
                        var pkg: JSONObject? = null
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            if (asset.optString("name").endsWith(".pkg", true)) { pkg = asset; break }
                        }
                        val asset = pkg ?: continue
                        val index = current.indexOfFirst { it.id == id }
                        if (index >= 0) {
                            val old = current[index]
                            current[index] = old.copy(
                                version = release.optString("tag_name", old.version),
                                size = asset.optLong("size", old.size),
                                url = asset.optString("browser_download_url", old.url)
                            )
                        }
                    } catch (_: Exception) {
                    } finally {
                        connection?.disconnect()
                    }
                }
                savePs4Apps(current)
                lastCatalogRefreshAt = System.currentTimeMillis()
                runOnUiThread { if (::ps4AppsBox.isInitialized) renderPs4Apps() }
            } finally {
                catalogRefreshRunning = false
            }
        }.start()
    }

    private fun savePs4Apps(items: List<Ps4AppEntry>) {''', "seed and refresh app catalogue")
# Trigger metadata-only refresh at app start and when opening the catalogue.
replace_once('''        renderPs4Apps()

        // ===== شريط القوائم تحت =====''', '''        renderPs4Apps()
        refreshPs4AppCatalog()

        // ===== شريط القوائم تحت =====''', "refresh catalogue on launch")
replace_once('''        } else if (index == 4) renderPs4Apps()''', '''        } else if (index == 4) {
            renderPs4Apps()
            refreshPs4AppCatalog()
        }''', "refresh catalogue when opened")

# Phone file actions: include move/send, copy, rename, delete and information.
replace_once('''        val actions = when {
            entry.isDirectory -> if (english) arrayOf("Open folder", "Rename", "Delete") else arrayOf("فتح المجلد", "إعادة تسمية", "حذف")
            else -> if (english) arrayOf("Send to PS4", "Copy in phone", "Calculate MD5", "Rename", "Delete")
                else arrayOf("إرسال إلى PS4", "نسخ داخل الهاتف", "حساب MD5", "إعادة تسمية", "حذف")
        }''', '''        val actions = when {
            entry.isDirectory -> if (english) arrayOf("Open folder", "Rename", "Delete", "Information") else arrayOf("فتح المجلد", "إعادة تسمية", "حذف", "معلومات")
            else -> if (english) arrayOf("Move to PS4", "Copy in phone", "Rename", "Delete", "Information")
                else arrayOf("نقل إلى PS4", "نسخ داخل الهاتف", "إعادة تسمية", "حذف", "معلومات")
        }''', "phone file actions")
replace_once('''                        2 -> requestDeletePhoneFile(entry)
                    }
                } else {
                    when (which) {
                        0 -> {
                            try { contentResolver.takePersistableUriPermission(entry.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                            enqueueFiles(listOf(entry.uri))
                            showPage(0)
                            upload()
                        }
                        1 -> {
                            pendingPhoneCopyUri = entry.uri
                            pendingPhoneCopyName = entry.name
                            pasteButton?.visibility = View.VISIBLE
                            setStatus("تم نسخ الملف إلى حافظة الهاتف. انتقل إلى المجلد المطلوب ثم اضغط لصق.")
                        }
                        2 -> calculatePhoneMd5(entry)
                        3 -> askName("الاسم الجديد") { renamePhoneFile(entry, it) }
                        4 -> requestDeletePhoneFile(entry)
                    }''', '''                        2 -> requestDeletePhoneFile(entry)
                        3 -> showPhoneFileInformation(entry)
                    }
                } else {
                    when (which) {
                        0 -> {
                            try { contentResolver.takePersistableUriPermission(entry.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                            enqueueFiles(listOf(entry.uri))
                            showPage(0)
                            upload()
                        }
                        1 -> {
                            pendingPhoneCopyUri = entry.uri
                            pendingPhoneCopyName = entry.name
                            pasteButton?.visibility = View.VISIBLE
                            setStatus("تم نسخ الملف إلى حافظة الهاتف. انتقل إلى المجلد المطلوب ثم اضغط لصق.")
                        }
                        2 -> askName("الاسم الجديد") { renamePhoneFile(entry, it) }
                        3 -> requestDeletePhoneFile(entry)
                        4 -> showPhoneFileInformation(entry)
                    }''', "phone action indices")
# Insert info helper before pastePhoneCopy.
replace_once('''    private fun pastePhoneCopy() {''', '''    private fun showPhoneFileInformation(entry: PhoneFileEntry) {
        val date = if (entry.modified > 0L) java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(java.util.Date(entry.modified)) else "غير متاح"
        showDarkDialog(AlertDialog.Builder(this)
            .setTitle("معلومات الملف")
            .setMessage("الاسم: " + entry.name + "\\\\nالنوع: " + (if (entry.isDirectory) "مجلد" else entry.mimeType) +
                "\\\\nالحجم: " + (if (entry.isDirectory) "—" else fmt(entry.size)) + "\\\\nآخر تعديل: " + date)
            .setPositiveButton("إغلاق", null))
    }

    private fun pastePhoneCopy() {''', "phone file information helper")

# Direct-install cancellation must clear stale progress and connection tests must start with a clean runtime.
replace_once('''        directInstallServer?.close()
        directInstallServer = null
        synchronized(queueLock) {''', '''        val activeDirectServer = directInstallServer
        directInstallServer = null
        activeDirectServer?.close()
        TransferRuntime.paused = false
        queuePaused = false
        synchronized(queueLock) {''', "direct install cancellation state")
replace_once('''        if (::pauseButton.isInitialized) pauseButton.text = tr("إيقاف مؤقت")
        if (::progress.isInitialized) { progress.max = 1000; progress.progress = 0 }
        if (::speedText.isInitialized) speedText.text = ""
        renderQueue()''', '''        if (::pauseButton.isInitialized) pauseButton.text = tr("إيقاف مؤقت")
        if (::progress.isInitialized) { progress.max = 1000; progress.progress = 0 }
        if (::speedText.isInitialized) speedText.text = ""
        if (::statusText.isInitialized) statusText.text = tr("الحالة: جاهز")
        renderQueue()''', "clear cancelled transfer UI")
replace_once('''    private fun testConnection() {
        saveAll()
        setConnectionStatus("جارٍ اختبار الاتصال...")
        Thread {
            try {
                ftp { f ->
                    val reply = f.send("PWD")
                    if (!reply.startsWith("2")) throw Exception(reply.ifBlank { "لم يستجب خادم FTP للأمر PWD" })
                    setConnectionStatus("✓ الاتصال ناجح • " + ps4Ip() + ":" + ftpPort(), true)
                }
            } catch (e: Exception) {
                val reason = (e.message?.takeIf { it.isNotBlank() } ?: "تعذر الوصول إلى خادم FTP").take(120)
                setConnectionStatus("✕ فشل الاتصال: " + reason, false)
            }
        }.start()
    }''', '''    private fun testConnection() {
        saveAll()
        val host = try { ps4Ip() } catch (e: Exception) { setConnectionStatus(e.message ?: "عنوان IP غير صالح", false); return }
        val port = try { ftpPort() } catch (e: Exception) { setConnectionStatus(e.message ?: "منفذ FTP غير صالح", false); return }
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        setConnectionStatus("جارٍ اختبار الاتصال...")
        Thread {
            try {
                val client = Ftp(host, port)
                try {
                    client.connect()
                    val reply = client.send("PWD")
                    if (!reply.startsWith("2")) throw Exception(reply.ifBlank { "لم يستجب خادم FTP للأمر PWD" })
                    setConnectionStatus("✓ الاتصال ناجح • " + host + ":" + port, true)
                } finally { client.close() }
            } catch (e: Exception) {
                val reason = (e.message?.takeIf { it.isNotBlank() } ?: "تعذر الوصول إلى خادم FTP").take(120)
                setConnectionStatus("✕ فشل الاتصال: " + reason, false)
            }
        }.start()
    }''', "connection test after cancellation")
replace_once('''    private fun measureFtpResponse() {
        saveAll()
        setConnectionStatus("جارٍ قياس زمن استجابة خادم FTP...")''', '''    private fun measureFtpResponse() {
        saveAll()
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        setConnectionStatus("جارٍ قياس زمن استجابة خادم FTP...")''', "response measurement after cancellation")

# Add marker so repeated CI builds do not patch twice.
src = src.replace("class MainActivity : Activity() {", "class MainActivity : Activity() {\n    // " + MARKER, 1)
path.write_text(src, encoding="utf-8")
print("Applied UI fixes and metadata-only PS4 app catalog.")
