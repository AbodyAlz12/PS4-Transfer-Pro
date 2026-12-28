package com.abody.ps4transfer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object AppUpdateManager {
    private const val RELEASE_API = "https://api.github.com/repos/AbodyAlz12/PS4-Transfer-Pro/releases/latest"
    private const val PREFS = "ps4"
    private const val PENDING_INSTALL = "pending_app_update_install"
    private const val UPDATE_DIR = "updates"
    private const val UPDATE_FILE = "PS4-Transfer-Pro-update.apk"

    fun checkForUpdate(activity: Activity, onUpdate: (String, String, String) -> Unit) {
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 15000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "PS4-Transfer-Pro-Android")
                }
                if (connection.responseCode !in 200..299) throw IllegalStateException("GitHub HTTP ${connection.responseCode}")
                val release = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
                if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) return@Thread
                val latestTag = release.optString("tag_name", "").trim()
                val currentVersion = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName.orEmpty()
                if (latestTag.isBlank() || compareVersions(latestTag, currentVersion) <= 0) return@Thread
                val assets = release.optJSONArray("assets") ?: return@Thread
                var apkUrl = ""
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", true) && url.startsWith("https://")) {
                        apkUrl = url
                        break
                    }
                }
                if (apkUrl.isBlank()) return@Thread
                val notes = release.optString("body", "").trim().take(5000)
                activity.runOnUiThread {
                    if (!activity.isFinishing && (Build.VERSION.SDK_INT < 17 || !activity.isDestroyed)) {
                        onUpdate(latestTag, notes, apkUrl)
                    }
                }
            } catch (_: Exception) {
                // Update checks are optional; keep the app usable when GitHub is unavailable.
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun compareVersions(first: String, second: String): Int {
        fun numbers(value: String): List<Long> =
            Regex("\\d+").findAll(value).mapNotNull { it.value.toLongOrNull() }.toList()
        val a = numbers(first)
        val b = numbers(second)
        if (a.isEmpty() || b.isEmpty()) return 0
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0L }
            val right = b.getOrElse(i) { 0L }
            if (left != right) return left.compareTo(right)
        }
        // A stable release is newer than a beta with the same numeric version.
        val firstIsPreRelease = Regex("(?i)(alpha|beta|rc|pre)").containsMatchIn(first)
        val secondIsPreRelease = Regex("(?i)(alpha|beta|rc|pre)").containsMatchIn(second)
        return when {
            firstIsPreRelease == secondIsPreRelease -> 0
            firstIsPreRelease -> -1
            else -> 1
        }
    }

    fun downloadAndInstall(activity: Activity, apkUrl: String) {
        Thread {
            var connection: HttpURLConnection? = null
            try {
                val directory = File(activity.cacheDir, UPDATE_DIR)
                if (!directory.exists() && !directory.mkdirs()) throw IllegalStateException("تعذر إنشاء مجلد التحديث.")
                val apk = File(directory, UPDATE_FILE)
                val partial = File(directory, UPDATE_FILE + ".part")
                connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 60000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "PS4-Transfer-Pro-Android")
                    setRequestProperty("Accept", "application/vnd.android.package-archive")
                    useCaches = false
                }
                if (connection.responseCode !in 200..299) throw IllegalStateException("فشل تنزيل التحديث (HTTP ${connection.responseCode}).")
                val expected = connection.contentLengthLong
                var received = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(partial).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            output.write(buffer, 0, count)
                            received += count
                        }
                        output.fd.sync()
                    }
                }
                if (received < 1024L || (expected > 0L && received != expected)) {
                    throw IllegalStateException("ملف التحديث غير مكتمل؛ لم يتم تثبيته.")
                }
                val signingFlag = if (Build.VERSION.SDK_INT >= 28)
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                else android.content.pm.PackageManager.GET_SIGNATURES
                val archive = activity.packageManager.getPackageArchiveInfo(partial.absolutePath, signingFlag)
                    ?: throw IllegalStateException("الملف الذي تم تنزيله ليس APK صالحاً.")
                if (archive.packageName != activity.packageName) {
                    throw IllegalStateException("ملف التحديث لا يخص تطبيق PS4 Transfer Pro.")
                }
                val installedInfo = if (Build.VERSION.SDK_INT >= 33) {
                    activity.packageManager.getPackageInfo(
                        activity.packageName,
                        android.content.pm.PackageManager.PackageInfoFlags.of(signingFlag.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    activity.packageManager.getPackageInfo(activity.packageName, signingFlag)
                }
                fun certificateDigests(info: android.content.pm.PackageInfo): Set<String> {
                    val signatures = if (Build.VERSION.SDK_INT >= 28) {
                        val signing = info.signingInfo ?: return emptySet()
                        if (signing.hasMultipleSigners()) signing.apkContentsSigners
                        else signing.signingCertificateHistory
                    } else {
                        @Suppress("DEPRECATION")
                        info.signatures ?: return emptySet()
                    }
                    return signatures.map { signature ->
                        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                            .joinToString("") { byte -> "%02x".format(byte) }
                    }.toSet()
                }
                val installedCertificates = certificateDigests(installedInfo)
                val updateCertificates = certificateDigests(archive)
                if (installedCertificates.isEmpty() || updateCertificates.isEmpty() ||
                    installedCertificates != updateCertificates) {
                    throw IllegalStateException(
                        "توقيع التحديث لا يطابق توقيع التطبيق المثبت. أُوقف التثبيت لحماية بياناتك؛ يلزم بناء النسخة بالمفتاح الأصلي نفسه."
                    )
                }
                if (apk.exists() && !apk.delete()) throw IllegalStateException("تعذر استبدال ملف التحديث السابق.")
                if (!partial.renameTo(apk)) throw IllegalStateException("تعذر تجهيز ملف التحديث للتثبيت.")
                activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit()
                    .putBoolean(PENDING_INSTALL, true).apply()
                activity.runOnUiThread {
                    Toast.makeText(activity, "اكتمل تنزيل التحديث. جارٍ فتح مثبت Android...", Toast.LENGTH_LONG).show()
                    installPending(activity)
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    Toast.makeText(activity, e.message ?: "تعذر تنزيل التحديث.", Toast.LENGTH_LONG).show()
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    fun installPending(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
        if (!prefs.getBoolean(PENDING_INSTALL, false)) return
        val apk = File(File(activity.cacheDir, UPDATE_DIR), UPDATE_FILE)
        if (!apk.isFile || apk.length() < 1024L) {
            prefs.edit().putBoolean(PENDING_INSTALL, false).apply()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
            try {
                activity.startActivity(Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.packageName)
                ))
            } catch (_: Exception) {
                Toast.makeText(activity, "اسمح بتثبيت التطبيقات من هذا المصدر ثم أعد المحاولة.", Toast.LENGTH_LONG).show()
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", apk)
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            prefs.edit().putBoolean(PENDING_INSTALL, false).apply()
            activity.startActivity(install)
        } catch (e: Exception) {
            Toast.makeText(activity, e.message ?: "تعذر فتح مثبت التحديث.", Toast.LENGTH_LONG).show()
        }
    }
}
