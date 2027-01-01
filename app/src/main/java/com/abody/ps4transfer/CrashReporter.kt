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
                ErrorLogManager.record(appContext, "uncaught-crash", error, trace)
            } catch (caughtError: Throwable) {
                ErrorLogManager.record(appContext, "crash-report-write", caughtError)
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
        if (log.isFile && log.length() > 0L) {
            val preview = try { log.readText(Charsets.UTF_8).take(3000) } catch (caughtError: Exception) { ErrorLogManager.record(activity, "crash-report-preview-read", caughtError); "تعذرت قراءة سجل الانهيار." }
            AlertDialog.Builder(activity)
                .setTitle("تم حفظ سجل انهيار سابق")
                .setMessage(preview)
                .setPositiveButton("فتح سجل الأخطاء") { _, _ -> ErrorLogManager.show(activity) }
                .setNegativeButton("إغلاق", null)
                .show()
        }
    }

}
