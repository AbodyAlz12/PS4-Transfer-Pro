package com.abody.ps4transfer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Persistent diagnostics for debug builds only. Release builds compile every entry point
 * to a no-op through BuildConfig.DEBUG, so no diagnostic file or UI is shipped enabled.
 */
object ErrorLogManager {
    private const val FILE_NAME = "experimental-error-log.jsonl"
    private const val MAX_BYTES = 512 * 1024L
    private val lock = Any()

    fun record(context: android.content.Context, operation: String, error: Throwable? = null, details: String = "") {
        if (!BuildConfig.DEBUG) return
        try {
            val safeOperation = redact(operation).take(120)
            val message = redact(error?.message ?: details.ifBlank { "Unknown error" }).take(2000)
            val trace = error?.stackTraceToString()?.let(::redact)?.take(12000) ?: ""
            val row = JSONObject()
                .put("time", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).format(Date()))
                .put("build", BuildConfig.BUILD_NUMBER)
                .put("version", BuildConfig.VERSION_NAME)
                .put("operation", safeOperation)
                .put("message", message)
                .put("stackTrace", trace)
                .put("android", Build.VERSION.RELEASE ?: "unknown")
                .put("sdk", Build.VERSION.SDK_INT)
                .toString() + "\n"
            synchronized(lock) {
                val file = File(context.applicationContext.filesDir, FILE_NAME)
                if (file.exists() && file.length() + row.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
                    val old = file.readLines(Charsets.UTF_8).takeLast(300)
                    file.writeText(old.joinToString("\n", postfix = if (old.isEmpty()) "" else "\n"), Charsets.UTF_8)
                }
                file.appendText(row, Charsets.UTF_8)
                if (file.length() > MAX_BYTES) {
                    val lines = file.readLines(Charsets.UTF_8).takeLast(200)
                    file.writeText(lines.joinToString("\n", postfix = if (lines.isEmpty()) "" else "\n"), Charsets.UTF_8)
                }
            }
        } catch (caughtError: Throwable) {
            // Avoid recursive file logging when the diagnostic writer itself fails.
            android.util.Log.e("ErrorLogManager", "Failed to persist diagnostic entry", caughtError)
        }
    }

    private fun redact(value: String): String = value
        .replace(Regex("(?i)(password|passwd|pass|token|authorization|cookie)\\s*[:=]\\s*[^\\s,;]+"), "$1=[REDACTED]")
        .replace(Regex("(?i)ftp://[^\\s]+"), "ftp://[REDACTED]")

    fun show(activity: Activity) {
        if (!BuildConfig.DEBUG || activity.isFinishing) return
        val file = File(activity.filesDir, FILE_NAME)
        val preview = try {
            if (!file.isFile) "لا توجد أخطاء مسجلة حتى الآن."
            else {
                val grouped = linkedMapOf<String, Pair<JSONObject, Int>>()
                file.readLines(Charsets.UTF_8).takeLast(1000).forEach { line ->
                    try {
                        val row = JSONObject(line)
                        val key = row.optString("operation") + "|" + row.optString("message")
                        val previous = grouped[key]
                        grouped[key] = row to ((previous?.second ?: 0) + 1)
                    } catch (_: Exception) { }
                }
                if (grouped.isEmpty()) "لا توجد أخطاء مسجلة حتى الآن."
                else grouped.values.joinToString("\n\n") { (row, count) ->
                    buildString {
                        append(row.optString("time")).append(" • ").append(row.optString("operation"))
                        append("\n").append(row.optString("message"))
                        if (count > 1) append("\nتكرر ").append(count).append(" مرات")
                    }
                }.takeLast(12000)
            }
        } catch (e: Exception) { record(activity, "error-log-preview-read", e); "تعذرت قراءة السجل: " + (e.message ?: "خطأ غير معروف") }
        AlertDialog.Builder(activity)
            .setTitle("سجل أخطاء النسخة التجريبية")
            .setMessage(preview)
            .setPositiveButton("مشاركة الملف") { _, _ -> share(activity, file) }
            .setNeutralButton("مسح السجل") { _, _ -> try { file.delete() } catch (e: Exception) { record(activity, "error-log-delete", e) } }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun share(activity: Activity, file: File) {
        if (!file.isFile || file.length() == 0L) {
            AlertDialog.Builder(activity).setMessage("السجل فارغ حالياً.").setPositiveButton("إغلاق", null).show()
            return
        }
        try {
            val uri: Uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/x-ndjson"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "PS4 Transfer Pro experimental diagnostics")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "مشاركة سجل الأخطاء"))
        } catch (e: Exception) {
            record(activity, "error-log-share", e)
            AlertDialog.Builder(activity).setMessage("تعذرت مشاركة السجل: ${e.message}").setPositiveButton("إغلاق", null).show()
        }
    }
}
