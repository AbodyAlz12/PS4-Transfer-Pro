package com.abody.ps4transfer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

object CrashReporter {
    private const val LOG_NAME = "last-crash.txt"
    @Volatile private var installed = false

    @Synchronized
    fun install(context: android.content.Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val trace = StringWriter().also { writer ->
                    writer.append("PS4 Transfer Pro crash report\n")
                    writer.append("Thread: ").append(thread.name).append('\n')
                    writer.append("Time: ").append(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date())).append("\n\n")
                    error.printStackTrace(PrintWriter(writer))
                }.toString()
                File(appContext.filesDir, LOG_NAME).writeText(trace, Charsets.UTF_8)
            } catch (_: Throwable) {
            } finally {
                if (previous != null) previous.uncaughtException(thread, error)
                else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    kotlin.system.exitProcess(10)
                }
            }
        }
    }

    fun showPending(activity: Activity) {
        val log = File(activity.filesDir, LOG_NAME)
        if (!log.isFile || log.length() == 0L || activity.isFinishing) return
        val preview = try { log.readText(Charsets.UTF_8).take(5000) } catch (e: Exception) { e.message ?: "تعذرت قراءة سجل الانهيار" }
        AlertDialog.Builder(activity)
            .setTitle("تم حفظ سجل خطأ سابق")
            .setMessage(preview)
            .setPositiveButton("مشاركة السجل") { _, _ ->
                try {
                    val uri: Uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", log)
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "PS4 Transfer Pro crash log")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(share, "مشاركة سجل الخطأ"))
                } catch (e: Exception) {
                    AlertDialog.Builder(activity).setMessage("تعذرت مشاركة السجل: " + (e.message ?: "خطأ غير معروف")).setPositiveButton("إغلاق", null).show()
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }
}
