package com.abody.ps4transfer

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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
import java.util.Locale

object AppUpdateManager {
    private const val UPDATE_MANIFEST =
        "https://raw.githubusercontent.com/AbodyAlz12/PS4-Transfer-Pro/redesign/full-ui-and-queue-fix/releases/update.json"
    private const val PREFS = "ps4"
    private const val UPDATE_DIR = "updates"
    private const val UPDATE_FILE = "PS4-Transfer-Pro-update.apk"
    private const val NOTIFICATION_CHANNEL = "ps4_app_updates"
    private const val NOTIFICATION_ID = 781

    fun checkForUpdate(activity: Activity, onUpdate: (String, String, String, String) -> Unit) {
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = DnsFallbackHttp.open(URL(UPDATE_MANIFEST), "GET",
                    mapOf("User-Agent" to "PS4-Transfer-Pro-Android", "Cache-Control" to "no-cache"),
                    8000, 10000)
                if (connection.responseCode !in 200..299) return@Thread
                val manifest = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
                val remoteCode = manifest.optLong("versionCode", 0L)
                val apkUrl = manifest.optString("apkUrl", "")
                val sha256 = manifest.optString("sha256", "").lowercase(Locale.ROOT)
                if (remoteCode <= 0L || apkUrl.isBlank() || !apkUrl.startsWith("https://") ||
                    !sha256.matches(Regex("[a-f0-9]{64}"))) return@Thread
                val packageInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
                val localCode = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else @Suppress("DEPRECATION") packageInfo.versionCode.toLong()
                if (remoteCode <= localCode) return@Thread
                val version = manifest.optString("versionName", "Build $remoteCode")
                val notes = manifest.optString("notes", "تحسينات وإصلاحات عامة.")
                activity.runOnUiThread {
                    if (!activity.isFinishing && (Build.VERSION.SDK_INT < 17 || !activity.isDestroyed)) {
                        onUpdate(version, notes, apkUrl, sha256)
                    }
                }
                postUpdateNotification(activity, version)
            } catch (caughtError: Exception) {
                ErrorLogManager.record(activity, "app-update-check", caughtError)
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun postUpdateNotification(activity: Activity, version: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val manager = activity.getSystemService(Activity.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(
                NOTIFICATION_CHANNEL, "تحديثات التطبيق", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "تنبيهات توفر إصدارات جديدة من PS4 Transfer Pro" })
        }
        val intent = Intent(activity, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(activity, NOTIFICATION_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0))
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(activity, NOTIFICATION_CHANNEL)
            else @Suppress("DEPRECATION") Notification.Builder(activity)
        manager.notify(NOTIFICATION_ID, builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("يتوفر تحديث جديد لـ PS4 Transfer Pro")
            .setContentText(version + " • اضغط لفتح التطبيق")
            .setContentIntent(pending).setAutoCancel(true).build())
    }

    fun downloadAndInstall(activity: Activity, apkUrl: String, expectedSha256: String) {
        Thread {
            var connection: HttpURLConnection? = null
            try {
                val directory = File(activity.cacheDir, UPDATE_DIR)
                if (!directory.exists() && !directory.mkdirs()) throw IllegalStateException("تعذر إنشاء مجلد التحديث.")
                val apk = File(directory, UPDATE_FILE)
                val partial = File(directory, UPDATE_FILE + ".part")
                connection = DnsFallbackHttp.open(URL(apkUrl), "GET",
                    mapOf("User-Agent" to "PS4-Transfer-Pro-Android", "Accept" to "application/vnd.android.package-archive"),
                    15000, 60000)
                if (connection.responseCode !in 200..299) throw IllegalStateException("فشل تنزيل التحديث (HTTP ${connection.responseCode}).")
                val expectedSize = connection.contentLengthLong
                val digest = MessageDigest.getInstance("SHA-256")
                var received = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(partial).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            received += count
                        }
                        output.fd.sync()
                    }
                }
                if (received < 1024L || (expectedSize > 0L && received != expectedSize))
                    throw IllegalStateException("ملف التحديث غير مكتمل؛ لم يتم تثبيته.")
                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
                if (!actualSha256.equals(expectedSha256, true))
                    throw IllegalStateException("فشل التحقق من SHA-256؛ رُفض ملف التحديث.")
                val archive = activity.packageManager.getPackageArchiveInfo(partial.absolutePath, 0)
                    ?: throw IllegalStateException("الملف الذي تم تنزيله ليس APK صالحاً.")
                if (archive.packageName != activity.packageName)
                    throw IllegalStateException("ملف التحديث لا يخص تطبيق PS4 Transfer Pro.")
                if (apk.exists() && !apk.delete()) throw IllegalStateException("تعذر استبدال ملف التحديث السابق.")
                if (!partial.renameTo(apk)) throw IllegalStateException("تعذر تجهيز ملف التحديث للتثبيت.")
                activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit()
                    .putBoolean("pending_app_update_install", true).apply()
                activity.runOnUiThread {
                    Toast.makeText(activity, "اكتمل التنزيل والتحقق من الملف. جارٍ فتح مثبت Android...", Toast.LENGTH_LONG).show()
                    installPending(activity)
                }
            } catch (error: Exception) {
                ErrorLogManager.record(activity, "app-update-download-install", error)
                activity.runOnUiThread {
                    Toast.makeText(activity, error.message ?: "تعذر تنزيل التحديث.", Toast.LENGTH_LONG).show()
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    fun installPending(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
        if (!prefs.getBoolean("pending_app_update_install", false)) return
        val apk = File(File(activity.cacheDir, UPDATE_DIR), UPDATE_FILE)
        if (!apk.isFile || apk.length() < 1024L) {
            prefs.edit().putBoolean("pending_app_update_install", false).apply()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
            try {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.packageName)))
            } catch (caughtError: Exception) {
                ErrorLogManager.record(activity, "app-update-install-permission", caughtError)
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
            activity.startActivity(install)
            prefs.edit().putBoolean("pending_app_update_install", false).apply()
        } catch (error: Exception) {
            ErrorLogManager.record(activity, "app-update-launch-installer", error)
            Toast.makeText(activity, error.message ?: "تعذر فتح مثبت التحديث.", Toast.LENGTH_LONG).show()
        }
    }
}
