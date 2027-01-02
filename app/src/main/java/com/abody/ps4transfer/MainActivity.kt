package com.abody.ps4transfer

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContentValues
import android.provider.MediaStore
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Path
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import android.os.Bundle
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import java.io.BufferedReader
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.HttpURLConnection
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    // PS4_TRANSFER_PRO_UI_FIXES_2026_12_27
    // Verified layout fix: install action uses a full-height Button; speed ticker uses a real newline.

    private var bg = Color.parseColor("#0B1220")
    private var cardColor = Color.parseColor("#16213A")
    private var blue = Color.parseColor("#2F80ED")
    private var gray = Color.parseColor("#C7D2E2")
    private var green = Color.parseColor("#16A085")
    private var amber = Color.parseColor("#D99A32")
    private var danger = Color.parseColor("#C6535B")
    private var surfaceAlt = Color.parseColor("#202D43")
    private val appTypeface: Typeface by lazy {
        try { Typeface.createFromAsset(assets, "fonts/cairo.ttf") }
        catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); Typeface.create("sans-serif", Typeface.NORMAL) }
    }

    private lateinit var pages: MutableList<LinearLayout>
    private lateinit var navBtns: MutableList<TextView>
    private var homeConnectionStatus: TextView? = null
    private var homeIpValue: TextView? = null
    private var homeHistoryBox: LinearLayout? = null
    private var transferPercentText: TextView? = null
    private var transferCurrentSpeedText: TextView? = null
    private var transferEtaText: TextView? = null
    private var transferAverageText: TextView? = null
    private var transferFilesText: TextView? = null
    @Volatile private var ps4ConnectionVerified = false
    private var activeTransferNameText: TextView? = null
    private var transferProgressHeader: View? = null
    private var transferMetrics: View? = null
    private var navContainer: FrameLayout? = null
    private var navIndicator: View? = null
    private var selectedPageIndex: Int = 0
    private val navPageIndices = listOf(3, 2, 4, 0)
    private var phoneCurrentPath: String = Environment.getExternalStorageDirectory().absolutePath
    private val gameCoverFtpLock = Any()
    private lateinit var ipInput: EditText
    private lateinit var portInput: EditText
    private lateinit var destInput: EditText
    private lateinit var statusText: TextView
    private lateinit var connStatusText: TextView
    private lateinit var filesBackButton: Button
    private lateinit var filesFloatingBackButton: Button
    private lateinit var speedText: TextView
    private lateinit var pauseButton: Button
    private var activeProgressBar: ProgressBar? = null
    private lateinit var filesBox: LinearLayout
    private lateinit var pathText: TextView
    private lateinit var progress: ProgressBar
    private var currentPath = "/"
    private var pendingDownloadName = ""
    @Volatile private var discoveryRunning = false
    private val discoveryHandler = Handler(Looper.getMainLooper())
    private val periodicDiscovery = object : Runnable {
        override fun run() {
            if (isFinishing) return
            // Do not rebuild the application list on the discovery timer; refresh is user-triggered.
            if (::ipInput.isInitialized && !discoveryRunning && !queueRunning && !urlDownloadRunning && !phoneCopyRunning && directInstallServer == null && phoneCopyDataSocket == null) discover()
            // Discovery is manual; do not schedule background refreshes.
        }
    }
    private var sortMode = "name_asc"
    private var searchTerm = ""
    private var pendingRemoteCopyPath: String? = null
    private var selectedRemoteFileName: String? = null
    private var pendingRemoteCopyName: String? = null
    private var fileGridMode = false
    private var phoneFilesFilter = "all"
    private var selectedPhoneEntry: PhoneFileEntry? = null
    private var phoneStorageSummary: TextView? = null
    private var phoneStorageRing: View? = null
    private var phoneFilterTabs: LinearLayout? = null
    private var pasteButton: Button? = null
    private var filesFloatingPasteButton: Button? = null
    private var filesVisited = false
    private var appsVisited = false
    private var navigationCount = 0
    private val sessionStartedAt = System.currentTimeMillis()
    @Volatile private var phoneCopyCancelRequested = false
    @Volatile private var phoneCopyPaused = false
    @Volatile private var phoneCopyRunning = false
    private val phoneCopyPauseLock = java.lang.Object()
    @Volatile private var phoneCopyPauseButton: Button? = null
    @Volatile private var phoneCopyDataSocket: Socket? = null
    private var phoneCopyDialog: AlertDialog? = null
    private var fileViewModeButton: View? = null
    private var phoneFolderSelectButton: Button? = null
    @Volatile private var phoneTreeUri: Uri? = null
    @Volatile private var phoneCurrentDocId: String? = null
    private val phoneFolderStack = mutableListOf<Pair<String, String>>()
    @Volatile private var pendingPhoneCopyUri: Uri? = null
    @Volatile private var pendingPhoneCopyName: String? = null
    @Volatile private var showingPhoneFiles = true
    private var urlDownloadControls: LinearLayout? = null
    private var urlPauseButton: Button? = null
    @Volatile private var urlDownloadConnection: HttpURLConnection? = null
    @Volatile private var urlDownloadPaused = false
    @Volatile private var urlDownloadCancelled = false
    @Volatile private var urlDownloadRunning = false
    @Volatile private var activeLibraryDownloadInput: InputStream? = null
    @Volatile private var pendingUrlDownload = ""
    @Volatile private var pendingUrlStart = false
    @Volatile private var pendingDirectInstallUri: Uri? = null
    @Volatile private var pendingDirectInstallName = ""
    @Volatile private var pendingDirectInstallSize = 0L
    @Volatile private var pendingUrlDownloadName = "download.bin"
    private val urlDownloadLock = java.lang.Object()
    private var lastCancelledSummary: String? = null
    private lateinit var phoneSourceTab: TextView
    private lateinit var ps4SourceTab: TextView
    private lateinit var ps4AppsBox: LinearLayout
    private lateinit var ps4AppsCategoryBar: LinearLayout
    private var ps4AppsSearchTerm = ""
    private var ps4AppsCategory = "الكل"
    private var ps4AppsSortMode = "name_asc"
    private var ps4AppsFilterMode = "all"
    private var ps4AppsGridMode = false
    private var ps4AppsRenderGeneration = 0
    private var remoteFilesRenderGeneration = 0
    private var pendingLibraryDownloadId: String? = null
    private data class Ps4AppEntry(val id: String, val name: String, val description: String, val category: String, val version: String, val size: Long, val uri: String, val url: String, val updatedAt: Long = 0L)
    private val remoteCoverLoading = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val coverExtractionTargets = java.util.concurrent.ConcurrentHashMap<String, MutableSet<ImageView>>()
    private val remoteDirectoryCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String>>()
    private val ps4AppCoverCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private val ps4CoverExecutor = Executors.newFixedThreadPool(4)
    private val ps4AppCoverLoading = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val ps4CoverRetryCount = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val ps4CoverTargets = java.util.concurrent.ConcurrentHashMap<String, MutableSet<ImageView>>()
    private val appSizeLookupAttempted = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val appSizeExecutor = Executors.newFixedThreadPool(3)
    private val appSizeRefreshHandler = Handler(Looper.getMainLooper())
    private val appSizeRefreshRunnable = Runnable {
        // Metadata completion must not rebuild the visible list while the user is scrolling.
        // Updated sizes are applied on the next explicit refresh.
    }
    private data class TransferTask(
        val id: String, val uri: Uri, val name: String, val size: Long,
        var state: String = "queued", var sent: Long = 0L,
        var error: String = "", var attempts: Int = 0, var sha256: String = ""
    )
    private data class PhoneFileEntry(
        val name: String, val documentId: String, val uri: Uri,
        val isDirectory: Boolean, val size: Long, val modified: Long, val mimeType: String
    )
    private val transferQueue = mutableListOf<TransferTask>()
    private val queueLock = java.lang.Object()
    @Volatile private var queueRunning = false
    @Volatile private var queuePaused = false
    @Volatile private var activeTaskId: String? = null
    @Volatile private var liveTransferName = ""
    @Volatile private var liveTransferSent = 0L
    @Volatile private var liveTransferTotal = 0L
    @Volatile private var liveTransferSpeed = 0.0
    @Volatile private var liveTransferAverageSpeed = 0.0
    @Volatile private var liveTransferLastDataAt = 0L
    @Volatile private var liveTransferStartedAt = 0L
    private val liveSpeedHandler = Handler(Looper.getMainLooper())
    private val liveSpeedTicker = object : Runnable {
        override fun run() {
            if ((!queueRunning && directInstallServer == null) || !::speedText.isInitialized) return
            val now = android.os.SystemClock.elapsedRealtime()
            // Keep the last measured non-zero throughput between sparse HTTP Range requests.
            // A quiet second is not proof that the transfer has stopped.
            val speed = if (TransferRuntime.paused) 0.0 else liveTransferSpeed
            val remaining = (liveTransferTotal - liveTransferSent).coerceAtLeast(0L)
            val eta = if (TransferRuntime.paused) "متوقف مؤقتاً"
                else if (speed > 1.0 && remaining > 0L) formatEta(kotlin.math.ceil(remaining / speed).toLong())
                else if (remaining == 0L) "0 ثانية"
                else "يُحسب حسب آخر سرعة مقاسة"
            val percent = if (liveTransferTotal > 0L) (liveTransferSent * 100L / liveTransferTotal).toInt().coerceIn(0, 100) else 0
            val elapsedSeconds = ((now - liveTransferStartedAt).coerceAtLeast(1L) / 1000.0)
            val average = if (liveTransferAverageSpeed > 0.0) liveTransferAverageSpeed
                else if (liveTransferStartedAt > 0L) liveTransferSent / elapsedSeconds else 0.0
            transferPercentText?.text = "$percent%"
            transferCurrentSpeedText?.text = String.format(Locale.US, "%.2f MB/s", speed / 1048576.0)
            transferEtaText?.text = if (liveTransferTotal > 0L) eta else "غير متاح"
            transferAverageText?.text = if (liveTransferStartedAt > 0L) String.format(Locale.US, "%.2f MB/s", average / 1048576.0) else "—"
            transferFilesText?.text = if (directInstallServer != null) "1" else synchronized(queueLock) { transferQueue.count { it.state == "queued" || it.state == "running" || it.state == "paused" }.toString() }
            if (::progress.isInitialized) { progress.max = 1000; progress.progress = if (liveTransferTotal > 0L) (liveTransferSent * 1000L / liveTransferTotal).toInt().coerceIn(0, 1000) else 0 }
            speedText.text = if (liveTransferSent <= 0L && speed <= 1.0) "$liveTransferName • بانتظار PS4 لطلب الملف" else liveTransferName
            transferCurrentSpeedText?.text = String.format(Locale.US, "%.2f MB/s", speed / 1048576.0)
            activeTransferNameText?.text = liveTransferName
            liveSpeedHandler.postDelayed(this, 1000L)
        }
    }
    @Volatile private var activeDataSocket: Socket? = null
    private val cancelledTaskIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private lateinit var queueBox: LinearLayout
    private lateinit var queueSummary: TextView
    private lateinit var queueStatsBox: LinearLayout
    private var queueManagerRefresh: (() -> Unit)? = null
    private lateinit var statsBytesText: TextView
    private lateinit var statsCountText: TextView
    @Volatile private var directInstallServer: LocalPkgHttpServer? = null
    @Volatile private var activeDirectQueueTaskId: String? = null
    // Cache a remote PKG once when its host ignores HTTP Range; otherwise every
    // PS4 range request would redownload and discard the entire preceding file.
    private val remotePkgCacheLock = java.lang.Object()
    private val activeRemoteCacheConnections = java.util.concurrent.ConcurrentHashMap.newKeySet<HttpURLConnection>()
    private var remotePkgCacheUrl: String = ""
    private var remotePkgCacheFile: File? = null
    // Non-seekable SAF providers are spooled once; each PS4 HTTP range then uses a local seek.
    private val localPkgCacheLock = java.lang.Object()
    private var localPkgCacheUri: String = ""
    private var localPkgCacheFile: File? = null
    @Volatile private var remoteDirectInstallTemp: File? = null
    @Volatile private var directPkgPreparing = false

    private fun clearLocalPkgCache() {
        synchronized(localPkgCacheLock) {
            try { localPkgCacheFile?.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); }
            localPkgCacheFile = null
            localPkgCacheUri = ""
            listOfNotNull(externalCacheDir, cacheDir).distinct().forEach { directory ->
                try {
                    directory.listFiles()?.filter { it.isFile && it.name.startsWith("ps4-local-pkg-") && it.name.endsWith(".cache") }
                        ?.forEach { it.delete() }
                } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); }
            }
        }
    }

    private fun clearRemotePkgCache() {
        // Disconnect blocked HTTP reads before waiting for the cache lock.
        activeRemoteCacheConnections.toList().forEach { try { it.disconnect() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);} }
        activeRemoteCacheConnections.clear()
        synchronized(remotePkgCacheLock) {
            try { remotePkgCacheFile?.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            remotePkgCacheFile = null
            remotePkgCacheUrl = ""
            // Remove abandoned cache files left if Android killed the app mid-transfer.
            listOfNotNull(externalCacheDir, cacheDir).distinct().forEach { directory ->
                try {
                    directory.listFiles()?.filter {
                        it.isFile && it.name.startsWith("ps4-remote-pkg-") && it.name.endsWith(".cache")
                    }?.forEach { it.delete() }
                } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            }
        }
    }

    private fun openCachedRemoteRange(file: File, start: Long, end: Long): InputStream {
        if (!file.isFile || file.length() <= end)
            throw Exception("تعذر تجهيز نطاق ملف PKG المخزن مؤقتاً.")
        val input = FileInputStream(file)
        try {
            input.channel.position(start)
            return input
        } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            try { input.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            throw e
        }
    }
    private val gameCoverCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private val gameCoverMissCache = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val localPackageCoverCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private val remotePackageCoverCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private val gameCoverExecutor = Executors.newFixedThreadPool(4)
    private val gameCoverLoading = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val gameCoverTargets = java.util.concurrent.ConcurrentHashMap<String, MutableSet<ImageView>>()
    private var lastNotificationUpdate = 0L
    private val transferCommandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.getStringExtra(TransferKeepAliveService.EXTRA_COMMAND)) {
                TransferKeepAliveService.ACTION_PAUSE -> {
                    if (urlDownloadRunning) {
                        urlDownloadPaused = true
                        urlDownloadConnection?.disconnect()
                        urlPauseButton?.text = tr("استئناف النقل")
                    } else if (phoneCopyRunning) {
                        phoneCopyPaused = true
                        phoneCopyPauseButton?.text = tr("استئناف النقل")
                    } else {
                        directInstallServer?.setPaused(true)
                        queuePaused = true
                        if (::pauseButton.isInitialized) pauseButton.text = tr("استئناف النقل")
                    }
                    synchronized(queueLock) { queueLock.notifyAll() }
                    synchronized(urlDownloadLock) { urlDownloadLock.notifyAll() }
                    synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
                    setStatus("تم إيقاف النقل مؤقتاً من الإشعار.")
                }
                TransferKeepAliveService.ACTION_RESUME -> {
                    if (urlDownloadRunning) {
                        urlDownloadPaused = false
                        urlPauseButton?.text = tr("إيقاف مؤقت")
                    } else if (phoneCopyRunning) {
                        phoneCopyPaused = false
                        phoneCopyPauseButton?.text = tr("إيقاف مؤقت")
                    } else {
                        directInstallServer?.setPaused(false)
                        queuePaused = false
                        if (::pauseButton.isInitialized) pauseButton.text = tr("إيقاف مؤقت")
                    }
                    synchronized(queueLock) { queueLock.notifyAll() }
                    synchronized(urlDownloadLock) { urlDownloadLock.notifyAll() }
                    synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
                    setStatus("تم استئناف النقل من الإشعار.")
                }
                TransferKeepAliveService.ACTION_CANCEL -> {
                    if (urlDownloadRunning) cancelUrlDownload()
                    else if (phoneCopyRunning) {
                        phoneCopyCancelRequested = true
                        TransferRuntime.cancelRequested = true
                        phoneCopyPaused = false
                        try { phoneCopyDataSocket?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                        synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
                    } else cancelAllTransfers()
                }
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun outlinedCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#0B1B36"), Color.parseColor("#071329"))).apply {
            cornerRadius = dp(18).toFloat(); setStroke(dp(1), Color.parseColor("#315B91"))
        }
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
    }

    private fun materialIconDrawable(name: String, tint: Int, sizeDp: Int = 22): android.graphics.drawable.Drawable =
        object : android.graphics.drawable.Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint; style = Paint.Style.STROKE; strokeWidth = 1.9f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
            override fun draw(canvas: Canvas) {
                val b = bounds; if (b.width() <= 0 || b.height() <= 0) return
                canvas.save(); canvas.translate(b.left.toFloat(), b.top.toFloat()); canvas.scale(b.width()/24f,b.height()/24f)
                val p = Path()
                when (name) {
                    "bell" -> { p.moveTo(18f,16f); p.lineTo(6f,16f); p.quadTo(8f,14f,8f,10f); p.lineTo(8f,9f); p.quadTo(8f,5f,12f,4f); p.quadTo(16f,5f,16f,9f); p.lineTo(16f,10f); p.quadTo(16f,14f,18f,16f); canvas.drawPath(p,paint); canvas.drawArc(10f,17f,14f,21f,0f,180f,false,paint); paint.style=Paint.Style.FILL; canvas.drawCircle(19f,5f,2f,paint); paint.style=Paint.Style.STROKE }
                    "more", "more-vert" -> { paint.style=Paint.Style.FILL; canvas.drawCircle(12f,5f,1.8f,paint); canvas.drawCircle(12f,12f,1.8f,paint); canvas.drawCircle(12f,19f,1.8f,paint); paint.style=Paint.Style.STROKE }
                    "download" -> { p.moveTo(12f,3f); p.lineTo(12f,15f); p.moveTo(7f,10f); p.lineTo(12f,15f); p.lineTo(17f,10f); canvas.drawPath(p,paint); canvas.drawLine(4f,20f,20f,20f,paint) }
                    "lan" -> { canvas.drawRoundRect(3f,4f,21f,19f,2f,2f,paint); canvas.drawLine(12f,19f,12f,22f,paint); canvas.drawLine(8f,22f,16f,22f,paint); canvas.drawCircle(8f,11f,1f,paint); canvas.drawCircle(12f,11f,1f,paint); canvas.drawCircle(16f,11f,1f,paint) }
                    "palette" -> { p.moveTo(12f,3f); p.cubicTo(5f,3f,3f,8f,3f,12f); p.cubicTo(3f,18f,8f,21f,13f,21f); p.cubicTo(16f,21f,16f,18f,15f,16f); p.cubicTo(14f,14f,17f,14f,19f,13f); p.cubicTo(23f,11f,20f,3f,12f,3f); canvas.drawPath(p,paint); canvas.drawCircle(8f,9f,1f,paint); canvas.drawCircle(12f,7f,1f,paint); canvas.drawCircle(16f,9f,1f,paint) }
                    "info" -> { canvas.drawCircle(12f,12f,9f,paint); canvas.drawLine(12f,11f,12f,17f,paint); paint.style=Paint.Style.FILL; canvas.drawCircle(12f,7f,1f,paint); paint.style=Paint.Style.STROKE }
                    "archive" -> { canvas.drawRoundRect(3f,5f,21f,20f,2f,2f,paint); canvas.drawLine(3f,9f,21f,9f,paint); canvas.drawLine(10f,12f,14f,12f,paint) }
                    "trash", "trash-2" -> { canvas.drawRoundRect(6f,8f,18f,21f,2f,2f,paint); canvas.drawLine(4f,6f,20f,6f,paint); canvas.drawLine(9f,3f,15f,3f,paint); canvas.drawLine(10f,11f,10f,18f,paint); canvas.drawLine(14f,11f,14f,18f,paint) }
                    "pkg" -> { canvas.drawRoundRect(3f,5f,21f,20f,2f,2f,paint); canvas.drawLine(3f,9f,21f,9f,paint); canvas.drawLine(8f,13f,16f,13f,paint); canvas.drawLine(8f,16f,16f,16f,paint) }
                    "prx" -> { p.moveTo(6f,3f);p.lineTo(14f,3f);p.lineTo(19f,8f);p.lineTo(19f,21f);p.lineTo(6f,21f);p.close();canvas.drawPath(p,paint);canvas.drawLine(9f,12f,16f,12f,paint);canvas.drawLine(9f,16f,14f,16f,paint) }
                    "extension" -> { p.moveTo(4f,8f);p.lineTo(9f,8f);p.cubicTo(8f,3f,16f,3f,15f,8f);p.lineTo(20f,8f);p.lineTo(20f,16f);p.lineTo(15f,16f);p.cubicTo(16f,21f,8f,21f,9f,16f);p.lineTo(4f,16f);p.close();canvas.drawPath(p,paint) }
                    "image" -> { canvas.drawRoundRect(3f,4f,21f,20f,2f,2f,paint); canvas.drawCircle(8f,9f,2f,paint); p.moveTo(4f,18f);p.lineTo(10f,12f);p.lineTo(14f,16f);p.lineTo(17f,13f);p.lineTo(21f,18f);canvas.drawPath(p,paint) }
                    "movie" -> { canvas.drawRoundRect(3f,5f,21f,19f,2f,2f,paint);canvas.drawLine(3f,9f,21f,9f,paint);canvas.drawLine(3f,15f,21f,15f,paint);canvas.drawLine(8f,5f,8f,9f,paint);canvas.drawLine(16f,5f,16f,9f,paint) }
                    "description" -> { p.moveTo(6f,3f);p.lineTo(14f,3f);p.lineTo(19f,8f);p.lineTo(19f,21f);p.lineTo(6f,21f);p.close();canvas.drawPath(p,paint);canvas.drawLine(9f,12f,16f,12f,paint);canvas.drawLine(9f,16f,16f,16f,paint) }
                    "insert_drive_file" -> { p.moveTo(6f,3f);p.lineTo(14f,3f);p.lineTo(19f,8f);p.lineTo(19f,21f);p.lineTo(6f,21f);p.close();canvas.drawPath(p,paint);canvas.drawLine(14f,3f,14f,8f,paint);canvas.drawLine(14f,8f,19f,8f,paint) }
                    "wifi" -> { canvas.drawArc(3f,4f,21f,22f,220f,100f,false,paint); canvas.drawArc(6f,7f,18f,19f,220f,100f,false,paint); paint.style=Paint.Style.FILL; canvas.drawCircle(12f,17f,1.4f,paint); paint.style=Paint.Style.STROKE; canvas.drawRoundRect(4f,17f,20f,22f,2f,2f,paint) }
                    "speed" -> { canvas.drawArc(3f,4f,21f,22f,180f,180f,false,paint); canvas.drawLine(12f,13f,17f,8f,paint); paint.style=Paint.Style.FILL; canvas.drawCircle(12f,13f,1.7f,paint); paint.style=Paint.Style.STROKE }
                    "folder" -> { p.moveTo(3f,7f); p.lineTo(10f,7f); p.lineTo(12f,9f); p.lineTo(21f,9f); p.quadTo(22f,9f,22f,11f); p.lineTo(20f,19f); p.quadTo(20f,20f,18f,20f); p.lineTo(5f,20f); p.quadTo(3f,20f,3f,18f); p.close(); canvas.drawPath(p,paint) }
                    "pause" -> { canvas.drawCircle(12f,12f,9f,paint); paint.strokeWidth=2.6f; canvas.drawLine(9f,8f,9f,16f,paint); canvas.drawLine(15f,8f,15f,16f,paint) }
                    "history" -> { p.moveTo(4f,8f); p.lineTo(4f,3f); p.lineTo(9f,3f); canvas.drawPath(p,paint); canvas.drawArc(3f,3f,21f,21f,300f,300f,false,paint); canvas.drawLine(12f,7f,12f,12f,paint); canvas.drawLine(12f,12f,16f,14f,paint) }
                    "list" -> { canvas.drawRoundRect(4f,4f,20f,20f,2f,2f,paint); for(y in listOf(8f,12f,16f)){canvas.drawCircle(8f,y,0.8f,paint);canvas.drawLine(11f,y,17f,y,paint)} }
                    "edit" -> { p.moveTo(4f,17f);p.lineTo(15f,6f);p.lineTo(18f,9f);p.lineTo(7f,20f);p.lineTo(3f,21f);p.close();canvas.drawPath(p,paint);canvas.drawLine(13f,8f,16f,11f,paint) }
                    "chevron-left" -> { p.moveTo(15f,5f);p.lineTo(8f,12f);p.lineTo(15f,19f);canvas.drawPath(p,paint) }
                    "settings" -> { canvas.drawCircle(12f,12f,4f,paint); for(i in 0..7){val a=Math.toRadians(i*45.0);canvas.drawLine(12+kotlin.math.cos(a).toFloat()*6,12+kotlin.math.sin(a).toFloat()*6,12+kotlin.math.cos(a).toFloat()*9,12+kotlin.math.sin(a).toFloat()*9,paint)} }
                    "apps" -> { for(x in listOf(4f,13f)) for(y in listOf(4f,13f)) canvas.drawRoundRect(x,y,x+7,y+7,1.5f,1.5f,paint) }
                    "transfer" -> { p.moveTo(4f,8f);p.lineTo(19f,8f);p.lineTo(16f,5f);canvas.drawPath(p,paint);p.reset();p.moveTo(20f,16f);p.lineTo(5f,16f);p.lineTo(8f,19f);canvas.drawPath(p,paint) }
                    "upload" -> { p.moveTo(12f,17f);p.lineTo(12f,4f);p.moveTo(7f,9f);p.lineTo(12f,4f);p.lineTo(17f,9f);canvas.drawPath(p,paint);canvas.drawLine(4f,20f,20f,20f,paint) }
                    "clock" -> { canvas.drawCircle(12f,12f,9f,paint);canvas.drawLine(12f,7f,12f,12f,paint);canvas.drawLine(12f,12f,16f,14f,paint) }
                    "file" -> { p.moveTo(6f,3f);p.lineTo(14f,3f);p.lineTo(19f,8f);p.lineTo(19f,21f);p.lineTo(6f,21f);p.close();canvas.drawPath(p,paint);canvas.drawLine(14f,3f,14f,8f,paint);canvas.drawLine(14f,8f,19f,8f,paint) }
                    "check" -> { canvas.drawCircle(12f,12f,9f,paint);canvas.drawLine(7f,12f,10f,15f,paint);canvas.drawLine(10f,15f,17f,8f,paint) }
                    else -> canvas.drawCircle(12f,12f,8f,paint)
                }
                canvas.restore()
            }
            override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
            override fun setColorFilter(colorFilter:android.graphics.ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
            @Deprecated("Deprecated in Android") override fun getOpacity():Int=android.graphics.PixelFormat.TRANSLUCENT
            override fun getIntrinsicWidth():Int=dp(sizeDp)
            override fun getIntrinsicHeight():Int=dp(sizeDp)
        }

    private fun normalizeTextControls(parent: ViewGroup) {
        for (index in 0 until parent.childCount) {
            val child = parent.getChildAt(index)
            if (child is TextView) {
                child.includeFontPadding = true
                child.setLineSpacing(dp(2).toFloat(), 1.0f)
                child.gravity = child.gravity or Gravity.CENTER_VERTICAL
                val params = child.layoutParams
                if (params != null && params.height > 0) {
                    params.height = LinearLayout.LayoutParams.WRAP_CONTENT
                    child.layoutParams = params
                }
                if (child is Button) {
                    child.gravity = Gravity.CENTER
                    child.setPadding(child.paddingLeft, dp(10), child.paddingRight, dp(10))
                    child.minHeight = dp(48)
                    child.minimumHeight = dp(48)
                }
            }
            if (child is ViewGroup) normalizeTextControls(child)
        }
    }

    private fun rounded(color: Int, radius: Float): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = radius
        return d
    }

    private fun text(t: String, size: Float, color: Int, bold: Boolean): TextView {
        val v = TextView(this)
        v.text = tr(t)
        v.textSize = size
        v.setTextColor(color)
        v.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
        v.typeface = Typeface.create(appTypeface, if (bold) Typeface.BOLD else Typeface.NORMAL)
        // Shared Arabic-safe metrics: preserve font extents and add vertical breathing room.
        v.includeFontPadding = true
        v.setLineSpacing(dp(2).toFloat(), 1.0f)
        v.setPadding(v.paddingLeft, dp(6), v.paddingRight, dp(6))
        v.minimumHeight = dp(32)
        v.gravity = v.gravity or Gravity.CENTER_VERTICAL
        return v
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = rounded(cardColor, 22f)
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 0, 0, dp(12))
        c.layoutParams = lp
        return c
    }

    private fun smallBtn(t: String, action: () -> Unit): Button {
        val b = Button(this)
        b.text = tr(t)
        b.textSize = 14f
        b.isAllCaps = false
        b.typeface = Typeface.DEFAULT_BOLD
        b.setTextColor(Color.WHITE)
        val key = t.lowercase(Locale.ROOT)
        val fill = when {
            key.contains("حذف") || key.contains("مسح") || key.contains("إلغاء") -> danger
            key.contains("مؤقت") || key.contains("pause") -> amber
            key.contains("رفع") || key.contains("بدء") || key.contains("تثبيت") || key.contains("استئناف") || key.contains("resume") -> green
            key.contains("اختيار") || key.contains("select") -> blue
            else -> surfaceAlt
        }
        b.background = rounded(fill, 14f)
        b.setPadding(dp(12), dp(9), dp(12), dp(9))
        b.includeFontPadding = true
        b.gravity = Gravity.CENTER
        b.minHeight = dp(52)
        b.minimumHeight = dp(52)
        b.height = LinearLayout.LayoutParams.WRAP_CONTENT
        b.elevation = if (fill == surfaceAlt) 0f else 1f
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.setMargins(7, 7, 7, 7)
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
        v.background = rounded(Color.parseColor("#0F1A2E"), 16f)
        v.setPadding(dp(16), dp(12), dp(16), dp(12))
        v.includeFontPadding = true
        v.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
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
        CrashReporter.install(applicationContext)
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        fileGridMode = prefs.getBoolean("file_grid_mode", false)
        // Remove an old saved low-speed cap once for this performance update.
        // Users can still choose a new cap manually from Settings afterwards.
        if (!prefs.getBoolean("speed_limit_reset_734", false)) {
            prefs.edit().putInt("transfer_limit_mbps", 0).putBoolean("speed_limit_reset_734", true).apply()
        }
        fileGridMode = prefs.getBoolean("file_grid_mode", false)
        ps4AppsGridMode = prefs.getBoolean("ps4_apps_grid_mode", false)
        phoneTreeUri = null
        phoneCurrentDocId = null
        val sharedRoot = Environment.getExternalStorageDirectory().absolutePath
        phoneCurrentPath = prefs.getString("phone_current_path", sharedRoot) ?: sharedRoot
        if (!phoneCurrentPath.startsWith(sharedRoot)) phoneCurrentPath = sharedRoot
        currentPath = if (prefs.getBoolean("remember_path", false)) prefs.getString("last_path", "/") ?: "/" else "/"
        restoreQueue()
        applyTheme(prefs.getString("theme", "night") ?: "night")

        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; layoutDirection=View.LAYOUT_DIRECTION_RTL; setBackgroundColor(Color.parseColor("#050D20")) }
        val header = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; layoutDirection=View.LAYOUT_DIRECTION_RTL; setPadding(dp(14),dp(8),dp(14),dp(8)); layoutParams=LinearLayout.LayoutParams(-1,dp(68)) }
        header.addView(ImageView(this).apply { setImageResource(R.mipmap.ic_launcher); scaleType=ImageView.ScaleType.FIT_CENTER; layoutParams=LinearLayout.LayoutParams(dp(46),dp(46)).apply{marginEnd=dp(9)}; contentDescription="PS4 Transfer Pro" })
        val titleColumn=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_VERTICAL}
        titleColumn.addView(text("PS4 Transfer Pro",19f,Color.WHITE,true).apply{textDirection=View.TEXT_DIRECTION_LTR;gravity=Gravity.START;includeFontPadding=false})
        titleColumn.addView(text("نقل ملفات PKG إلى جهازك بسهولة",10.5f,Color.parseColor("#8FA8CB"),false).apply{gravity=Gravity.START;includeFontPadding=false})
        titleColumn.layoutParams=LinearLayout.LayoutParams(0,-2,1f);header.addView(titleColumn)
        fun headerIcon(icon:String,desc:String,action:()->Unit):View=FrameLayout(this).apply{
            background=GradientDrawable().apply{setColor(Color.parseColor("#0A1931"));cornerRadius=dp(13).toFloat();setStroke(dp(1),Color.parseColor("#294A79"))}
            layoutParams=LinearLayout.LayoutParams(dp(42),dp(42)).apply{marginStart=dp(7)}
            addView(ImageView(this@MainActivity).apply{setImageDrawable(materialIconDrawable(icon,Color.parseColor("#D9E8FF"),22));layoutParams=FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER);contentDescription=desc})
            setOnClickListener{action()}
        }
        header.addView(headerIcon("more","فتح الإعدادات"){showPage(3)})
        header.addView(headerIcon("bell","الإشعارات"){showHistory()})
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
            col.layoutDirection = View.LAYOUT_DIRECTION_RTL
            col.setPadding(dp(12), dp(6), dp(12), dp(20))
            scroll.clipToPadding = false
            scroll.isFillViewport = false
            scroll.addView(col)
            frame.addView(scroll)
            pages.add(col)
            return col
        }

        // ===== شاشة النقل: إعادة بناء وفق المرجع =====
        val home = page()

        // Mobile dashboard hero: reference-inspired navy/cyan styling without fabricated game artwork or metadata.
        val homeHero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#123A70"), Color.parseColor("#071A37"), Color.parseColor("#06152D"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#287BC8"))
            }
            setPadding(dp(17), dp(15), dp(17), dp(15))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) }
        }
        val heroTop = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        heroTop.addView(ImageView(this).apply {
            setImageDrawable(materialIconDrawable("apps", Color.parseColor("#65C8FF"), 29))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
            contentDescription = tr("لوحة PS4")
        })
        val heroTitles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        heroTitles.addView(text("مركز PS4", 20f, Color.WHITE, true).apply { gravity = Gravity.END })
        heroTitles.addView(text("إدارة الاتصال والنقل والملفات وتطبيقات الجهاز", 11f, Color.parseColor("#B8D9F8"), false).apply {
            gravity = Gravity.END
            maxLines = 2
        })
        heroTop.addView(heroTitles)
        homeHero.addView(heroTop)
        val heroActions = row().apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(11), 0, 0)
        }
        heroActions.addView(smallBtn("جميع الألعاب") { showPage(4) }.apply {
            textSize = 11f
            minHeight = dp(42); minimumHeight = dp(42)
            background = rounded(Color.parseColor("#087CC4"), 12f)
        })
        heroActions.addView(smallBtn("مدير الملفات") { showPage(2) }.apply {
            textSize = 11f
            minHeight = dp(42); minimumHeight = dp(42)
        })
        heroActions.addView(smallBtn("الإعدادات") { showPage(3) }.apply {
            textSize = 11f
            minHeight = dp(42); minimumHeight = dp(42)
        })
        homeHero.addView(heroActions)
        home.addView(homeHero)

        val connectionCard = outlinedCard()
        val connectionHeader = row().apply { gravity=Gravity.CENTER_VERTICAL; layoutDirection=View.LAYOUT_DIRECTION_RTL; setPadding(0,dp(4),0,dp(4)) }
        connectionHeader.addView(ImageView(this).apply { setImageDrawable(materialIconDrawable("wifi",Color.parseColor("#58A8FF"),24)); layoutParams=LinearLayout.LayoutParams(dp(34),dp(34)).apply{marginStart=dp(8)} })
        val connectionTitleColumn=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;layoutParams=LinearLayout.LayoutParams(0,-2,1f)}
        connectionTitleColumn.addView(text("حالة اتصال PS4",16f,Color.WHITE,true))
        homeConnectionStatus=text("● غير متصل",11f,Color.parseColor("#E0A84E"),true)
        connectionTitleColumn.addView(homeConnectionStatus!!)
        connectionHeader.addView(connectionTitleColumn)
        connectionCard.addView(connectionHeader)
        val connectionActionRow = row().apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(0, dp(8), 0, dp(2)) }
        connectionActionRow.addView(smallBtn("إعداد الاتصال") { showPage(1) }.apply { textSize = 10f; minHeight = dp(40); minimumHeight = dp(40) }, LinearLayout.LayoutParams(0, dp(42), 1f))
        connectionActionRow.addView(smallBtn("بحث تلقائي عن PS4") { showPage(1); window.decorView.post { if (::ipInput.isInitialized) discover() } }.apply { textSize = 9f; minHeight = dp(40); minimumHeight = dp(40) }, LinearLayout.LayoutParams(0, dp(42), 1f))
        connectionCard.addView(connectionActionRow)
        val savedIp=prefs.getString("ip","").orEmpty().trim()
        val ipCell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=rounded(Color.parseColor("#0C203D"),12f);setPadding(dp(10),dp(8),dp(10),dp(8));layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)}}
        ipCell.addView(text("عنوان IP",10f,Color.parseColor("#91A9CA"),true))
        val ipRow = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        homeIpValue=text(savedIp.ifBlank { "جارٍ البحث عن PS4..." },14f,Color.WHITE,true).apply{textDirection=View.TEXT_DIRECTION_LTR;gravity=Gravity.START;includeFontPadding=false;layoutParams=LinearLayout.LayoutParams(0,-2,1f)}
        ipRow.addView(homeIpValue!!)
        ipRow.addView(smallBtn("اختبار الاتصال") { testConnection() }.apply {
            textSize = 10f; minHeight = dp(38); minimumHeight = dp(38)
            layoutParams = LinearLayout.LayoutParams(dp(112), dp(40)).apply { marginStart = dp(5) }
        })
        ipCell.addView(ipRow)
        connectionCard.addView(ipCell)
        home.addView(connectionCard)

        val transferCard=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            layoutDirection=View.LAYOUT_DIRECTION_RTL
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#12345D"),Color.parseColor("#091B35"),Color.parseColor("#071329"))).apply {
                cornerRadius=dp(22).toFloat()
                setStroke(dp(1),Color.parseColor("#28649A"))
            }
            setPadding(dp(16),dp(17),dp(16),dp(17))
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply { setMargins(dp(2),dp(7),dp(2),dp(10)) }
        }
        val transferHeading=row().apply{gravity=Gravity.CENTER_VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_RTL}
        transferHeading.addView(ImageView(this).apply{setImageDrawable(materialIconDrawable("upload",Color.parseColor("#58A8FF"),21));layoutParams=LinearLayout.LayoutParams(dp(28),dp(28)).apply{marginEnd=dp(8)}})
        transferHeading.addView(text("النقل الجاري",16f,Color.WHITE,true).apply{maxLines=1;layoutParams=LinearLayout.LayoutParams(0,-2,1f)})
        statusText=text("جاهز لبدء النقل",10f,Color.parseColor("#67B6FF"),true).apply {
            maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END;gravity=Gravity.END
            layoutParams=LinearLayout.LayoutParams(dp(126),-2)
        }
        transferCard.addView(transferHeading)
        statusText.apply {
            maxLines = 3
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(5), 0, dp(5))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        transferCard.addView(statusText)
        activeTransferNameText=text("لا يوجد نقل جارٍ",13f,Color.parseColor("#D2E5FA"),true).apply{
            setPadding(dp(12),dp(12),dp(12),dp(12));maxLines=2
            ellipsize=android.text.TextUtils.TruncateAt.END
            background=rounded(Color.parseColor("#102746"),12f)
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(10);bottomMargin=dp(5) }
        }
        transferCard.addView(activeTransferNameText)
        val progressHeader=row().apply{gravity=Gravity.CENTER_VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_LTR}
        transferProgressHeader = progressHeader
        progressHeader.visibility = View.GONE
        transferPercentText=text("—",30f,Color.WHITE,true).apply{textDirection=View.TEXT_DIRECTION_LTR;gravity=Gravity.START;includeFontPadding=true}
        progressHeader.addView(transferPercentText!!,LinearLayout.LayoutParams(0,-2,1f))
        val speedColumn=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.END}
        speedColumn.addView(text("السرعة الحالية",10f,Color.parseColor("#91A9CA"),false))
        transferCurrentSpeedText=text("0.00 MB/s",17f,Color.parseColor("#4CA8FF"),true).apply{textDirection=View.TEXT_DIRECTION_LTR;gravity=Gravity.END}
        speedColumn.addView(transferCurrentSpeedText!!);progressHeader.addView(speedColumn);transferCard.addView(progressHeader)
        progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=1000;progress=0
            progressDrawable=android.graphics.drawable.LayerDrawable(arrayOf(
                rounded(Color.parseColor("#1C2D4A"),12f),
                android.graphics.drawable.ClipDrawable(GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(Color.parseColor("#1686E8"),Color.parseColor("#16D2F2"))).apply{cornerRadius=dp(12).toFloat()},Gravity.START,android.graphics.drawable.ClipDrawable.HORIZONTAL)
            )).apply{setId(0,android.R.id.background);setId(1,android.R.id.progress)}
            layoutParams=LinearLayout.LayoutParams(-1,dp(13)).apply{topMargin=dp(13);bottomMargin=dp(15)}
        }
        transferCard.addView(progress)
        val metrics=row().apply{gravity=Gravity.CENTER_VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_RTL}
        transferMetrics = metrics
        metrics.visibility = View.GONE
        fun addMetric(label:String,initial:String,icon:String,bind:(TextView)->Unit){
            val cell=LinearLayout(this).apply{
                orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
                background=rounded(Color.parseColor("#102746"),11f)
                layoutParams=LinearLayout.LayoutParams(0,dp(76),1f).apply { setMargins(dp(3),dp(3),dp(3),dp(3)) }
                setPadding(dp(3),dp(8),dp(3),dp(8))
            }
            val top=row().apply{gravity=Gravity.CENTER}
            top.addView(ImageView(this@MainActivity).apply{setImageDrawable(materialIconDrawable(icon,Color.parseColor("#91B5E6"),16));layoutParams=LinearLayout.LayoutParams(dp(18),dp(18)).apply{marginEnd=dp(3)}})
            top.addView(text(label,9f,Color.parseColor("#AABBD4"),false));cell.addView(top)
            val value=text(initial,11f,Color.WHITE,true).apply{gravity=Gravity.CENTER;includeFontPadding=false};bind(value);cell.addView(value);metrics.addView(cell)
        }
        addMetric("الوقت المتبقي","غير متاح","clock"){transferEtaText=it}
        addMetric("متوسط السرعة","—","speed"){transferAverageText=it}
        addMetric("عدد الملفات","0","file"){transferFilesText=it}
        transferCard.addView(metrics)
        speedText=text("",1f,Color.TRANSPARENT,false).apply{visibility=View.GONE};transferCard.addView(speedText)
        val actions=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.CENTER
            layoutDirection=View.LAYOUT_DIRECTION_RTL
            setPadding(0,dp(9),0,0)
        }
        actions.addView(Button(this).apply{
            text="اختيار ملف PKG";textSize=14f;isAllCaps=false;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.WHITE)
            background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(Color.parseColor("#1557E8"),Color.parseColor("#087EDB"))).apply{cornerRadius=dp(13).toFloat()}
            minHeight=0;minimumHeight=0;minimumWidth=0;setPadding(dp(12),0,dp(12),0)
            layoutParams=LinearLayout.LayoutParams(-1,dp(52)).apply{bottomMargin=dp(9)};setOnClickListener{pickFiles()}
        })
        pauseButton=Button(this).apply{
            text=if(queueRunning)"إيقاف مؤقت" else "بدء النقل إلى PS4";textSize=12f;isAllCaps=false;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.WHITE)
            background=rounded(Color.parseColor("#10233F"),13f);minHeight=0;minimumHeight=0;minimumWidth=0;setPadding(dp(8),0,dp(8),0)
            layoutParams=LinearLayout.LayoutParams(-1,dp(52));isEnabled=queueRunning || transferQueue.any{it.state=="queued"};alpha=if(isEnabled)1f else 0.48f
            setOnClickListener{if(queueRunning || directInstallServer != null)pauseQueue()else if(transferQueue.any{it.state=="queued"})upload()else setStatus("اختر ملفاً أولاً لإضافته إلى قائمة الانتظار.")}
        }
        actions.addView(pauseButton)
        transferCard.addView(actions)
        // Queue UI is created before callbacks can refresh it.
        queueSummary = text("قائمة الانتظار", 13f, Color.WHITE, true).apply {
            gravity = Gravity.END
            setPadding(0, dp(12), 0, dp(6))
        }
        queueBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        transferCard.addView(queueSummary)
        queueStatsBox = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; weightSum = 4f; setPadding(0, dp(4), 0, dp(8)) }
        transferCard.addView(queueStatsBox)
        transferCard.addView(queueBox)
        home.addView(transferCard)

        val historyCard=outlinedCard()
        val historyHeader=row().apply{gravity=Gravity.CENTER_VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_RTL}
        historyHeader.addView(ImageView(this).apply{setImageDrawable(materialIconDrawable("history",Color.parseColor("#58A8FF"),21));layoutParams=LinearLayout.LayoutParams(dp(28),dp(28)).apply{marginEnd=dp(8)}})
        historyHeader.addView(text("آخر عمليات النقل",15f,Color.WHITE,true).apply{maxLines=1;layoutParams=LinearLayout.LayoutParams(0,-2,1f)})
        historyCard.addView(historyHeader)
        val historyActionRow=row().apply{layoutDirection=View.LAYOUT_DIRECTION_RTL;setPadding(0,dp(8),0,dp(2))}
        val historyAll=smallBtn("عرض الكل"){showHistory()}.apply{ textSize=11f; minHeight=dp(40); minimumHeight=dp(40) }
        historyActionRow.addView(historyAll,LinearLayout.LayoutParams(-1,dp(42)))
        historyCard.addView(historyActionRow)
        homeHistoryBox=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};historyCard.addView(homeHistoryBox!!)
        home.addView(historyCard)
        renderHomeHistory()
        renderQueue()
        // ===== الاتصال =====
        val conn = page()
        conn.addView(text("اتصال جديد", 19f, Color.WHITE, true))
        val connForm = card()
        connForm.addView(text("عنوان IP لجهاز PS4", 14f, gray, false))
        ipInput = input(prefs.getString("ip", "192.168.1.50") ?: "192.168.1.50")
        connForm.addView(ipInput)
        connForm.addView(text("منفذ FTP", 14f, gray, false))
        portInput = input(prefs.getString("port", "2121") ?: "2121")
        connForm.addView(portInput)
        connForm.addView(text("مسار الوجهة على PS4", 14f, gray, false))
        destInput = input(prefs.getString("dest", "/data/pkg") ?: "/data/pkg")
        connForm.addView(destInput)
        conn.addView(connForm)
        val resultCard = card()
        resultCard.addView(text("نتيجة الاتصال", 16f, Color.WHITE, true))
        connStatusText = text("لم يتم اختبار الاتصال بعد", 14f, gray, false)
        resultCard.addView(connStatusText)
        conn.addView(resultCard)
        val r3 = row()
        r3.addView(smallBtn("اختبار الاتصال") { testConnection() })
        r3.addView(smallBtn("بحث تلقائي عن PS4") { discover() })
        conn.addView(r3)
        val diagnostics = card()
        diagnostics.addView(text("أدوات فحص الاتصال", 16f, Color.WHITE, true))
        diagnostics.addView(text("ابحث عن منفذ FTP المفتوح على عنوان الجهاز، أو قِس زمن استجابة خادم FTP.", 12f, gray, false))
        val diagRow = row()
        diagRow.addView(smallBtn("اكتشاف منفذ FTP") { autoDetectFtpPort() })
        diagRow.addView(smallBtn("قياس الاستجابة") { measureFtpResponse() })
        diagnostics.addView(diagRow)
        conn.addView(diagnostics)
        val savedCard = card()
        savedCard.addView(text("🎮 الجهاز المحفوظ", 16f, Color.WHITE, true))
        savedCard.addView(text("يُحفظ عنوان IP والمنفذ ومسار الوجهة تلقائياً بعد كل عملية.", 13f, gray, false))
        conn.addView(savedCard)

        // ===== مدير الملفات: تصميم جديد مبني على المرجع المعتمد =====
        val files = page()
        val filesHeader = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(2), dp(3), dp(2), dp(9))
        }
        filesHeader.addView(text("مدير الملفات", 21f, Color.WHITE, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        val sourceTabs = row().apply {
            gravity = Gravity.CENTER
            background = rounded(Color.parseColor("#102542"), 13f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        phoneSourceTab = text("الهاتف", 12f, gray, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(39)
            setPadding(dp(13), 0, dp(13), 0)
            setOnClickListener {
                showingPhoneFiles = true
                phoneStorageRing?.visibility = View.VISIBLE
                phoneStorageSummary?.text = "جارٍ حساب مساحة الهاتف..."
                updateFloatingPasteButton()
                updateFileSourceTabs()
                pasteButton?.visibility = if (pendingPhoneCopyUri != null || pendingRemoteCopyPath != null) View.VISIBLE else View.GONE
                showPhoneFiles()
            }
        }
        ps4SourceTab = text("PS4", 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(39)
            setPadding(dp(13), 0, dp(13), 0)
            setOnClickListener {
                showingPhoneFiles = false
                phoneStorageRing?.visibility = View.GONE
                phoneStorageSummary?.text = "سعة PS4 غير متاحة عبر FTP"
                pasteButton?.visibility = View.GONE
                updateFloatingPasteButton()
                updateFileSourceTabs()
                showFiles()
            }
        }
        sourceTabs.addView(phoneSourceTab)
        sourceTabs.addView(ps4SourceTab)
        filesHeader.addView(sourceTabs)
        files.addView(filesHeader)

        val pathCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#102C55"), Color.parseColor("#081A33"))).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#285B96"))
            }
            setPadding(dp(13), dp(13), dp(13), dp(13))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        }
        val pathInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        pathInfo.addView(text("المسار الحالي", 11f, Color.parseColor("#9DB8D8"), false))
        pathText = text("PS4  ›  " + (if (currentPath == "/") "الرئيسية" else currentPath), 15f, Color.WHITE, true).apply {
            maxLines = 2
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
            setPadding(0, dp(5), 0, dp(5))
        }
        pathInfo.addView(pathText)
        phoneStorageSummary = text("سعة PS4 غير متاحة عبر FTP", 11f, Color.parseColor("#76C9FF"), true)
        pathInfo.addView(phoneStorageSummary)
        pathCard.addView(pathInfo)
        phoneStorageRing = object : View(this) {
            private val ringPaint = android.graphics.Paint(3).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = dp(5).toFloat()
                strokeCap = android.graphics.Paint.Cap.ROUND
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val cx = width / 2f
                val cy = height / 2f
                val radius = minOf(cx, cy) - dp(7)
                ringPaint.color = Color.parseColor("#263A5B")
                canvas.drawCircle(cx, cy, radius, ringPaint)
                val stat = try { android.os.StatFs(Environment.getDataDirectory().absolutePath) }
                    catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
                val total = stat?.totalBytes ?: 0L
                val free = stat?.availableBytes ?: 0L
                val percent = if (total > 0L) (total - free).coerceAtLeast(0L) * 100f / total else 0f
                ringPaint.color = Color.parseColor("#2788FF")
                canvas.drawArc(cx-radius, cy-radius, cx+radius, cy+radius, -90f, percent * 3.6f, false, ringPaint)
                ringPaint.style = android.graphics.Paint.Style.FILL
                ringPaint.color = Color.WHITE
                ringPaint.textAlign = android.graphics.Paint.Align.CENTER
                ringPaint.textSize = dp(12).toFloat()
                canvas.drawText(if (total > 0L) "${percent.toInt()}%" else "—", cx, cy + dp(4), ringPaint)
                ringPaint.style = android.graphics.Paint.Style.STROKE
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(dp(66), dp(66)).apply { marginStart = dp(12) } }
        pathCard.addView(phoneStorageRing)
        phoneStorageRing?.visibility = if (showingPhoneFiles) View.VISIBLE else View.GONE
        files.addView(pathCard)

        val actionCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.parseColor("#0B1B32"), 15f)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) }
        }
        val actionRow = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        fun fileAction(icon: String, label: String, primary: Boolean = false, action: () -> Unit): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = rounded(if (primary) Color.parseColor("#0759C8") else Color.parseColor("#102642"), 11f)
                layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f).apply { setMargins(dp(3), dp(2), dp(3), dp(2)) }
                setPadding(dp(3), dp(5), dp(3), dp(5))
                addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(materialIconDrawable(icon, if (primary) Color.WHITE else Color.parseColor("#B8D2F2"), 21))
                    layoutParams = LinearLayout.LayoutParams(dp(23), dp(23)).apply { bottomMargin = dp(3) }
                    contentDescription = tr(label)
                })
                addView(text(label, 10f, if (primary) Color.WHITE else Color.parseColor("#D7E6FA"), true).apply {
                    gravity = Gravity.CENTER
                    maxLines = 1
                })
                setOnClickListener { action() }
            }
        filesBackButton = Button(this).apply {
            text = "رجوع"; textSize = 10f; isAllCaps = false; setTextColor(Color.WHITE)
            background = rounded(Color.parseColor("#102642"), 11f)
            minimumWidth = 0; minimumHeight = 0; minHeight = 0
            layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f).apply { setMargins(dp(3), dp(2), dp(3), dp(2)) }
            visibility = View.GONE
            setOnClickListener { goUp() }
        }
        actionRow.addView(fileAction("upload", "رفع", true) { pickFiles() })
        actionRow.addView(fileAction("edit", "إعادة تسمية") {
            if (showingPhoneFiles) selectedPhoneEntry?.let { entry -> askName("الاسم الجديد") { renamePhoneFile(entry, it) } }
                ?: setStatus("حدد ملفاً من الهاتف أولاً.")
            else selectedRemoteFileName?.let { oldName -> askName("الاسم الجديد") { renameRemote(oldName, it) } }
                ?: setStatus("حدد ملفاً من PS4 أولاً.")
        })
        actionRow.addView(fileAction("trash", "حذف") {
            if (showingPhoneFiles) selectedPhoneEntry?.let { requestDeletePhoneFile(it) }
                ?: setStatus("حدد ملفاً من الهاتف أولاً.")
            else selectedRemoteFileName?.let { requestDeleteRemote(it) }
                ?: setStatus("حدد ملفاً من PS4 أولاً.")
        })
        actionRow.addView(fileAction("folder", "مجلد") {
            askName("اسم المجلد الجديد") { if (showingPhoneFiles) makePhoneFolder(it) else makeFolder(it) }
        })
        actionRow.addView(fileAction("settings", "الأدوات") { showFileManagerTools() })
        actionCard.addView(actionRow)

        val searchField = EditText(this).apply {
            hint = "ابحث عن ملف أو مجلد..."
            textSize = 13f
            maxLines = 1
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#829DBD"))
            background = rounded(Color.parseColor("#102642"), 11f)
            setPadding(dp(13), 0, dp(13), 0)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    searchTerm = s?.toString().orEmpty()
                    if (showingPhoneFiles) showPhoneFiles() else showFiles()
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        actionCard.addView(searchField, LinearLayout.LayoutParams(-1, dp(45)).apply {
            topMargin = dp(7)
        })
        pasteButton = Button(this).apply {
            text = "لصق في PS4"
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(Color.parseColor("#0759C8"), 11f)
            gravity = Gravity.CENTER
            minimumWidth = 0; minimumHeight = 0; minHeight = 0
            layoutParams = LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(7) }
            visibility = View.GONE
            setOnClickListener {
                when {
                    showingPhoneFiles && pendingRemoteCopyPath != null -> pasteRemoteCopy()
                    showingPhoneFiles && pendingPhoneCopyUri != null -> pastePhoneCopy()
                    !showingPhoneFiles && pendingPhoneCopyUri != null -> transferPhoneCopyToPs4()
                    !showingPhoneFiles && pendingRemoteCopyPath != null -> pasteRemoteCopy()
                }
            }
        }
        actionCard.addView(pasteButton)
        files.addView(actionCard)

        val filterHeader = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(2), dp(3), dp(2), dp(4))
        }
        phoneFilterTabs = row().apply {
            gravity = Gravity.CENTER
            background = rounded(Color.parseColor("#0E203A"), 12f)
            setPadding(dp(4), dp(3), dp(4), dp(3))
        }
        listOf("الكل" to "all", "المجلدات" to "folders", "ملفات PKG" to "pkg", "الأخرى" to "other").forEach { (label, key) ->
            val tab = text(label, 11f, if (phoneFilesFilter == key) Color.WHITE else Color.parseColor("#9CB4D2"), true).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, dp(39), 1f).apply { setMargins(dp(2), 0, dp(2), 0) }
                background = if (phoneFilesFilter == key) rounded(Color.parseColor("#0759C8"), 9f) else null
                setOnClickListener {
                    phoneFilesFilter = key
                    updatePhoneFilterTabs()
                    if (showingPhoneFiles) showPhoneFiles() else showFiles()
                }
            }
            phoneFilterTabs?.addView(tab)
        }
        filterHeader.addView(phoneFilterTabs, LinearLayout.LayoutParams(0, -2, 1f))
        fileViewModeButton = fileAction("apps", "العرض") {
            fileGridMode = !fileGridMode
            getSharedPreferences("ps4", MODE_PRIVATE).edit().putBoolean("file_grid_mode", fileGridMode).apply()
            if (showingPhoneFiles) showPhoneFiles() else showFiles()
        }.apply { layoutParams = LinearLayout.LayoutParams(dp(58), dp(45)).apply { marginStart = dp(6) } }
        filterHeader.addView(fileViewModeButton)
        filterHeader.addView(fileAction("list", "الترتيب") { chooseFileSort() }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(58), dp(45))
        })
        files.addView(filterHeader)

        filesFloatingBackButton = Button(this).apply {
            text = "↩ رجوع"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false; setTextColor(Color.WHITE)
            background = rounded(Color.parseColor("#0759C8"), 13f); elevation = dp(4).toFloat()
            minimumWidth = 0; minimumHeight = 0; minHeight = 0
            contentDescription = tr("الرجوع للمجلد السابق")
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(48))
            setOnClickListener { goUp() }
        }
        frame.addView(filesFloatingBackButton, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, dp(48), Gravity.BOTTOM or Gravity.END
        ).apply { setMargins(0, 0, dp(18), dp(18)) })
        filesFloatingBackButton.bringToFront()
        filesFloatingPasteButton = Button(this).apply {
            text = "📋 لصق"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false; setTextColor(Color.WHITE)
            background = rounded(Color.parseColor("#0759C8"), 13f); elevation = dp(4).toFloat()
            minimumWidth = 0; minimumHeight = 0; minHeight = 0
            contentDescription = tr("لصق الملف المنسوخ في PS4")
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(88), dp(48))
            setOnClickListener {
                if (!showingPhoneFiles && pendingPhoneCopyUri != null) transferPhoneCopyToPs4()
                else if (!showingPhoneFiles && pendingRemoteCopyPath != null) pasteRemoteCopy()
            }
        }
        filesFloatingPasteButton?.visibility = View.GONE
        filesBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(3), dp(2), dp(20))
            clipChildren = false
            clipToPadding = false
        }
        files.addView(filesBox)
        files.setPadding(dp(12), dp(7), dp(12), dp(88))

        fun settingAction(target: LinearLayout, label: String, action: () -> Unit) {
            val actionRow = row()
            actionRow.addView(smallBtn(label, action))
            target.addView(actionRow)
        }
        fun settingCard(): LinearLayout = card().apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            (layoutParams as? LinearLayout.LayoutParams)?.setMargins(0, 0, 0, dp(12))
        }

        // ===== Settings screen matching IMG-20261229-WA0003 =====
        val settings = page()
        val settingsHero = card().apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#123B79"), Color.parseColor("#071A38"))).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#3989F5"))
            }
            (layoutParams as? LinearLayout.LayoutParams)?.setMargins(0, 0, 0, dp(14))
        }
        val settingsHeroTop = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        settingsHeroTop.addView(ImageView(this).apply {
            setImageDrawable(materialIconDrawable("settings", Color.parseColor("#7DD3FC"), 30))
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(10) }
            contentDescription = tr("الإعدادات")
        })
        settingsHeroTop.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(text("الإعدادات", 22f, Color.WHITE, true).apply { gravity = Gravity.END })
            addView(text("تحكم في الاتصال والنقل والمظهر والتخزين", 12f,
                Color.parseColor("#C3D8F4"), false).apply { gravity = Gravity.END; setPadding(0, dp(4), 0, 0) })
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        settingsHero.addView(settingsHeroTop)
        settingsHero.addView(text("PS4 TRANSFER PRO  •  CONTROL CENTER", 10f,
            Color.parseColor("#7DD3FC"), true).apply {
            gravity = Gravity.START
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(0, dp(14), 0, 0)
            letterSpacing = 0.08f
        })
        settings.addView(settingsHero)
        fun settingCardNew(icon: String, title: String): LinearLayout {
            val c = settingCard().apply { setPadding(dp(16), dp(14), dp(16), dp(14)) }
            val h = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            h.addView(ImageView(this).apply {
                setImageDrawable(materialIconDrawable(icon, Color.parseColor("#58A8FF"), 22))
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(12) }
                contentDescription = tr(title)
            })
            h.addView(text(title, 15f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f); gravity = Gravity.END })
            c.addView(h); return c
        }
        fun settingCaptionNew(value: String) = text(value, 12f, Color.parseColor("#AFC4E4"), false).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, dp(5)); maxLines = 3 }
        fun settingButtonNew(label: String, action: () -> Unit) = Button(this).apply {
            text = label; textSize = 13f; isAllCaps = false; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); background = rounded(blue, 12f); minimumWidth = 0; minimumHeight = 0; minHeight = 0
            gravity = Gravity.CENTER; includeFontPadding = true
            setPadding(dp(10), dp(11), dp(10), dp(11)); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(4), dp(5), dp(4), dp(4)) }
            setOnClickListener { action() }
        }
        val updateCard = settingCardNew("download", "تحديث التطبيق")
        updateCard.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#102F70"), Color.parseColor("#071A39"))).apply { cornerRadius = dp(18).toFloat(); setStroke(dp(1), Color.parseColor("#347FEA")) }
        updateCard.addView(text("PS4 Transfer Pro", 17f, Color.WHITE, true).apply { gravity = Gravity.END; setPadding(0, dp(7), 0, 0) })
        updateCard.addView(settingCaptionNew("تحقق من وجود إصدار أحدث واحصل على سجل التغييرات."))
        val updateRow = row()
        updateRow.addView(settingButtonNew("تحديث الآن") {
            AppUpdateManager.checkForUpdate(this) { version, notes, apkUrl, sha256 ->
                runOnUiThread {
                    AlertDialog.Builder(this).setTitle("يتوفر تحديث جديد: " + version)
                        .setMessage(if (notes.isBlank()) "تحسينات وإصلاحات." else notes)
                        .setPositiveButton("تنزيل وتثبيت") { _, _ -> AppUpdateManager.downloadAndInstall(this, apkUrl, sha256) }
                        .setNegativeButton("لاحقاً", null).show()
                }
            }
        })
        updateRow.addView(settingButtonNew("ما الجديد") {
            AlertDialog.Builder(this).setTitle("PS4 Transfer Pro").setMessage("يتم فحص التحديثات من مصدر التطبيق عند الضغط على «تحديث الآن».")
                .setPositiveButton("إغلاق", null).show()
        })
        updateCard.addView(updateRow); settings.addView(updateCard)

        val connectionSettings = settingCardNew("lan", "اتصال PlayStation")
        connectionSettings.addView(settingCaptionNew("عنوان IP"))
        ipInput.hint = "192.168.1.15"
        ipInput.inputType = android.text.InputType.TYPE_CLASS_TEXT
        ipInput.textDirection = View.TEXT_DIRECTION_LTR
        ipInput.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        ipInput.setPadding(dp(12), dp(7), dp(12), dp(7))
        ipInput.layoutParams = LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(3) }
        (ipInput.parent as? ViewGroup)?.removeView(ipInput); connectionSettings.addView(ipInput)
        connectionSettings.addView(settingCaptionNew("منفذ FTP"))
        portInput.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        portInput.textDirection = View.TEXT_DIRECTION_LTR
        portInput.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        portInput.setPadding(dp(12), dp(7), dp(12), dp(7))
        portInput.layoutParams = LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(3) }
        (portInput.parent as? ViewGroup)?.removeView(portInput); connectionSettings.addView(portInput)
        val connectionRow = row()
        connectionRow.addView(settingButtonNew("حفظ") {
            try { ps4Ip(); ftpPort(); saveAll(); setConnectionStatus("تم حفظ عنوان IP والمنفذ.", true) }
            catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setConnectionStatus(e.message ?: "بيانات الاتصال غير صالحة.", false) }
        })
        connectionSettings.addView(connectionRow)
        connectionSettings.addView(Switch(this).apply {
            text = "الاتصال تلقائياً عند فتح التطبيق"; textSize = 13f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(4),dp(8),dp(4),dp(8)); minHeight = dp(52)
            isChecked = prefs.getBoolean("auto_connect", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("auto_connect", checked).apply()
                if (checked && prefs.getString("ip", "").orEmpty().isNotBlank()) { saveAll(); window.decorView.post { if (!isFinishing) testConnection() } }
            }
        })
        settings.addView(connectionSettings)

        val speedCard = settingCardNew("speed", "سرعة النقل")
        val speedValue = prefs.getInt("transfer_limit_mbps", 0).coerceIn(0, 50)
        fun speedLimitLabel(value: Int): String = if (value == 0) "الحد الأقصى: بدون حد" else "الحد الأقصى: \u2066${value} MB/s\u2069"
        val speedCaption = text(speedLimitLabel(speedValue), 13f, Color.WHITE, true).apply { gravity = Gravity.END; textDirection = View.TEXT_DIRECTION_FIRST_STRONG }
        speedCard.addView(speedCaption)
        speedCard.addView(SeekBar(this).apply {
            max = 50; progress = speedValue
            progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#1685FF"))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#67C8FF"))
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) { speedCaption.text = speedLimitLabel(value) }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val value = seekBar?.progress ?: 0
                    prefs.edit().putInt("transfer_limit_mbps", value).apply()
                    setStatus(if (value == 0) "تم حفظ سرعة النقل: بدون حد." else "تم حفظ الحد الأقصى: ${value} MB/s")
                }
            })
        })
        speedCard.addView(settingCaptionNew("0 = بدون حد، ومن 1 إلى 50 MB/s").apply { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.START })
        settings.addView(speedCard)

        val appearance = settingCardNew("palette", "المظهر")
        val themeRow = row()
        listOf("داكن" to "night", "فاتح" to "light", "تلقائي" to "auto").forEach { (label, value) ->
            val b = settingButtonNew(label) { prefs.edit().putString("theme", value).apply(); recreate() }
            val selected = (prefs.getString("theme", "night") ?: "night") == value
            b.background = rounded(if (selected) Color.parseColor("#075BD5") else surfaceAlt, 12f)
            b.setTextColor(if (selected) Color.WHITE else gray)
            b.alpha = if (selected) 1f else 0.82f
            themeRow.addView(b)
        }
        appearance.addView(themeRow); settings.addView(appearance)

        val notificationCard = settingCardNew("bell", "الإشعارات")
        notificationCard.addView(Switch(this).apply {
            text = "إشعارات النقل والتنبيهات"; textSize = 13f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(4),dp(8),dp(4),dp(8)); minHeight = dp(52)
            isChecked = prefs.getBoolean("notification_controls", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("notification_controls", checked).apply()
                setStatus(if (checked) "تم تفعيل أزرار التحكم في إشعار النقل." else "تم إيقاف أزرار التحكم في إشعار النقل.")
            }
        })
        settings.addView(notificationCard)

        val cacheCard = settingCardNew("folder", "التخزين المؤقت")
        fun cacheBytesNew(file: java.io.File?): Long {
            if (file == null || !file.exists()) return 0L
            return if (file.isFile) file.length() else (file.listFiles()?.sumOf { cacheBytesNew(it) } ?: 0L)
        }
        fun cacheUsageLabel(): String = "المستخدم: " + "\u2066" + fmt(cacheBytesNew(cacheDir) + cacheBytesNew(externalCacheDir)) + "\u2069"
        val cacheSize = text(cacheUsageLabel(), 12f, gray, false).apply { gravity = Gravity.END; textDirection = View.TEXT_DIRECTION_FIRST_STRONG }
        cacheCard.addView(cacheSize)
        val clearCacheRow = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; minimumHeight = dp(60); setPadding(dp(8),dp(7),dp(8),dp(7)) }
        clearCacheRow.addView(settingButtonNew("مسح الذاكرة المؤقتة") {
            try {
                val before = cacheBytesNew(cacheDir) + cacheBytesNew(externalCacheDir)
                cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                cacheSize.text = cacheUsageLabel()
                setStatus("تم مسح الذاكرة المؤقتة (" + fmt(before) + ").")
            } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); setStatus("تعذر مسح بعض ملفات الذاكرة المؤقتة.") }
        })
        cacheCard.addView(clearCacheRow); settings.addView(cacheCard)

        val about = settingCardNew("info", "حول التطبيق")
        val appVersion = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "غير معروف" } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); "غير معروف" }
        about.addView(text("PS4 Transfer Pro", 15f, Color.WHITE, true).apply { gravity = Gravity.END })
        about.addView(settingCaptionNew("الإصدار: $appVersion").apply { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.END })
        about.addView(settingCaptionNew("نقل وإدارة الملفات عبر FTP").apply { textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.END })
        val aboutRow = row().apply { gravity = Gravity.CENTER_VERTICAL }
        aboutRow.addView(settingButtonNew("حول التطبيق") {
            AlertDialog.Builder(this).setTitle("حول PS4 Transfer Pro")
                .setMessage("PS4 Transfer Pro\nالإصدار: $appVersion\nنقل الملفات وإدارة محتوى PS4 عبر FTP.")
                .setPositiveButton("إغلاق", null).show()
        }.apply { minHeight = dp(44); minimumHeight = dp(44); layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(4), dp(5), dp(4), dp(4)) } })
        aboutRow.addView(settingButtonNew("المساعدة") { showUsageGuide() }.apply { minHeight = dp(44); minimumHeight = dp(44); maxLines = 1; layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(4), dp(5), dp(4), dp(4)) } })
        val walletSupportButton = Button(this).apply {
            text = "ادعمنا"; textSize = 13f; isAllCaps = false
            setTextColor(Color.WHITE); background = rounded(blue, 12f)
            minimumWidth = 0; minimumHeight = 0; minHeight = 0
            includeFontPadding = true
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { openSupportWallet() }
        }
        aboutRow.addView(walletSupportButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(3), dp(5), dp(3), dp(2)) })
        about.addView(aboutRow); settings.addView(about)
        // ===== مكتبة تطبيقات PS4 =====
        val apps = page()
        val appsSearch = input("").apply {
            hint = tr("ابحث باسم التطبيق")
            setSingleLine(true)
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            includeFontPadding = true
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, dp(52))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    ps4AppsSearchTerm = s?.toString()?.trim().orEmpty()
                    renderPs4Apps()
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        val appsSearchRow = FrameLayout(this).apply { setPadding(dp(12), dp(2), dp(12), dp(2)); clipChildren = false; clipToPadding = false; layoutParams = LinearLayout.LayoutParams(-1, dp(60)) }
        appsSearch.layoutParams = FrameLayout.LayoutParams(-1, dp(52), Gravity.CENTER)
        appsSearch.setPadding(dp(18), dp(10), dp(18), dp(10))
        appsSearch.includeFontPadding = true
        appsSearch.textSize = 16f
        appsSearchRow.addView(appsSearch)
        apps.addView(appsSearchRow)
        apps.addView(smallBtn("تحديث القائمة") { renderPs4Apps(); refreshPs4AppCatalog(force = true) }.apply { textSize = 12f; minHeight = dp(40); minimumHeight = dp(40) }, LinearLayout.LayoutParams(-1, dp(44)).apply { setMargins(dp(12), dp(2), dp(12), dp(4)) })
        val categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            setPadding(dp(4), dp(3), dp(4), dp(5))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(58)
            )
        }
        ps4AppsCategoryBar = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        categoryScroll.addView(ps4AppsCategoryBar)
        apps.addView(categoryScroll)
        ps4AppsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4),dp(4),dp(4),dp(20)); clipChildren=false; clipToPadding=false }
        apps.addView(ps4AppsBox)
        // PS4 app catalogue is loaded lazily when its tab is opened.

        // ===== شريط القوائم تحت =====
        navContainer = FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor("#071329")); cornerRadii = floatArrayOf(dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),0f,0f,0f,0f); setStroke(dp(1),Color.parseColor("#1B3457")) }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(82))
        }
        val indicator = View(this).apply { visibility = View.GONE }
        navIndicator = indicator
        navContainer!!.addView(indicator, FrameLayout.LayoutParams(1, FrameLayout.LayoutParams.MATCH_PARENT))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(dp(5), dp(4), dp(5), dp(4))
        }
        navBtns = mutableListOf()
        val labels=listOf("الإعدادات","الملفات","التطبيقات","النقل")
        val icons=listOf("settings","folder","apps","upload")
        for(i in labels.indices){
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins(dp(3), dp(1), dp(3), dp(1))
                }
                setPadding(dp(2), dp(2), dp(2), dp(2))
                background = rounded(Color.TRANSPARENT, 16f)
            }
            val iconView = ImageView(this).apply {
                setImageDrawable(materialIconDrawable(icons[i], gray, 21))
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { bottomMargin = dp(3) }
                contentDescription = labels[i]
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val labelView = text(labels[i], 10.5f, gray, true).apply {
                gravity = Gravity.CENTER
                includeFontPadding = true
                maxLines = 1
                minHeight = dp(20)
                layoutParams = LinearLayout.LayoutParams(-1, dp(22))
            }
            item.addView(iconView)
            item.addView(labelView)
            val index = i
            item.setOnClickListener { showPage(navPageIndices[index]) }
            if (index == 3 && BuildConfig.DEBUG) item.setOnLongClickListener { ErrorLogManager.show(this); true }
            navBtns.add(labelView)
            nav.addView(item)
        }
        nav.elevation = 2f
        navContainer!!.addView(nav, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        navContainer!!.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            moveNavIndicator(selectedPageIndex, true)
        }
        root.addView(navContainer)

        window.statusBarColor = Color.parseColor("#050D20")
        window.navigationBarColor = Color.parseColor("#071329")
        setContentView(root)
        normalizeTextControls(root)
        CrashReporter.showPending(this)
        showPage(0)
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 501)
            } else {
                window.decorView.postDelayed({ showInitialPhoneAccessPrompt() }, 700L)
            }
            val filter = IntentFilter(TransferKeepAliveService.ACTION_COMMAND)
            ContextCompat.registerReceiver(
                this, transferCommandReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        root.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(0, insets.systemWindowInsetTop, 0, 0)
            navContainer?.setPadding(0, 0, 0, insets.systemWindowInsetBottom)
            insets
        }
        root.requestApplyInsets()
        showPage(0)
        // Catalogue refresh is manual; opening the app must not trigger a network reload.
        val splashLayer = FrameLayout(this).apply { setBackgroundColor(bg); alpha = 1f }
        val splashLogo = createBoxLogoView().apply { alpha = 0.32f; scaleX = 0.82f; scaleY = 0.82f }
        splashLayer.addView(splashLogo, FrameLayout.LayoutParams(230, 230, Gravity.CENTER))
        frame.addView(splashLayer, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        splashLogo.animate().alpha(0.58f).scaleX(1f).scaleY(1f).setDuration(1750L).start()
        splashLayer.animate().alpha(0f).setStartDelay(2050L).setDuration(450L).withEndAction {
            try { frame.removeView(splashLayer) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        }.start()
        renderQueue()
        AppUpdateManager.checkForUpdate(this) { version, notes, apkUrl, sha256 ->
            val message = buildString {
                append("الإصدار الجديد: ").append(version)
                append("\\n\\nالتعديلات الجديدة:")
                append("\\n")
                append(if (notes.isBlank()) "تحسينات عامة وإصلاحات للأخطاء." else notes)
                append("\\n\\nهل تريد تنزيل التحديث الآن؟")
            }
            AlertDialog.Builder(this)
                .setTitle("يتوفر تحديث جديد لـ PS4 Transfer Pro")
                .setMessage(message)
                .setPositiveButton("تحديث الآن") { _, _ -> AppUpdateManager.downloadAndInstall(this, apkUrl, sha256) }
                .setNegativeButton("لاحقاً", null)
                .show()
        }
        // Always discover the PS4 on the active LAN as soon as the home screen is ready.
        prefs.edit().putBoolean("auto_discover_ps4", true).apply()
        window.decorView.postDelayed({ if (!isFinishing && !discoveryRunning) discover() }, 250L)
    }

    private fun applyTheme(theme: String) {
        val resolved = if (theme == "auto") {
            val nightMode = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
            if (nightMode == android.content.res.Configuration.UI_MODE_NIGHT_YES) "night" else "light"
        } else theme
        when (resolved) {
            "light" -> {
                bg = Color.parseColor("#F1F5FB")
                cardColor = Color.WHITE
                blue = Color.parseColor("#1769D2")
                green = Color.parseColor("#13856D")
                amber = Color.parseColor("#A66A08")
                danger = Color.parseColor("#B52E3A")
                surfaceAlt = Color.parseColor("#E4EBF5")
                gray = Color.parseColor("#52647D")
            }
            "black" -> {
                bg = Color.parseColor("#080808"); cardColor = Color.parseColor("#191919")
                blue = Color.parseColor("#2F80ED"); green = Color.parseColor("#159D82")
                amber = Color.parseColor("#C58B2A"); danger = Color.parseColor("#C6535B")
                surfaceAlt = Color.parseColor("#242424"); gray = Color.parseColor("#D0D0D0")
            }
            else -> {
                bg = Color.parseColor("#050D20"); cardColor = Color.parseColor("#0A1931")
                blue = Color.parseColor("#2F80ED"); green = Color.parseColor("#16A085")
                amber = Color.parseColor("#D99A32"); danger = Color.parseColor("#C6535B")
                surfaceAlt = Color.parseColor("#142642"); gray = Color.parseColor("#C0D0E8")
            }
        }
    }

    private fun chooseTheme() {
        val labels = arrayOf("داكن", "فاتح", "تلقائي")
        val values = arrayOf("night", "light", "auto")
        val current = getSharedPreferences("ps4", MODE_PRIVATE).getString("theme", "night")
        val selected = values.indexOf(current).coerceAtLeast(0)
        AlertDialog.Builder(this).setTitle("المظهر")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                getSharedPreferences("ps4", MODE_PRIVATE).edit().putString("theme", values[which]).apply()
                dialog.dismiss(); recreate()
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun chooseRetryLimit() {
        val values = intArrayOf(1, 2, 3, 5, 8)
        val labels = values.map { "$it" }.toTypedArray()
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val selected = values.indexOf(prefs.getInt("retry_limit", 3)).coerceAtLeast(0)
        AlertDialog.Builder(this).setTitle(tr("عدد محاولات إعادة النقل"))
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                prefs.edit().putInt("retry_limit", values[which]).apply()
                dialog.dismiss()
                setStatus("تم حفظ عدد محاولات إعادة النقل: " + values[which])
            }.setNegativeButton(tr("إلغاء"), null).show()
    }

    private fun chooseBatteryThreshold() {
        val values = intArrayOf(5, 10, 15, 20, 25, 30)
        val labels = values.map { "$it%" }.toTypedArray()
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val selected = values.indexOf(prefs.getInt("battery_threshold", 15)).coerceAtLeast(0)
        AlertDialog.Builder(this).setTitle(tr("حد تنبيه البطارية"))
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                prefs.edit().putInt("battery_threshold", values[which]).apply()
                dialog.dismiss()
                setStatus("تم حفظ حد تنبيه البطارية: " + values[which] + "%")
            }.setNegativeButton(tr("إلغاء"), null).show()
    }

    private fun appLanguage(): String {
        val saved = getSharedPreferences("ps4", MODE_PRIVATE).getString("language", "ar") ?: "ar"
        if (saved != "system") return saved
        val systemLanguage = Locale.getDefault().language.lowercase(Locale.ROOT)
        return if (systemLanguage in setOf("ar", "en", "es")) systemLanguage else "ar"
    }

    private fun chooseLanguage() {
        val labels = arrayOf("تلقائي حسب لغة الهاتف", "العربية", "English", "Español")
        val values = arrayOf("system", "ar", "en", "es")
        val current = getSharedPreferences("ps4", MODE_PRIVATE).getString("language", "system")
        val selected = values.indexOf(current).coerceAtLeast(0)
        showDarkDialog(AlertDialog.Builder(this).setTitle(tr("لغة التطبيق"))
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                getSharedPreferences("ps4", MODE_PRIVATE).edit().putString("language", values[which]).apply()
                dialog.dismiss()
                recreate()
            }.setNegativeButton("إلغاء", null))
    }

    private fun tr(value: String): String {
        val language = appLanguage()
        if (language == "ar") return value
        val connectionPrefixes = listOf(
            "✓ الاتصال ناجح" to "✓ Connection successful",
            "✕ فشل الاتصال:" to "✕ Connection failed:",
            "تم العثور على خادم FTP في الجهاز:" to "FTP server found at:",
            "لم يتم العثور على PS4." to "PS4 not found.",
            "تعذر البحث عن PS4:" to "Could not find PS4:",
            "جارٍ اختبار الاتصال..." to "Testing connection...",
            "جارٍ تحديد شبكة Wi-Fi والبحث عن جهاز PS4..." to "Searching the Wi-Fi network for PS4...",
            "أدخل رقم منفذ صالحاً قبل البحث." to "Enter a valid FTP port before searching.",
            "جارٍ فحص منافذ FTP الشائعة على " to "Scanning common FTP ports on ",
            "تم العثور على خدمة FTP على المنفذ " to "FTP service found on port ",
            "جارٍ قياس زمن استجابة خادم FTP..." to "Measuring FTP server response time...",
            "الخادم يستجيب • زمن الاتصال وأمر PWD: " to "Server responded • connection and PWD time: ",
            "فشل قياس الاستجابة:" to "Response measurement failed:"
        )
        val connectionMatch = connectionPrefixes.firstOrNull { value.startsWith(it.first) }
        if (connectionMatch != null) return connectionMatch.second + value.removePrefix(connectionMatch.first)
        val translations = mapOf(
            "الرئيسية" to "Home", "الاتصال" to "Connection", "الملفات" to "Files", "الإعدادات" to "Settings",
            "🏠\nالرئيسية" to "🏠\nHome", "🔌\nالاتصال" to "🔌\nConnection", "📁\nالملفات" to "📁\nFiles", "⚙\nالإعدادات" to "⚙\nSettings",
            "مركز النقل" to "Transfer Center", "الحالة: جاهز" to "Status: Ready",
            "＋ اختيار ملفات" to "＋ Select files", "↑ رفع إلى PS4" to "↑ Upload to PS4",
            "اختيار الملفات" to "Choose files", "بدء النقل" to "Start transfer", "تثبيت مباشر" to "Direct install",
            "الاتصال تلقائياً بجهاز PS4 عند فتح التطبيق" to "Connect to PS4 automatically on app launch",
            "إعادة محاولة الملفات المتعثرة تلقائياً" to "Automatically retry failed transfers",
            "تنبيه عند انخفاض البطارية إلى 15%" to "Warn when battery drops to 15%",
            "أزرار التحكم في إشعار النقل" to "Show controls in transfer notification",
            "إعدادات النقل والاتصال" to "Transfer and connection settings",
"إبقاء الشاشة مضاءة أثناء استخدام التطبيق" to "Keep screen awake while using the app",
            "إلغاء وإزالة من القائمة" to "Cancel and remove from queue",
            "إلغاء الملف من قائمة النقل" to "Cancel file from transfer queue",
            "إلغاء الملف" to "Cancel file",
            "ملف PKG" to "PKG file",
            "↑ بدء النقل" to "↑ Start transfer", "تثبيت مباشر من ملف" to "Install directly from file",
            "▦ مدير الملفات" to "▦ File manager", "⌁ الاتصال" to "⌁ Connection",
            "الملفات المختارة" to "Selected files", "لم تختر ملفات بعد. اضغط «اختيار ملفات» للبدء." to "No files selected. Tap Select files to begin.",
            "اتصال جديد" to "New connection", "عنوان IP لجهاز PS4" to "PS4 IP address",
            "منفذ FTP" to "FTP port", "مسار الوجهة على PS4" to "PS4 destination path",
            "نتيجة الاتصال" to "Connection result", "لم يتم اختبار الاتصال بعد" to "Connection has not been tested yet",
            "اختبار الاتصال" to "Test connection", "البحث عن PS4" to "Find PS4",
            "🎮 الجهاز المحفوظ" to "🎮 Saved device",
            "يُحفظ عنوان IP والمنفذ ومسار الوجهة تلقائياً بعد كل عملية." to "IP address, port and destination are saved automatically.",
            "مدير الملفات" to "File manager", "🔄 عرض الملفات" to "🔄 Refresh files",
            "⬆ المجلد الأعلى" to "⬆ Parent folder", "↑ الرجوع إلى المجلد السابق" to "↑ Go to parent folder",
            "＋ مجلد جديد" to "＋ New folder", "⌕ بحث" to "⌕ Search", "المجلد الرئيسي" to "Root folder", "إلغاء البحث" to "Clear search",
            "اضغط «عرض الملفات» لعرض محتويات المجلد هنا." to "Tap Refresh files to view this folder.",
            "الإعدادات والميزات" to "Settings and features", "إعدادات الشاشة" to "Screen settings",
            "إبقاء الشاشة مضاءة أثناء استخدام التطبيق" to "Keep screen on while using the app",
            "عند تفعيل هذا الخيار، تبقى الشاشة مضاءة ولا تنطفئ تلقائياً أثناء استخدام التطبيق." to "When enabled, the screen stays on while you use the app.",
            "المظهر واللغة" to "Appearance and language", "🎨 تغيير سمة التطبيق" to "🎨 Change app theme",
            "🌐 اللغة / Language" to "🌐 Language", "ℹ عن التطبيق" to "ℹ About",
            "📜 سجل النقل" to "📜 Transfer history", "سمة التطبيق" to "App theme", "لغة التطبيق" to "App language",
            "إلغاء" to "Cancel", "موافق" to "OK", "تنزيل" to "Download", "إعادة تسمية" to "Rename", "حذف" to "Delete",
            "مجلد • اضغط لفتحه" to "Folder • tap to open", "المجلد فارغ" to "Folder is empty", "لا توجد نتائج للبحث" to "No search results",
            "اضغط على المجلد لفتحه، أو اضغط مطولاً على الملف لحذفه." to "Tap a folder to open it, or long-press a file to delete it.",
            "اسم المجلد الجديد" to "New folder name", "ابحث عن ملف أو مجلد" to "Search for a file or folder",
            "ترتيب: الاسم" to "Sort: name", "ترتيب: الحجم" to "Sort: size", "الحجم" to "Size", "الاسم" to "Name",
            "مسح السجل" to "Clear history", "إغلاق" to "Close", "لا توجد عمليات مسجلة بعد" to "No operations recorded yet",
            "سجل عمليات النقل" to "Transfer history", "اسم الملف غير صالح" to "Invalid file name",
            "لم يتم العثور على شبكة محلية. تأكد من اتصال الهاتف بشبكة Wi-Fi." to "No local network found. Connect the phone to Wi-Fi.",
            "تعذر الوصول إلى معلومات الشبكة." to "Could not read network information.",
            "تعذر الوصول إلى خادم FTP" to "Could not reach the FTP server",
            "يرجى اختيار ملف واحد على الأقل قبل بدء الرفع." to "Select at least one file before uploading.",
            "تم إنشاء المجلد:" to "Folder created:", "فشل إنشاء المجلد:" to "Could not create folder:",
            "فشل الحذف:" to "Delete failed:", "تم الحذف:" to "Deleted:",
            "فشل التنزيل:" to "Download failed:", "تم تنزيل" to "Downloaded",
            "جارٍ رفع:" to "Uploading:", "جارٍ تنزيل" to "Downloading",
            "تعذر بدء التنزيل:" to "Could not start download:",
            "المجلد الرئيسي" to "Root folder"
        )
        val extraTranslations = mapOf(
            "قائمة النقل" to "Transfer queue",
            "لا توجد ملفات في قائمة النقل" to "No files in the transfer queue",
            "＋ اختيار ملفات" to "＋ Add files",
            "↑ بدء النقل" to "↑ Start transfer",
            "إيقاف مؤقت" to "Pause",
            "استئناف النقل" to "Resume transfer",
            "إدارة القائمة" to "Manage queue",
            "إعادة محاولة الملفات الفاشلة" to "Retry failed files",
            "حذف الملفات المكتملة" to "Remove completed files",
            "مسح المهام غير النشطة" to "Clear inactive tasks",
            "إغلاق" to "Close",
            "جارٍ النقل" to "Transferring",
            "في الانتظار" to "Queued",
            "فشل" to "Failed",
            "لا توجد مهام نشطة. أضف ملفات PKG للبدء." to "No active tasks. Add PKG files to begin.",
            "متوسط " to "Avg. ",
            "الوقت المتبقي: " to "Time remaining: ",
            "جارٍ حساب الوقت..." to "Calculating time...",
            "0 ثانية" to "0 seconds",
            "التاريخ غير متاح" to "Date unavailable",
            "☰ قائمة" to "☰ List",
            "▦ مربعات" to "▦ Grid",
            "🔗 رابط" to "🔗 URL",
            "إلغاء التنزيل" to "Cancel download",
            "تنزيل ملف من رابط" to "Download from URL",
            "أدخل رابط تنزيل مباشر يبدأ بـ http أو https." to "Enter a direct HTTP or HTTPS download URL.",
            "التالي" to "Next",
            "الرابط غير صالح. استخدم رابط HTTP أو HTTPS مباشر." to "Invalid URL. Use a direct HTTP or HTTPS link.",
            "يوجد تنزيل من رابط قيد التنفيذ بالفعل." to "A URL download is already running.",
            "بدأ تنزيل الرابط:" to "Started URL download:",
            "الخادم لا يدعم الاستئناف الجزئي؛ سيُعاد التنزيل من البداية." to "This server does not support ranged resume; the download will restart.",
            "انقطع الاتصال قبل اكتمال تنزيل الملف." to "Connection ended before the file was fully downloaded.",
            "تعذر فتح الملف الذي اخترته للكتابة." to "Could not open the selected file for writing.",
            "التنزيل متوقف مؤقتاً عند " to "Download paused at ",
            ". اضغط استئناف للمتابعة." to ". Press Resume to continue.",
            "تم إلغاء تنزيل الرابط وحذف الملف الجزئي إن سمح مزود الملفات بذلك." to "URL download cancelled. The partial file was deleted if the storage provider allowed it.",
            "اكتمل تنزيل " to "Downloaded ",
            "فشل تنزيل الرابط:" to "URL download failed:",
            "تم إيقاف تنزيل الرابط مؤقتاً." to "URL download paused.",
            "جارٍ استئناف تنزيل الرابط..." to "Resuming URL download...",
            "تنزيل إلى الهاتف" to "Download to phone",
            "نسخ داخل PS4" to "Copy inside PS4",
            "فتح المجلد" to "Open folder",
            "حذف المجلد" to "Delete folder",
            "البحث في المجلد الحالي" to "Search this folder",
            "مسح البحث" to "Clear search",
            "📱 الهاتف" to "📱 Phone",
            "اختيار مجلد" to "Choose folder",
            "اختر تبويب الهاتف أو PS4 لعرض الملفات." to "Choose Phone or PS4 to browse files.",
            "اختر مجلد الهاتف لعرض ملفاته ومجلداته هنا." to "Choose a phone folder to browse its files and folders.",
            "اختر مجلداً من الهاتف للبدء." to "Choose a folder on the phone to begin.",
            "أنت في المجلد الرئيسي للهاتف." to "You are at the phone folder root.",
            "جارٍ قراءة ملفات الهاتف..." to "Reading phone files...",
            " عنصر من الهاتف." to " items from phone.",
            "فشل قراءة ملفات الهاتف:" to "Could not read phone files:",
            "إرسال إلى PS4" to "Send to PS4",
            "نسخ داخل الهاتف" to "Copy in phone",
            "حساب MD5" to "Calculate MD5",
            "تم نسخ الملف إلى حافظة الهاتف. انتقل إلى المجلد المطلوب ثم اضغط لصق." to "File copied to phone clipboard. Open the destination folder and tap Paste.",
            "لا يوجد ملف منسوخ داخل الهاتف." to "No phone file is copied.",
            "تم نسخ الملف داخل الهاتف • " to "Copied inside phone • ",
            "فشل نسخ الملف داخل الهاتف:" to "Phone copy failed:",
            "تم حذف " to "Deleted ",
            " من الهاتف." to " from phone.",
            "فشل حذف العنصر:" to "Could not delete item:",
            "تعذر حساب MD5:" to "Could not calculate MD5:",
            "تعذر قراءة مسار مجلد الهاتف. اختر المجلد مرة أخرى." to "Could not read the phone folder path. Select the folder again.",
            "تم إنشاء المجلد: " to "Created folder: ",
            "فشل إنشاء المجلد:" to "Could not create folder:",
            "اسم الملف غير صالح." to "Invalid file name.",
            "نسخة من " to "Copy of ",
            "اضغط على المجلد لفتحه، أو اضغط مطولاً على الملف لعرض خياراته." to "Tap a folder to open it, or long-press a file for its actions.",
            "اضغط «تحديث» لعرض محتويات المجلد هنا." to "Tap Refresh to view this folder.",
            "تم إيقاف قائمة النقل مؤقتاً." to "Transfer queue paused.",
            "تم إيقاف التثبيت المباشر مؤقتاً." to "Direct installation paused.",
            "تم استئناف التثبيت المباشر." to "Direct installation resumed.",
            "تم إيقاف النقل مؤقتاً من الإشعار." to "Transfer paused from notification.",
            "تم استئناف النقل من الإشعار." to "Transfer resumed from notification.",
            "تم إلغاء الملف وإزالته من قائمة النقل فقط." to "File cancelled and removed from the transfer queue only.",
            "تم إلغاء النقل من الإشعار." to "Transfer cancelled from notification.",
            "تم إيقاف النقل مؤقتاً من الإشعار." to "Transfer paused from notification.",
            "تم استئناف النقل من الإشعار." to "Transfer resumed from notification.",
            "تم إيقاف التثبيت المباشر مؤقتاً." to "Direct installation paused.",
            "تم استئناف التثبيت المباشر." to "Direct installation resumed.",
            "تم إلغاء الملف وإزالته من قائمة النقل فقط." to "File cancelled and removed from the transfer queue only.",
            "تم إيقاف التثبيت المباشر مؤقتاً." to "Direct installation paused.",
            "تم استئناف التثبيت المباشر." to "Direct installation resumed.",
            "تم إلغاء الملف وإزالته من قائمة النقل فقط." to "File cancelled and removed from the transfer queue only.",
            "تمت متابعة قائمة النقل." to "Transfer resumed.",
            "البيانات المنقولة:" to "Data transferred:",
            "عمليات ناجحة:" to "Successful:" ,
            "فاشلة:" to "Failed:",
            "مركز النقل" to "Transfer center",
            "الحالة: جاهز" to "Status: Ready",
            "قائمة النقل" to "Transfer queue",
            "لا توجد ملفات في قائمة النقل" to "No files in the transfer queue",
            "اتصال جديد" to "New connection",
            "عنوان IP لجهاز PS4" to "PS4 IP address",
            "مسار الوجهة على PS4" to "PS4 destination path",
            "نتيجة الاتصال" to "Connection result",
            "لم يتم اختبار الاتصال بعد" to "Connection has not been tested yet",
            "أدوات فحص الاتصال" to "Connection diagnostics",
            "ابحث عن منفذ FTP المفتوح على عنوان الجهاز، أو قِس زمن استجابة خادم FTP." to "Find an open FTP port on the console or measure the FTP server response time.",
            "اكتشاف منفذ FTP" to "Detect FTP port",
            "قياس الاستجابة" to "Measure response",
            "🎮 الجهاز المحفوظ" to "🎮 Saved console",
            "يُحفظ عنوان IP والمنفذ ومسار الوجهة تلقائياً بعد كل عملية." to "The IP address, port and destination path are saved automatically.",
            "قائمة انتظار النقل" to "Transfer queue",
            "إدارة قائمة النقل" to "Manage transfer queue",
            "إعادة محاولة الملفات الفاشلة" to "Retry failed files",
            "حذف الملفات المكتملة" to "Remove completed files",
            "مسح المهام غير النشطة" to "Clear inactive tasks",
            "جارٍ النقل" to "Transferring",
            "في الانتظار" to "Queued",
            "لا توجد مهام نشطة. أضف ملفات PKG للبدء." to "No active tasks. Add PKG files to begin.",
            "الملفات المختارة" to "Selected files",
            "لا توجد مهام ضمن هذا التصنيف." to "No tasks in this category.",
            "تم إيقاف قائمة النقل مؤقتاً." to "Transfer queue paused.",
            "تمت متابعة قائمة النقل." to "Transfer resumed.",
            "تمت إضافة " to "Added ",
            " ملف إلى قائمة الانتظار." to " file(s) to the queue.",
            "جارٍ تنزيل " to "Downloading ",
            " بنجاح • " to " successfully • ",
            "جارٍ جلب قائمة الملفات..." to "Loading file list...",
            "تم جلب " to "Loaded ",
            " عنصر" to " item(s)",
            "فشل جلب القائمة:" to "Could not load file list:",
            "تم إنشاء المجلد:" to "Created folder:",
            "فشل إنشاء المجلد:" to "Could not create folder:",
            "فشل الحذف:" to "Delete failed:",
            "تم الحذف:" to "Deleted:",
            "فشل التنزيل:" to "Download failed:",
            "تعذر بدء التنزيل:" to "Could not start download:",
            "الحجم: " to "Size: ",
            "المسار: " to "Path: ",
            "المجلد فارغ" to "Folder is empty",
            "لا توجد نتائج للبحث" to "No search results",
            "إدارة قائمة النقل" to "Manage transfer queue",
            "سجل عمليات النقل" to "Transfer history",
            "الكل" to "All",
            "رفع" to "Upload",
            "تنزيل" to "Download",
            "مسح قائمة النقل" to "Clear transfer queue",
            "سيتم حذف المهام غير النشطة من القائمة. المهمة الجاري نقلها لن تُحذف." to "Inactive tasks will be removed. The active transfer will not be deleted.",
            "تم تنظيف قائمة النقل." to "Transfer queue cleaned.",
            "تم حذف المهام المكتملة من القائمة." to "Completed tasks removed from the queue.",
            "هل تريد مسح سجل العمليات بالكامل؟" to "Do you want to clear the entire operation history?",
            "لا توجد عمليات ضمن هذا التصنيف" to "No operations in this category",
            "تم مسح سجل النقل" to "Transfer history cleared",
            "فشل قياس الاستجابة:" to "Response test failed:",
            "الخادم يستجيب • زمن الاتصال وأمر PWD: " to "Server responded • connection and PWD time: ",
            "تم العثور على خدمة FTP على المنفذ " to "FTP service found on port ",
            "لم يُعثر على FTP في المنافذ الشائعة. أدخل المنفذ يدوياً وتأكد من تشغيل الخادم." to "No FTP service found on common ports. Enter the port manually and make sure the server is running.",
            "جارٍ فحص منافذ FTP الشائعة على " to "Scanning common FTP ports on ",
            "تنبيه: بطارية الهاتف منخفضة (" to "Warning: phone battery is low (",
            "فشل نقل " to "Transfer failed for ",
            "اكتمل نقل الملفات الموجودة في القائمة." to "All queued files have been transferred.",
            "انتهى النقل مع " to "Transfer finished with ",
            " ملفات فاشلة." to " failed file(s).",
            "توقف مركز النقل:" to "Transfer center stopped:",
            "تعذر تشغيل خدمة النقل في الخلفية:" to "Could not start the background transfer service:",
            "توجد ملفات فاشلة. استخدم «إعادة محاولة الفاشل» لبدء نقلها مجدداً." to "Some files failed. Use Retry failed files to try again.",
            "لا توجد ملفات جاهزة للنقل." to "No files are ready to transfer.",
            "تم تجاهل ملف فارغ أو تعذر معرفة حجمه:" to "Skipped an empty file or a file with unknown size:",
            "تم تجاهل ملف لا يمكن قراءته حالياً:" to "Skipped a file that cannot currently be read:",
            "تم العثور على خادم FTP في الجهاز:" to "FTP server found at:",
            "لم يتم العثور على PS4. تأكد من تشغيل خادم FTP على الجهاز، واتصال الهاتف وPS4 بالشبكة نفسها، وصحة المنفذ." to "PS4 was not found. Make sure FTP is running, both devices use the same network, and the port is correct.",
            "جارٍ تحديد شبكة Wi-Fi والبحث عن جهاز PS4..." to "Scanning the Wi-Fi network for PS4...",
            "البحث عن PS4 جارٍ بالفعل." to "PS4 search is already running.",
            "جارٍ اختبار الاتصال..." to "Testing connection...",
            "✓ الاتصال ناجح • " to "✓ Connected • ",
            "✕ فشل الاتصال: " to "✕ Connection failed: "
        )
        if (language == "es") {
            val spanish = mapOf(
                "الرئيسية" to "Inicio", "الاتصال" to "Conexión", "الملفات" to "Archivos", "الإعدادات" to "Ajustes",
                "مركز النقل" to "Centro de transferencias", "الحالة: جاهز" to "Estado: listo",
                "＋ اختيار ملفات" to "＋ Elegir archivos", "↑ رفع إلى PS4" to "↑ Enviar a PS4",
                "اختيار الملفات" to "Elegir archivos", "بدء النقل" to "Iniciar transferencia", "تثبيت مباشر" to "Instalación directa",
                "إلغاء" to "Cancelar", "موافق" to "Aceptar", "تنزيل" to "Descargar", "إعادة تسمية" to "Renombrar",
                "حذف" to "Eliminar", "المجلد فارغ" to "La carpeta está vacía", "لا توجد نتائج للبحث" to "No hay resultados",
                "ابحث باسم التطبيق" to "Buscar aplicaciones", "الكل" to "Todo", "أدوات" to "Herramientas",
                "متاجر" to "Tiendas", "مشغلات" to "Reproductores", "إعدادات" to "Ajustes", "أخرى" to "Otros",
                "تثبيت" to "Instalar", "الحجم" to "Tamaño", "الاسم" to "Nombre",
                "لغة التطبيق" to "Idioma de la aplicación", "تلقائي حسب لغة الهاتف" to "Automático según el idioma del teléfono",
                "فتح دليل الاستخدام" to "Abrir guía de uso", "📘 طريقة الاستخدام" to "📘 Guía de uso",
                "💙 ادعمنا" to "💙 Apóyanos",
                "إغلاق" to "Cerrar", "رجوع" to "Atrás",
                "نسخ" to "Copiar", "لصق" to "Pegar", "إيقاف مؤقت" to "Pausar", "استئناف" to "Reanudar",
                "إلغاء النقل" to "Cancelar transferencia", "الوقت المتبقي: " to "Tiempo restante: ",
                "جارٍ حساب الوقت..." to "Calculando tiempo...", "لا توجد تطبيقات" to "No hay aplicaciones",
                "لا توجد نتائج مطابقة" to "No hay resultados coincidentes", "حجم غير معروف" to "Tamaño no disponible"
            )
            return spanish[value] ?: translations[value] ?: extraTranslations[value] ?: value
        }
        return translations[value] ?: extraTranslations[value] ?: value
    }

    private fun actionTile(symbol: String, label: String, color: Int, action: () -> Unit): View {
        val tile = LinearLayout(this)
        tile.orientation = LinearLayout.VERTICAL
        tile.gravity = Gravity.CENTER
        tile.background = rounded(cardColor, 18f)
        // Preserve the tile appearance while giving Arabic captions enough
        // measured height for two complete lines, including descenders.
        tile.clipChildren = false
        tile.clipToPadding = false
        tile.setPadding(6, 8, 6, 8)
        val icon = text(symbol, 30f, color, true)
        icon.gravity = Gravity.CENTER
        icon.includeFontPadding = true
        icon.minHeight = 64
        icon.setPadding(0, 8, 0, 12)
        icon.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        tile.addView(icon)
        val caption = text(label, 13f, Color.WHITE, true)
        caption.gravity = Gravity.CENTER
        caption.maxLines = 2
        caption.minLines = 2
        caption.includeFontPadding = true
        caption.setLineSpacing(4f, 1.15f)
        caption.setPadding(4, 2, 4, 4)
        caption.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 60
        )
        tile.addView(caption)
        val lp = LinearLayout.LayoutParams(0, 164, 1f)
        lp.setMargins(5, 5, 5, 5)
        tile.layoutParams = lp
        tile.isClickable = true
        tile.isFocusable = true
        tile.setOnClickListener { action() }
        return tile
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
        s.isChecked = prefs.getBoolean(key, key == "auto_connect" || key == "auto_discover_ps4" || key == "auto_retry" || key == "battery_alert" || key == "notification_controls" || key == "confirm_delete" || key == "confirm_clear_queue" || key == "max_speed" || key == "history_enabled")
        if (key == "awake" && s.isChecked) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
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


    private fun showDarkDialog(builder: AlertDialog.Builder): AlertDialog {
        val dialog = builder.create()
        dialog.show()
        dialog.window?.setBackgroundDrawable(rounded(cardColor, 22f))
        listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL).forEach {
            dialog.getButton(it)?.setTextColor(Color.parseColor("#72AFFF"))
        }
        return dialog
    }

    private fun showModernChoiceDialog(
        title: String,
        subtitle: String? = null,
        choices: List<Pair<String, String>>,
        onChoice: (Int) -> Unit
    ) {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 8, 18, 8) }
        if (!subtitle.isNullOrBlank()) content.addView(text(subtitle, 12f, gray, false).apply { setPadding(2, 0, 2, 12) })
        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(ScrollView(this).apply { addView(content) })
            .setNegativeButton("إغلاق", null)
            .create()
        choices.forEachIndexed { index, choice ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(surfaceAlt, 15f)
                setPadding(16, 13, 16, 13)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 5, 0, 5) }
                addView(text(choice.first, 14f, Color.WHITE, true))
                if (choice.second.isNotBlank()) addView(text(choice.second, 11f, gray, false).apply { setPadding(0, 4, 0, 0) })
                isClickable = true
                isFocusable = true
                setOnClickListener { dialog.dismiss(); onChoice(index) }
            }
            content.addView(item)
        }
        dialog.show()
        dialog.window?.setBackgroundDrawable(rounded(cardColor, 22f))
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#72AFFF"))
    }

    private fun updateFileSourceTabs() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) updateFileSourceTabs() }
            return
        }
        if (!::phoneSourceTab.isInitialized || !::ps4SourceTab.isInitialized) return
        val phoneSelected = showingPhoneFiles
        phoneSourceTab.setTextColor(if (phoneSelected) Color.WHITE else gray)
        ps4SourceTab.setTextColor(if (!phoneSelected) Color.WHITE else gray)
        phoneSourceTab.paintFlags = phoneSourceTab.paintFlags and Paint.UNDERLINE_TEXT_FLAG.inv()
        ps4SourceTab.paintFlags = ps4SourceTab.paintFlags and Paint.UNDERLINE_TEXT_FLAG.inv()
        phoneSourceTab.background = rounded(if (phoneSelected) Color.parseColor("#075BD5") else surfaceAlt, 12f)
        ps4SourceTab.background = rounded(if (!phoneSelected) Color.parseColor("#075BD5") else surfaceAlt, 12f)
    }

    private fun loadPs4Apps(): MutableList<Ps4AppEntry> {
        val raw = getSharedPreferences("ps4", MODE_PRIVATE).getString("ps4_app_library", "[]") ?: "[]"
        val result = mutableListOf<Ps4AppEntry>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                result.add(Ps4AppEntry(o.optString("id"), o.optString("name"), o.optString("description"),
                    o.optString("category", "أخرى"), o.optString("version", "غير محدد"),
                    o.optLong("size", 0L), o.optString("uri"), o.optString("url"), o.optLong("updatedAt", 0L)))
            }
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        if (result.removeAll { it.id == "chordwave" }) savePs4Apps(result)
        val builtInApps = listOf(
            Ps4AppEntry("apollo", "Apollo Save Tool", "إدارة وحفظ ونسخ واستعادة ملفات حفظ الألعاب. المصدر الرسمي: bucanero/apollo-ps4.", "أدوات", "v2.5.0", 23330816L, "", "https://github.com/bucanero/apollo-ps4/releases/latest/download/IV0000-APOL00004_00-APOLLO0000000PS4.pkg"),
            Ps4AppEntry("sspi", "SSPI Package Installer", "مدير حزم homebrew مع تنزيلات قابلة للاستئناف. يتطلب PS4 مفعلاً لتشغيل homebrew.", "متاجر", "v5.11.7", 157351936L, "", "https://github.com/Xyhlo/SSPI/releases/latest/download/sspi5.11.7.pkg"),
            Ps4AppEntry("orbiskit", "OrbisKit", "مدير ملفات وخدمات ونسخ احتياطي وخادم ويب على PS4.", "أدوات", "v1.04", 6619136L, "", "https://github.com/hiya1985/OrbisKit/releases/latest/download/OrbisKit-v1.04.pkg"),
            Ps4AppEntry("ps4hub", "PS4Hub", "لوحة تحكم وملفات NTFS ومدير ألعاب وتثبيت PKG وكتالوج Homebrew. تم التحقق منه على PS4 Pro وFirmware 14.02؛ توافق 13.52 غير مؤكد.", "أدوات", "v1.29", 0L, "", "https://github.com/laroping/ps4hub/releases/download/v1.29/ps4hub.pkg"),
            Ps4AppEntry("orbisfox", "OrbisFox Browser", "متصفح PS4 تجريبي Alpha؛ ليس إصداراً مستقراً، والأداء والتوافق غير مضمونين على كل الأجهزة.", "مشغلات", "v0.69-alpha", 290521088L, "", "https://github.com/Wkrotik/OrbisFox/releases/download/v0.69-alpha/OrbisFox-0.69-alpha-Homebrew.pkg")
        )
        val catalogPrefs = getSharedPreferences("ps4", MODE_PRIVATE)
        if (!catalogPrefs.getBoolean("ps4_catalog_seed_20261227", false)) {
            var catalogChanged = false
            builtInApps.forEach { builtIn ->
                if (result.none { it.id == builtIn.id }) {
                    result.add(builtIn)
                    catalogChanged = true
                }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_seed_20261227", true).apply()
            if (catalogChanged) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_extra_apps_20261227", false)) {
            val extraApps = listOf(
                Ps4AppEntry("ps4store", "PS4 Store", "متجر Homebrew من LightningMods. ملف PKG المتاح هنا هو إصدار 4.5؛ إصدار 4.7 لا يوفّر ملف PKG ضمن أصول الإصدار المنشورة.", "متاجر", "v4.5", 24772608L, "", "https://github.com/LightningMods/PS4-Store/releases/download/4.5/Store-R2.pkg"),
                Ps4AppEntry("ps4cheats", "PS4 Cheats Manager", "إدارة ملفات الغش للألعاب على PS4. يتطلب بيئة Homebrew متوافقة.", "أدوات", "v1.2.2", 19202048L, "", "https://github.com/bucanero/PS4CheatsManager/releases/download/v1.2.2/IV0000-CHTM00777_00-PS4CHEATSMANAGER.pkg")
            )
            var changed = false
            extraApps.forEach { app ->
                if (result.none { it.id == app.id }) {
                    result.add(app)
                    changed = true
                }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_extra_apps_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave2_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("ezremote", "ezRemote Client", "مدير ملفات متقدم يدعم FTP وSFTP وSMB وNFS وWebDAV وGoogle Drive، ويمكنه تثبيت PKG من المصادر البعيدة. يحتاج تفعيل BinLoader في GoldHEN لميزات الخلفية.", "أدوات", "v2.16", 64290816L, "", "https://github.com/cy33hc/ps4-ezremote-client/releases/download/2.16/ezremote_client.pkg"),
                Ps4AppEntry("fpkgi", "FPKGi+", "متصفح Homebrew مع أغلفة ومعلومات وقائمة تنزيل وتثبيت وتحديث التطبيقات. لا يتضمن ألعاباً أو ملفات PKG؛ يعرض مصادر المحتوى التي تضيفها.", "متاجر", "v01.08", 47054848L, "", "https://github.com/jw-notes/FPKGiPLUS-PS4/releases/download/v01.08/IV0000-FPKP00001_00-FPKGIPLUS0000000.pkg"),
                Ps4AppEntry("onefamily", "OneFamily", "أداة توافق وحدات التحكم USB غير المدعومة مع PS4، مع معايرة وتحويل أزرار. الإصدار يذكر جداول Firmware تشمل 13.52؛ التوافق الفعلي يتأثر بنوع اليد وبيئة GoldHEN.", "أدوات", "v1.2.4", 8847360L, "", "https://github.com/ChiricoG/OneFamily/releases/download/v1.2.4/onefamily_companion.pkg"),
                Ps4AppEntry("ytadblock", "YouTube AdBlock + SponsorBlock", "مثبّت إضافة تخطي الإعلانات والمقاطع المعلّمة في YouTube، ويتطلب YouTube 02.32 (CUSA01015) ومحمّل إضافات GoldHEN.", "أدوات", "v01.04", 6619136L, "", "https://github.com/FourZeroCode/PS4-YT-AdBlock-SponsorBlock-Installer/releases/download/v01.04/IV0000-SBCK00001_00-SPONSORBLOCKCF01.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id }) { result.add(app); changed = true }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave2_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave3_20261227", false)) {
            val app = Ps4AppEntry("ps4plugins", "PS4 Plugins Manager", "إدارة إضافات GoldHEN: ربط الإضافات بالألعاب، ضبط الإضافات الافتراضية، وتحرير ونسخ احتياطي لملف plugins.ini. خذ نسخة احتياطية قبل التعديل.", "أدوات", "v2.02", 0L, "", "https://store.brewology.com/dl/30309/plugins.manager.pkg")
            if (result.none { it.id == app.id }) { result.add(app); savePs4Apps(result) }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave3_20261227", true).apply()
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave4_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("homeeditor", "PS4 Home Editor", "أداة لتعديل شاشة PS4 الرئيسية: تغيير أسماء وأيقونات التطبيقات والألعاب، إخفاؤها أو إظهارها وترتيبها. تنشئ نسخة احتياطية لقاعدة البيانات قبل التعديل.", "أدوات", "v1.1", 0L, "", "https://store.brewology.com/dl/16618/PS4_Home_Editor.pkg"),
                Ps4AppEntry("internalpkg", "Internal PKG Installer", "يثبّت ملفات PKG الموجودة مسبقاً في مجلد /data على PS4 بعد رفعها عبر FTP، دون الحاجة إلى USB. تأكد من توفر مساحة كافية قبل التثبيت.", "أدوات", "v01.01", 0L, "", "https://store.brewology.com/dl/16459/IV0000-BREW00050_00-IPI0000000000000.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave4_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave5_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("storm", "STORM Package Installer", "مثبّت شبكي متقدم يقبل بروتوكول Remote Package Installer ويضع عمليات التثبيت في قائمة خلفية. يتطلب GoldHEN؛ يدعم منفذ 12800.", "أدوات", "v2.1.4", 7654604L, "", "https://store.brewology.com/dl/32244/STORM_PS4_PKG_INSTALLER_2.1.4.pkg"),
                Ps4AppEntry("playtube", "Playtube", "مشغل YouTube على PS4 مع SponsorBlock وترجمة وترجمات فيديو وتسجيل دخول اختياري. يتطلب GoldHEN.", "مشغلات", "v1.9.0", 54316237L, "", "https://store.brewology.com/dl/32217/IV0001-PLTB00000_00-PLTB000000100000.pkg"),
                Ps4AppEntry("btaudio4", "BTAudio4", "تشغيل صوت ألعاب PS4 على سماعات Bluetooth دون محول USB. يتطلب GoldHEN وBinLoader/PayLoader؛ المطور يذكر اختبار Firmware من 9.00 إلى 14.02.", "أدوات", "v3.1.0", 6606029L, "", "https://store.brewology.com/dl/32177/BTAudio4-3.1.0.pkg"),
                Ps4AppEntry("fournaise", "Fournaise PS4 Pro", "اختبار ضغط للمعالج والرسوميات والذاكرة ومراقبة الحرارة بعد صيانة الجهاز. هذه نسخة PS4 Pro تحديداً؛ استخدمها بحذر وتحت مراقبة.", "أدوات", "v1.04 Pro", 6606029L, "", "https://store.brewology.com/dl/32206/stresstest-pro.pkg"),
                Ps4AppEntry("pkgmerger", "PKG Merger", "دمج أجزاء ملفات PKG المقسمة إلى ملف واحد على PS4، لتسهيل نقل الحزم الكبيرة عبر USB صغير. يتطلب GoldHEN وUSB بنظام exFAT للأجزاء الكبيرة.", "أدوات", "main 1.0", 6606029L, "", "https://store.brewology.com/dl/29726/IV0000-PKGM20000_00-PKGMERGER2000000.pkg"),
                Ps4AppEntry("p2ps", "P2PS", "عميل تنزيل للـ PS4 يتصل بخادم Peer-to-File تملكه أنت، مع قائمة انتظار واستئناف وفحص SHA-256. يحتاج إعداد خادم خارجي وGoldHEN.", "أدوات", "v1.06", 6606029L, "", "https://store.brewology.com/dl/32127/p2f-ps4-v1.06.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave5_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave6_20261227", false)) {
            val apolloIndex = result.indexOfFirst { it.id == "apollo" }
            if (apolloIndex >= 0) {
                val old = result[apolloIndex]
                result[apolloIndex] = old.copy(version = "v2.5.0", size = 23330816L,
                    url = "https://store.brewology.com/dl/31872/IV0000-APOL00004_00-APOLLO0000000PS4.pkg")
            }
            val newApps = listOf(
                Ps4AppEntry("ps4mtp", "PS MTP Explorer", "مدير ملفات PS4 يتيح تصفح ونقل الملفات بين الهاتف عبر USB MTP ووحدات USB والقرص الداخلي، مع تثبيت ملفات PKG. يتطلب كابل USB يدعم البيانات وتفعيل GoldHEN؛ الإصدار 3.0 يذكر اختباره على Firmware 13.52.", "أدوات", "v3.0", 7025459L, "", "https://github.com/nueex/ps-mtp-explorer/releases/download/v3.0/PS-MTP-Explorer-3.0.pkg"),
                Ps4AppEntry("rpingen", "Remote Package Installer NextGen", "مثبّت PKG شبكي يعرض قائمة النقل على PS4 ويدعم الإيقاف والاستئناف والإلغاء والتنزيل المتوازي. يعمل على المنفذ 12800 ويحتاج GoldHEN.", "أدوات", "v0.0.10", 6606029L, "", "https://store.brewology.com/dl/19282/RemotePkgInstallerNextGen-0.0.10.pkg"),
                Ps4AppEntry("savesigner", "PS4 Save Signer", "إعادة توقيع نسخ حفظ PS4 المشفرة على USB للحساب الحالي مع تطبيق بعض ترقيعات Apollo. احتفظ بنسخة أصلية من ملفات الحفظ قبل التعديل.", "أدوات", "v2.4.2", 16567500L, "", "https://store.brewology.com/dl/18133/IV0000-PSSS00001_00-PS4SAVESIGNER000_brewology_com.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave6_20261227", true).apply()
            if (changed || apolloIndex >= 0) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave7_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("goldhencheats", "GoldHEN Cheats Manager", "مدير رسمي من مشروع GoldHEN لإدارة ملفات الغش والتحديثات والأكواد عبر الإنترنت. يتطلب بيئة GoldHEN متوافقة. ملف PKG مباشر من إصدار GitHub v1.1.4.", "أدوات", "v1.1.4", 17563648L, "", "https://github.com/GoldHEN/GoldHEN_Cheat_Manager/releases/download/v1.1.4/IV0000-GOLD00777_00-GOLDCHEATS000PS4.pkg"),
                Ps4AppEntry("itemzflow", "Itemzflow Game Manager", "مدير ألعاب وواجهة منزلية بديلة مع إدارة التطبيقات والنسخ الاحتياطي وتثبيت PKG وتنزيل الأغلفة. الإصدار 1.09 يذكر دعم 13.5x. هذا رابط المصدر/صفحة التنزيل وليس رابط PKG مباشر؛ افتح المصدر للحصول على الحزمة.", "أدوات", "v1.09", 0L, "", "https://github.com/LightningMods/Itemzflow/releases"),
                Ps4AppEntry("ps4xplorer", "PS4-Xplorer", "مدير ملفات PS4 من تطوير Lapy: تصفح ونسخ ونقل وإعادة تسمية الملفات، خادم FTP، تثبيت PKG وأدوات إضافية. الإصدارات الحديثة تذكر دعم 13.52. هذا رابط المشروع الرسمي وليس ملف PKG مباشر.", "أدوات", "v2.08", 0L, "", "https://github.com/Lapy055/PS4-Xplorer")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave7_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave8_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("ps4iptv", "PS4 IPTV / V7 Player", "مشغل IPTV وStremio للقوائم والحسابات التي تملكها أنت: يدعم M3U/M3U8 وXtream Codes. لا يحتوي قنوات أو اشتراكات؛ أضف مصدرك بنفسك. يتطلب GoldHEN، وبعض روابط HTTPS قد لا تعمل في هذا الإصدار.", "مشغلات", "v1.2.0", 0L, "", "https://store.brewology.com/dl/32083/V7-Player-Lite-1.2.0.pkg"),
                Ps4AppEntry("playfin", "Playfin — Jellyfin Client", "عميل Jellyfin لتشغيل الأفلام والمسلسلات والموسيقى والبث التلفزيوني المباشر والتسجيلات من خادمك الخاص. يحتاج خادم Jellyfin 10.10 أو أحدث. المطور ذكر تشغيله على PS4 Firmware 13.52.", "مشغلات", "v2.5.1", 0L, "", "https://store.brewology.com/dl/30673/IV0001-PLFN00000_00-PLFN000000100000.pkg"),
                Ps4AppEntry("librarian", "Librarian — قارئ الكتب والملفات", "قارئ PS4 للكتب الإلكترونية والكوميكس وPDF وDOCX وWikipedia دون اتصال والكتب الصوتية. يدعم العربية واتجاه القراءة من اليمين إلى اليسار، ويذكر دعم 4K على PS4 Pro.", "أدوات", "v01.01", 0L, "", "https://store.brewology.com/dl/31007/IV0000-LIBR00001_00-LIBRARIANPS40000.pkg"),
                Ps4AppEntry("savevault", "SaveVault — نسخ حفظ الألعاب", "نسخ احتياطي واستعادة ملفات حفظ الألعاب إلى USB أو القرص الداخلي أو خدمة المطور السحابية. راجع حدود الخدمة وسياسة الاحتفاظ قبل رفع ملفات الحفظ؛ لا ترفع ملفات لا تريد تخزينها خارج جهازك.", "أدوات", "v1.16", 0L, "", "https://store.brewology.com/dl/30680/IV0000-SAVV00001_00-SAVEVAULT0000000_brewology_com.pkg"),
                Ps4AppEntry("ps4ambilight", "PS4 Ambilight", "يعرض ألوان أطراف صورة PS4 على شريط LED يعمل بنظام WLED عبر الشبكة. يحتاج شريطاً ووحدة WLED وGoldHEN أو HEN متوافقاً. تنبيه: إصدار 4.0.3 لم يخضع لاختبار تراجعي على PS4 Pro؛ التوافق على جهازك غير مضمون.", "أدوات", "v4.0.3", 0L, "", "https://store.brewology.com/dl/31839/ps4-ambilight-app.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id }) { result.add(app); changed = true }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave8_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave9_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("jellyfinps4", "Jellyfin for PS4", "مشغل أفلام ومسلسلات وموسيقى من خادم Jellyfin الخاص بك، مع البث المباشر والترجمات واستكمال المشاهدة. يحتاج خادم Jellyfin على الشبكة أو الإنترنت. الإصدار الأصلي من المطور.", "مشغلات", "v1.17", 38862848L, "", "https://store.brewology.com/dl/28977/IV0000-JFPS40000_00-JELLYFINPS400000.pkg"),
                Ps4AppEntry("switchfin", "Switchfin", "عميل Jellyfin بديل يدعم أيضاً مصادر WebDAV وSFTP وFTP وHTTP، والتنزيل للمشاهدة دون اتصال والترجمات. المشروع ما زال في مرحلة مبكرة وقد يحتوي أخطاء؛ يحتاج خادم أو مصادر وسائط.", "مشغلات", "v1.0.1", 59244544L, "", "https://store.brewology.com/dl/30477/IV0001-SFIN00000_00-SFIN000000100100.pkg"),
                Ps4AppEntry("jtplay", "jtplay Media Player", "مشغل فيديو وصوت وصور من USB والقرص الخارجي وخوادم DLNA مثل Plex وJellyfin، مع راديو وبودكاست وإضافات. مناسب لتشغيل ملفاتك المحلية والشبكية؛ حجم الحزمة كبير.", "مشغلات", "v1.00", 109707264L, "", "https://store.brewology.com/dl/29595/jtplay-v1.00.pkg"),
                Ps4AppEntry("moonlightmp", "Moonlight MP", "بث ألعاب الكمبيوتر إلى PS4 عبر Sunshine أو NVIDIA GameStream، مع دعم حتى أربعة أيدي DualShock 4 وميزات الاهتزاز والحركة. يحتاج كمبيوتر ألعاب يعمل على الشبكة؛ الإصدار 3.50-pre1 تجريبي وليس مستقراً.", "ألعاب وبث", "v3.50-pre1", 9568256L, "", "https://github.com/natkokrasevac/moonlight-mp-ps4/releases/download/v3.50-pre1/moonlight-mp-ps4_3.50-pre1.pkg"),
                Ps4AppEntry("hearbridge", "HearBridge Bluetooth Audio", "إرسال صوت الألعاب إلى سماعات Bluetooth عادية عبر دونجل USB متوافق (CSR8510 أو RTL8761BU). اخترنا الحزمة المخصصة حتى Firmware 13.52 لجهازك. يتطلب GoldHEN وPlugin Loader والدونجل المناسب؛ لا يعمل عبر Bluetooth الداخلي وحده.", "صوت", "v1.2.0 • حتى 13.52", 6619136L, "", "https://store.brewology.com/dl/18452/HearBridge-PS4-1.2.0-up-to-13.52.pkg"),
                Ps4AppEntry("sleepless", "sleepless Game Tracker", "يسجل وقت لعب كل لعبة، ويعرض مكتبة الألعاب والجوائز والتخزين وسجل النشاط، مع تصدير نسخة احتياطية إلى USB. يعمل محلياً ولا يرسل بياناتك للإنترنت. يحتاج GoldHEN؛ افتحه بعد كل إعادة تشغيل لبدء التتبع.", "أدوات", "v1.0", 8388608L, "", "https://store.brewology.com/dl/30038/sleepless-1.00.pkg"),
                Ps4AppEntry("orbit", "ORBIT Chat", "محادثات نصية وصوتية وأصدقاء ومجموعات ومجتمعات بين PS4 وPS3 دون حساب PSN. الصوت على PS4 ما زال تجريبياً، وإشعارات الخلفية تحتاج إعداد Plugin Loader متوافق.", "تواصل", "v1.5.1", 6619136L, "", "https://store.brewology.com/dl/29267/ORBIT-PS4-1.5.1.pkg"),
                Ps4AppEntry("tvhp", "tvhp — Tvheadend Client", "مشاهدة البث التلفزيوني المباشر ودليل البرامج والتسجيلات من خادم Tvheadend تملكه على شبكتك. لا يوفر قنوات جاهزة؛ يحتاج إعداد خادم HTSP على الشبكة.", "مشغلات", "v1.11", 104529920L, "", "https://store.brewology.com/dl/29591/tvhp-v1.11.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id }) { result.add(app); changed = true }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave9_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave10_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("rommps", "RommPS — مزامنة مكتبة المحاكيات", "عميل لخادم RomM لتصفح مكتبتك وتنزيل ملفات الألعاب وBIOS إلى مجلدات المحاكيات ومزامنة ملفات الحفظ. يتطلب خادم RomM 5.2+ وGoldHEN 2.4b18.5+؛ المطور يصف نسخة PS4 بأنها تجريبية.", "أدوات", "v1.5.1", 12687769L, "", "https://store.brewology.com/dl/32039/romm-sync-ps4.pkg"),
                Ps4AppEntry("orbisrpc", "orbisRPC — Discord Rich Presence", "يعرض اللعبة والغلاف ووقت اللعب في Discord مباشرة من PS4 دون كمبيوتر. يدعم Firmware حتى 13.52 حسب المطور، لكنه يحتاج إعداد payload ورمز جلسة Discord؛ استخدام الرمز مخالف لشروط Discord ويحمل مخاطرة أمنية. لا تشارك الرمز.", "أدوات", "v1.1", 10800333L, "", "https://store.brewology.com/dl/16376/orbisRPC-setup-1.1.pkg"),
                    Ps4AppEntry("emusuni", "EmuSuNi — مشغل المحاكيات", "واجهة واحدة لمحاكاة أنظمة كثيرة مثل NES وSNES وN64 وPS1 وPSP وDreamcast وأجهزة أخرى. لا يتضمن ألعاباً أو BIOS أو مفاتيح؛ بعض الأنظمة تجريبية وقد تكون بطيئة. حجم PKG كبير.", "مشغلات", "v00.27", 219571200L, "", "https://store.brewology.com/dl/29039/EmuSuNi-v00.27.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app.copy(updatedAt = System.currentTimeMillis())); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave10_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave11_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("ps4sx2", "PS4SX2 — محاكي PS2", "محاكي تجريبي لألعاب PS2 مبني على PCSX2 مع Vulkan ومكتبة أغلفة ودعم دقات حتى 4x. يحتاج BIOS وملفات ألعاب تملكها أنت؛ لا يتضمنها. قد تحدث بطء أو تشوهات صوت أو شاشات سوداء وانهيارات، و3x/4x مخصصان للتجربة على PS4 Pro.", "مشغلات", "v02.00 تجريبي", 57252250L, "", "https://store.brewology.com/dl/30617/PS4SX2-02.00_brewology_com.pkg"),
                Ps4AppEntry("rpcs3ps4", "RPCS3 Port for PS4 — محاكي PS3", "منفذ تجريبي غير رسمي لمحاكي PS3 على PS4. يتطلب ملف نظام PS3 الرسمي PS3UPDAT.PUP وألعابك وملفات الترخيص الخاصة بك؛ لا يتضمنها. الأداء والتوافق محدودان جداً وقد يحتاج أول تشغيل وقتاً طويلاً ومساحة إضافية.", "مشغلات", "v0.40 تجريبي", 138936320L, "", "https://store.brewology.com/dl/16635/RPCS3.PORT.FOR.PS4.v0.40.by.Roberix.Studio.pkg"),
                Ps4AppEntry("mundocraft", "MundoCraft — لعبة Luanti", "عميل لعبة Luanti للاتصال بخوادم LAN أو الإنترنت واللعب بالعوالم التي يستضيفها الخادم. ليست Minecraft ولا تتصل بخوادم Java أو Bedrock؛ تتطلب خادماً متوافقاً وحساباً داخل الخادم. إصدار Beta.", "أخرى", "v0.3.20-beta1", 106430464L, "", "https://store.brewology.com/dl/6132/MundoCraft-PS4-v0.3.20-beta1.pkg"),
                Ps4AppEntry("vcfg", "VCFG — توليد إطارات GoldHEN", "إضافة تجريبية لتوليد الإطارات عبر GPU مع تطبيق لاختيار الألعاب والإعدادات. تتطلب تفعيل Plugin Loader في GoldHEN. التوافق يختلف حسب اللعبة؛ قد تسبب تأخير إدخال أو استهلاك ذاكرة أو انهياراً، وليست زيادة FPS مضمونة لكل الألعاب.", "أدوات", "v2.37", 19818086L, "", "https://store.brewology.com/dl/30787/VCFG_v2.37.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app.copy(updatedAt = System.currentTimeMillis())); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave11_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave13_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("ps4webaudio", "PS4 Web Audio", "يبث صوت ألعاب PS4 إلى متصفح الهاتف أو الكمبيوتر على نفس الشبكة، ويمكنك سماعه بسماعات Bluetooth المتصلة بالهاتف. لا يوجد تسجيل دخول؛ لا تفتح المنفذ على الإنترنت لأن الاتصال المحلي بلا كلمة مرور. المطور اختبره على Firmware 14.00؛ 13.52 غير مؤكد.", "مشغلات", "v1.1.1", 0L, "", "https://store.brewology.com/dl/16458/PS4-Web-Audio.pkg"),
                Ps4AppEntry("moonlightpro", "Moonlight PS4 Pro", "عميل بث ألعاب من الكمبيوتر إلى PS4 Pro عبر Sunshine أو Vibepollo، مع اهتزاز وحساسات الحركة وإعادة اتصال تلقائية. المطور يذكر اختباره على PS4 Pro مع GoldHEN وFirmware 13.52؛ يحتاج PC على الشبكة.", "مشغلات", "v1.3.13", 0L, "", "https://store.brewology.com/dl/16595/Moonlight-1.3.13.pkg"),
                Ps4AppEntry("ps4torrent", "PS4 Torrent", "عميل Torrent لجهاز PS4 المعدل، ينزّل إلى القرص الداخلي أو USB ويعمل بالخلفية مع واجهة ويب على المنفذ 8787. يحتاج GoldHEN وBinLoader. روابط HTTPS وDHT غير مدعومة حسب وصف الإصدار؛ استخدمه للمحتوى المصرح به فقط.", "أدوات", "v2.1.1.1", 0L, "", "https://store.brewology.com/dl/11593/IV0000-BREW00088_00-PS4TC00000000000.pkg"),
                Ps4AppEntry("ps4airplay", "PS4 AirPlay", "مستقبل AirPlay للموسيقى وعكس شاشة iPhone وتشغيل بعض فيديوهات Safari عبر الشبكة. إصدار RC13 تجريبي؛ المطور ذكر عمل وظائف سابقة على 13.52 لكن بعض تغييرات RC13 لم تختبر على جهاز فعلي. لا يدعم DRM أو HEVC/AV1.", "مشغلات", "v1.12-rc13", 0L, "", "https://store.brewology.com/dl/16563/PS4-AirPlay-1.12-RC13.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave13_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave14_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("scratcheverywhere", "Scratch Everywhere", "يشغّل مشاريع Scratch 3 وملفات Scratch القديمة على PS4. لا يتضمن مشاريع؛ نزّل مشاريعك وضعها على الجهاز. المشروع قيد التطوير وبعض المشاريع والميزات قد لا تعمل كما ينبغي.", "أخرى", "v1.3", 0L, "", "https://store.brewology.com/dl/11494/scratch-ps4.pkg"),
                Ps4AppEntry("sysdvr", "SysDVR Client", "يعرض صورة وصوت Nintendo Switch على التلفاز عبر PS4 من خلال الشبكة أو كابل USB. يحتاج Nintendo Switch معدل بنظام Atmosphere وSysDVR sysmodule؛ وضع USB تجريبي، والفيديو 720p تقريباً و30fps.", "مشغلات", "v1.2.0", 0L, "", "https://store.brewology.com/dl/5901/IV0000-SDVR00001_00-SYSDVRPS4CLIENT0.pkg"),
                Ps4AppEntry("stremiops4", "Stremio PS4", "عميل Stremio غير رسمي للتلفاز ويدعم الحساب والمكتبة والإضافات والترجمة. يحتاج حساب Stremio وإضافات توفر مصادر بث تملك حق استخدامها؛ المطور اختبره على PS4 Slim Firmware 11.02، وتوافق 13.52 غير مؤكد.", "مشغلات", "v1.1.0", 0L, "", "https://store.brewology.com/dl/16573/stremio-ps4-1.1.0.pkg"),
                Ps4AppEntry("screenmirror", "The Screen Mirroring", "يستقبل شاشة Windows 10/11 أو Android على PS4 عبر الشبكة المحلية. تحتاج تثبيت تطبيق الإرسال على الهاتف أو الكمبيوتر أيضاً. الاتصال بلا تشفير أو تسجيل دخول، لذلك استخدمه على شبكة منزلية موثوقة فقط.", "مشغلات", "v1.2", 0L, "", "https://store.brewology.com/dl/6596/TheScreenMirroring.pkg"),
                Ps4AppEntry("steamlinkps4", "SteamLink PS4", "يبث ألعاب Steam من الكمبيوتر الشخصي إلى PS4 حتى 1080p/60fps، مع إقران PIN وإرسال تحكم DualShock 4. يحتاج Steam وRemote Play مفعّلين على PC في نفس الشبكة وGoldHEN على PS4.", "مشغلات", "v1.0.36", 0L, "", "https://store.brewology.com/dl/16560/SteamLinkPs4_1.0.36.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave14_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave15_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("alvrps4", "ALVR PS4 — بث الواقع الافتراضي", "عميل يربط نظارة PSVR ويدَي PS Move مع SteamVR على كمبيوتر Windows عبر الشبكة. يحتاج PSVR وكاميرا PS Camera ووحدتي Move وALVR Streamer 20.14.1 تحديداً على الكمبيوتر. إصدار تجريبي اختُبر على Firmware 11.00 فقط؛ توافق 13.52 غير مؤكد.", "مشغلات", "v0.12.0 تجريبي", 0L, "", "https://store.brewology.com/dl/16555/ALVR-PS4-v0.12.0.pkg"),
                Ps4AppEntry("aichat", "AI Chat — عميل ذكاء اصطناعي", "واجهة محادثة تتصل بخوادم متوافقة مع OpenAI API مثل OpenAI وOpenRouter وGroq أو بخادم محلي مثل Ollama وLM Studio. تحتاج مفتاح API للخدمات السحابية أو خادماً على الكمبيوتر. لا تحفظ مفاتيح حساسة على شبكة غير موثوقة؛ المطور يحذر من قيود شهادات HTTPS على PS4.", "أدوات", "v1.0.0", 0L, "", "https://store.brewology.com/dl/16446/Ai_Chatbot.pkg"),
                Ps4AppEntry("aether", "Aether — خادم نماذج ذكاء اصطناعي", "يشغّل نماذج لغوية محلية بصيغة GGUF على PS4 باستخدام llama.cpp ويوفر واجهات HTTP متوافقة مع OpenAI وAnthropic. ضع نماذجك في مجلد /user/data/llm_models. استخدم نماذج صغيرة؛ المطور يحذر أن النماذج الكبيرة قد تسبب انهيار التطبيق أو بطئاً شديداً.", "أدوات", "v0.87", 0L, "", "https://store.brewology.com/dl/6164/Aether-v0.87.pkg"),
                Ps4AppEntry("pshare", "PShare — مشاركة لقطات PS4", "يرسل لقطات الشاشة ومقاطع الفيديو إلى Discord أو Telegram أو Catbox أو خادمك أو USB. الإعداد من الهاتف عبر QR. المطور اختبره على PS4 Pro Firmware 11.02؛ استخدم شبكة منزلية فقط لأن لوحة الهاتف بلا كلمة مرور، ولا تشارك ملفات الإعداد التي تحتوي الرموز.", "أدوات", "v1.0", 0L, "", "https://store.brewology.com/dl/6130/PShare-PS4-1.0.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave15_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave12_20261227", false)) {
            val newApps = listOf(
                Ps4AppEntry("harissa64", "Harissa64 — محاكي Nintendo 64", "محاكي N64 يدعم دقة حتى 4x والعرض العريض وحالات الحفظ وأربعة لاعبين وRetroAchievements. لا يتضمن ألعاباً؛ استخدم ملفات ROM التي تملكها. المطور اختبر هذا الإصدار على PS4 أساسي بنظام 5.05 فقط، لذلك توافق 13.52 وPS4 Pro غير مؤكد.", "مشغلات", "v0.3.2", 0L, "", "https://store.brewology.com/dl/30233/Harissa64-PS4-0.3.2.pkg"),
                Ps4AppEntry("nps64", "NPS64 — محاكي Nintendo 64", "محاكي N64 مع مكتبة أغلفة وحالات حفظ ودعم Rumble Pak ودقة أصلية أو 2x. لا يتضمن ألعاباً؛ ضع ملفات الألعاب التي تملكها في مجلد /data/NPS64/games. يتطلب GoldHEN.", "مشغلات", "v0.77.0", 0L, "", "https://store.brewology.com/dl/29786/NPS64-by-lTunix-00.77.pkg"),
                Ps4AppEntry("duckstation", "DuckStation — محاكي PS1", "محاكي PlayStation 1 بواجهة Big Picture ورسم Vulkan ورفع دقة حتى 16x وحالات حفظ. يتطلب BIOS وألعاباً تملكها أنت؛ لا يتضمنها. يحتاج اتصال إنترنت صحيحاً لتنزيل الأغلفة وRetroAchievements.", "مشغلات", "v00.05", 0L, "", "https://store.brewology.com/dl/27918/DuckStation-v00.05.pkg"),
                Ps4AppEntry("ps4cloudsave", "PS4 Cloud Save — حفظ سحابي", "نسخة مبنية على Apollo لنسخ ملفات حفظ PS4 إلى Google Drive واستعادتها على جهاز آخر. خذ نسخة احتياطية منفصلة قبل الاستبدال؛ المطور يذكر احتمال تعطل أثناء الاستعادة. يتطلب حساب Google واتصالاً بالإنترنت.", "أدوات", "v1.0.0", 0L, "", "https://store.brewology.com/dl/16533/PS4-Cloud-Save-by-Znichka-v1.0.0.pkg"),
                Ps4AppEntry("ps4hddtools", "PS4 HDD Tools — فحص القرص", "يعرض بيانات SMART للأقراص الداخلية وUSB ويفحص سطح القرص قراءة فقط. الفحص قد يبطئ الجهاز؛ لا تشغله إلا مع مراقبة الحرارة. ملاحظة: إصدار 1.3.2.5 أقدم من إصلاح 1.3.2.6 المذكور في المصدر لبعض مشاكل تشغيل الخدمة؛ تحقق من التوافق قبل الاعتماد عليه.", "أدوات", "v1.3.2.5", 0L, "", "https://store.brewology.com/dl/16454/IV0000-BREW00089_00-PS4HDDTOOLS00000.pkg"),
                Ps4AppEntry("wiliwili", "wiliwili — عميل Bilibili", "عميل فيديو ومجتمعات لمنصة Bilibili مع بحث وتعليقات وبث مباشر. واجهته بالصينية المبسطة والتقليدية واليابانية والكورية والإنجليزية، ولا تتضمن العربية. فك الفيديو على PS4 برمجي وقد يحتاج جودة منخفضة؛ يتطلب حساباً واتصالاً بالإنترنت.", "مشغلات", "v1.6.0", 0L, "", "https://store.brewology.com/dl/6496/wiliwili-PS4.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave12_20261227", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave16_20261228", false)) {
            // Additional open-source homebrew packages sourced from the maintained
            // FPKGi+ homebrew list and each project's published release assets.
            val newApps = listOf(
                Ps4AppEntry("orbiscast", "OrbisCast", "بث لعبك مباشرة من PS4 إلى Twitch أو YouTube أو Bilibili أو خادم RTMP خاص. يتطلب GoldHEN واتصالاً مستقراً بالإنترنت.", "أدوات", "v01.00", 8192000L, "", "https://github.com/thedavidweng/orbiscast/releases/latest/download/orbiscast-ps4.pkg"),
                Ps4AppEntry("devilutionx", "DevilutionX", "محرك مفتوح المصدر لتشغيل Diablo وHellfire على PS4. يتطلب ملفات اللعبة الأصلية التي تملكها؛ لا تتضمن الحزمة ملفات اللعبة.", "أخرى", "v1.5.5", 14614528L, "", "https://github.com/diasurgical/DevilutionX/releases/download/1.5.5/devilutionx-ps4.pkg"),
                Ps4AppEntry("fallout2ce", "Fallout 2 Community Edition", "نسخة محسنة من محرك Fallout 2 مع تحكم يد PS4. تتطلب ملفات بيانات Fallout 2 الأصلية؛ لا تتضمنها الحزمة.", "أخرى", "build-20", 8519680L, "", "https://github.com/jaca772/fallout2-ce-ps4/releases/download/build-20/IV0001-FALL20002_00-FALL200020100000.pkg"),
                Ps4AppEntry("sonic3air", "Sonic 3 A.I.R.", "نسخة Angel Island Revisited من Sonic 3 & Knuckles مع شاشة عريضة وتحسينات. تتطلب ملفات اللعبة الأصلية المتوافقة التي تملكها.", "أخرى", "26.08.15.0-r1", 62849024L, "", "https://github.com/orbis-ports/sonic3air/releases/download/sonic3air-ps4-v26.08.15.0-r1/Sonic3AIR-PS4-v26.08.15.0-r1.pkg"),
                Ps4AppEntry("dolphinps4", "DolphinPS4", "محاكي ألعاب Nintendo GameCube وWii على PS4. التوافق والأداء يختلفان بشدة حسب اللعبة؛ استخدم نسخ الألعاب التي تملكها.", "مشغلات", "v04.19", 206831616L, "", "https://github.com/iHaiDeeZ/DolphinPS4/releases/download/v04.19/DolphinPS4-v04.19.pkg"),
                Ps4AppEntry("retroarchv", "RetroArchV", "واجهة لتشغيل الألعاب الكلاسيكية عبر أنوية محاكاة Libretro المدعومة. يتطلب ملفات ROM وBIOS التي تملكها أنت؛ لا تتضمن الحزمة ألعاباً.", "مشغلات", "v0.1.8", 63897600L, "", "https://github.com/orbis-ports/RetroArch/releases/download/retroarch-ps4-v0.1.8/RetroArchV-PS4-v0.1.8.pkg"),
                Ps4AppEntry("darkcloudchronicle", "Dark Cloud — Chronicle PS4", "إعادة تنفيذ لمحرك لعبة Dark Cloud لتشغيلها على PS4. يتطلب صورة القرص الأصلية التي تملكها؛ المشروع في مرحلة مبكرة.", "أخرى", "v0.1.1", 24051712L, "", "https://github.com/odiecay/chronicle-ps4/releases/download/v0.1.1/Chronicle-PS4-v0.1.1.pkg"),
                Ps4AppEntry("opengothic", "OpenGothic", "محرك مفتوح المصدر لتشغيل Gothic II: Night of the Raven على PS4. يتطلب ملفات اللعبة الأصلية؛ الأداء والتوافق يعتمدان على الملفات والإصدار.", "أخرى", "v0.92-r1", 51249152L, "", "https://github.com/orbis-ports/OpenGothic/releases/download/opengothic-ps4-v0.92-r1/OpenGothic-PS4-v0.92-r1.pkg"),
                Ps4AppEntry("ioquake3", "ioQuake3", "منفذ محرك Quake III Arena إلى PS4. يتطلب ملفات بيانات اللعبة الأصلية التي تملكها؛ لا تتضمن الحزمة ملفات اللعبة.", "أخرى", "v1.8", 13762560L, "", "https://github.com/Mayo1970/ioQuake3-PS4/releases/download/1.8/IV0000-QUAK03000_00-IOQ3PS4PORT00000.pkg"),
                Ps4AppEntry("gmca", "Gamepad Media Center Aggregator", "مركز وسائط موحد لعرض وتشغيل مكتبات Plex وJellyfin وEmby وStremio من خوادمك وحساباتك. يتطلب إعداد مصدر وسائط متوافق على الشبكة أو الإنترنت.", "مشغلات", "v1.2.0", 62455808L, "", "https://github.com/thcolin/gamepad-media-center-aggregator/releases/download/v1.2.0/IV0001-GMCA00000_00-GMCA000000002700.pkg"),
                Ps4AppEntry("fpkginative", "FPKGi Native — تجريبي", "متصفح Homebrew مستقل مع كتالوج مفتوح المصدر وفحص حجم الحزمة وترويسة PKG وSHA-256 عند توفره. هذا إصدار Pre-release؛ اختبار التشغيل والتثبيت على جهاز فعلي غير مؤكد، لذلك أضفناه كتجريبي فقط.", "متاجر", "v1.03-preview", 6619136L, "", "https://github.com/Unrealisedd/FPKGi-OpenOrbis/releases/download/v1.03/FPKGi-Native-v1.03.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id }) { result.add(app); changed = true }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave16_20261228", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave17_20261228", false)) {
            // New PS4 homebrew releases checked against their official GitHub release assets.
            // Large/experimental ports are clearly labelled; all game data remains user-supplied.
            val newApps = listOf(
                Ps4AppEntry("ps4packagelink", "PS4 Package Link", "مكتبة PKG محلية على الشبكة مع إدارة الحزم وتثبيتها عبر خدمة تنزيلات PS4. يتطلب اتصالاً محلياً ومكتبة ملفات PKG تملكها. يتوفر إصدار إنجليزي.", "أدوات", "v0.6.4", 6619136L, "", "https://github.com/Ninedark9/PS4PackageLink/releases/download/v0.6.4/ps4packagelink_en.pkg"),
                Ps4AppEntry("picoplay", "PicoPlay — PICO-8 Fantasy Console", "مشغل PICO-8 أصلي على PS4 مع تحكم DualShock 4 ومكتبة كارتريدج. بعض الكارتريدجات مرفقة بالمشروع؛ أضف المحتوى الذي تملكه أو يتيحه المطور قانونياً.", "ألعاب وبث", "v1.01", 6619136L, "", "https://github.com/birth1mark/picoplay-ps4/releases/download/v1.01/picoplay-ps4.pkg"),
                Ps4AppEntry("orbiswin", "OrbisWin — Windows Compatibility", "بيئة Wine تجريبية لتشغيل بعض برامج Windows على PS4. الإصدار v0.0.9 تجريبي وكبير الحجم؛ التوافق والأداء غير مضمونين، ولم يتم اختباره على جهازك أو Firmware 13.52.", "أخرى", "v0.0.9 تجريبي", 532414464L, "", "https://github.com/plastikman/orbis-win/releases/download/v0.0.9/IV0000-GLDS10043_00-GLDS100430000000.pkg"),
                Ps4AppEntry("sohps4", "Ship of Harkinian — Zelda Ocarina of Time", "منفذ أصلي للعبة Ocarina of Time. يتطلب ملفات اللعبة الأصلية oot.o2r ووحدات Piglet الإضافية وفق دليل المطور؛ لا تتضمن الحزمة ROM. اختُبر على PS4 Pro بإصدارات Firmware مختلفة عن 13.52، لذلك التوافق غير مؤكد.", "ألعاب وبث", "v0.2.0", 46596096L, "", "https://github.com/alechurri/shipofharkinian-ps4/releases/download/v0.2.0/IV0000-SOHP00001_00-SHIPOFHARKINIAN0.pkg"),
                Ps4AppEntry("2ship2harkinian", "2Ship 2 Harkinian — Majora's Mask", "منفذ أصلي لمحرك Majora's Mask على PS4. يتطلب ملفات اللعبة الأصلية وملفات البيانات التي يحددها المطور؛ لا تتضمن الحزمة ROM أو ملفات Nintendo.", "ألعاب وبث", "v0.1.0 تجريبي", 35717120L, "", "https://github.com/alechurri/2ship2harkinian-ps4/releases/download/v0.1.0/IV0000-TSHP00001_00-TWOSHIPHARKINIAN.pkg"),
                Ps4AppEntry("sohvulkan", "Ship of Harkinian Vulkan", "نسخة Vulkan من منفذ Zelda Ocarina of Time على PS4. تتطلب ملف oot.o2r الذي تنشئه من نسخة اللعبة التي تملكها على الكمبيوتر؛ لا تتضمن بيانات اللعبة. الإصدار حديث والتوافق يختلف حسب الجهاز.", "ألعاب وبث", "v01.05", 83558400L, "", "https://github.com/gatnooro/Ship-of-harkinian-Vulkan-ps4/releases/download/v01.05/SoH-Vulkan-PS4-01.06.pkg"),
                Ps4AppEntry("ps4mountpanel", "PS4Mount Panel", "لوحة إدارة PS4Mount لعرض مكتبة ملفات PKG وأغلفتها وإرسال الحزم عبر الشبكة وإدارة التخزين. يتطلب تحميل payload PS4Mount بشكل منفصل وتشغيل GoldHEN؛ المطور يذكر اختبار PS4 Firmware 13.52.", "أدوات", "v0.7.4-fix", 6619136L, "", "https://github.com/Vld439/PS4Mount-PS4/releases/download/v0.7.4-fix/ps4mount-panel.pkg"),
                Ps4AppEntry("ps4mountpayload", "PS4Mount Payload — مصدر", "ملف Payload بصيغة BIN لتشغيل PS4Mount، وليس PKG للتثبيت من هذه القائمة. افتح صفحة الإصدارات لتنزيل payload واتباع تعليمات المطور. المشروع يذكر اختبار Firmware 13.52 مع GoldHEN.", "أدوات", "v0.7.4-fix", 0L, "", "https://github.com/Vld439/PS4Mount-PS4/releases"),
                Ps4AppEntry("orbisdesk", "OrbisDesk — Windows Compatibility", "بيئة توافق Windows مبنية على Wine وWoW64 لتشغيل بعض برامج Windows على PS4. الحزمة كبيرة جداً (نحو 1.64GB) وتجريبية؛ تحقق من المساحة والتوافق قبل التنزيل، ولم تختبر على جهازك.", "أخرى", "04.79", 1643905024L, "", "https://github.com/jl-casella/OrbisDesk/releases/download/orbisdesk-04.79-ded2036d77b3/OrbisDesk.pkg"),
                Ps4AppEntry("wineps4", "WinePS4 — Wine 11", "طبقة توافق Wine 11 لتشغيل بعض برامج Windows على PS4. الحزمة كبيرة جداً (نحو 2.07GB) وقد تتطلب ملفات إضافية وإعداداً يدوياً؛ لا يوجد ضمان لتشغيل كل البرامج أو توافق Firmware 13.52.", "أخرى", "v01.64", 2067202048L, "", "https://github.com/iHaiDeeZ/WinePS4/releases/download/v01.64/WinePS4-v01.64.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id }) { result.add(app); changed = true }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave17_20261228", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave18_20261228", false)) {
            // 21 additional downloadable PS4 packages/builds verified against release assets.
            val newApps = listOf(
                Ps4AppEntry("pcps4", "PCPS4 — Windows Games Launcher", "مشغل Wine لتشغيل بعض ألعاب وبرامج Windows على PS4 معدل. الحزمة كبيرة (نحو 482MB)، تجريبية، وتتطلب GoldHEN وملفات الألعاب/البرامج التي تملكها. التوافق مع Firmware 13.52 غير مضمون.", "أخرى", "v0.5.1-alpha", 481558528L, "", "https://github.com/Skysbed/PCPS4/releases/download/v0.5.1-alpha/PCPS4-launcher-0.5.1.pkg"),
                Ps4AppEntry("touhou06", "Touhou 6 — Embodiment of Scarlet Devil", "منفذ PS4 للعبة Touhou 6. الحزمة Thin؛ قد تحتاج ملفات اللعبة الأصلية حسب تعليمات المشروع.", "ألعاب وبث", "v1.1.0", 9109504L, "", "https://github.com/EmiiBytee/Touhou-PS4/releases/download/v1.1.0/TH06.ps4-thin.pkg"),
                Ps4AppEntry("touhou07", "Touhou 7 — Perfect Cherry Blossom", "منفذ PS4 للعبة Touhou 7. الحزمة Thin؛ راجع تعليمات المشروع لملفات اللعبة المطلوبة قبل التشغيل.", "ألعاب وبث", "v1.1.0", 9830400L, "", "https://github.com/EmiiBytee/Touhou-PS4/releases/download/v1.1.0/TH07.ps4-thin.pkg"),
                Ps4AppEntry("touhou08", "Touhou 8 — Imperishable Night", "منفذ PS4 للعبة Touhou 8. الحزمة Thin؛ راجع تعليمات المشروع لملفات اللعبة المطلوبة قبل التشغيل.", "ألعاب وبث", "v1.1.0", 9437184L, "", "https://github.com/EmiiBytee/Touhou-PS4/releases/download/v1.1.0/TH08.ps4-thin.pkg"),
                Ps4AppEntry("mkxpzps4", "mkxp-z — RPG Maker Runtime", "محرك مفتوح المصدر لتشغيل ألعاب RPG Maker XP وVX وVX Ace على PS4 معدل. يتطلب ملفات اللعبة الأصلية؛ لا تتضمن الحزمة ألعاباً.", "ألعاب وبث", "v0.2.0-alpha", 26017792L, "", "https://github.com/igi4474/mkxp-z-ps4/releases/download/v0.2.0-alpha/mkxp-z-ps4-v0.2.0-alpha.pkg"),
                Ps4AppEntry("funkinnative", "FunkinNative — Friday Night Funkin'", "منفذ أصلي للعبة إيقاع على PS4. راجع صفحة المشروع لمعرفة ملفات المحتوى المطلوبة والتوافق قبل التثبيت.", "ألعاب وبث", "v1.0.1", 108134400L, "", "https://github.com/KSOFCCS/FunkinNative/releases/download/v1.0.1/FunkinNative-1.0.1.pkg"),
                Ps4AppEntry("np2kaips4", "NP2kai — PC-98 Emulator", "محاكي NEC PC-9801 على PS4. يتطلب ملفات BIOS وصور الأقراص والألعاب التي تملكها؛ لا تتضمن الحزمة تلك الملفات.", "ألعاب وبث", "v1.1", 9895936L, "", "https://github.com/EmiiBytee/np2kai-ps4/releases/download/v1.1/IV0000-BREW00984_00-NP2KAIBOOTSTRAP0.pkg"),
                Ps4AppEntry("avpps4", "Aliens vs. Predator — PS4 Port", "منفذ PS4 للعبة كلاسيكية. يتطلب ملفات اللعبة الأصلية واتباع تعليمات المطور؛ الحزمة لا تضمن وجود بيانات اللعبة الكاملة.", "ألعاب وبث", "v0.4.0", 28246016L, "", "https://github.com/NichlasEk/AVP-PS4/releases/download/v0.4.0/AvP-PS4-v0.4.0.pkg"),
                Ps4AppEntry("umgps4", "UMG — Untitled Momentum Game", "لعبة تصويب وحركة سريعة بمنصة Godot مع منفذ PS4 أصلي. إصدار مبكر v0.1.1؛ توقع أخطاء وتغييرات مستقبلية.", "ألعاب وبث", "v0.1.1", 6619136L, "", "https://github.com/narezy/UMG/releases/download/v0.1.1/umg-0.1.1-ps4.pkg"),
                Ps4AppEntry("portisstore", "PortIS Store", "متجر Homebrew تجريبي يجمع منافذ الألعاب والمحاكيات والتطبيقات ومتاجر أخرى. المشروع قيد التطوير والحزمة كبيرة (نحو 340MB).", "متاجر", "v1", 339804160L, "", "https://github.com/PortIS4/PortIS-Store/releases/download/v1/IV0000-PORT00001_00-PORTIS0000000000.pkg"),
                Ps4AppEntry("playtimeguard", "Playtime Guard", "تطبيق وخدمة خلفية لمراقبة وقت اللعب ووضع حد زمني على PS4. يتطلب GoldHEN لتشغيل الخدمة الخلفية.", "أدوات", "v1.1.0", 17104896L, "", "https://github.com/hmz4z/ps4-playtime-guard/releases/download/v1.1.0/PlaytimeGuard-PS4.pkg"),
                Ps4AppEntry("playtubekids", "PlayTube Kids", "نسخة أطفال من مشغل PlayTube على PS4. راجع إعدادات المحتوى والاتصال قبل الاستخدام؛ لا يعني الاسم وجود رقابة أبوية مضمونة على كل محتوى الشبكة.", "مشغلات", "v1.4.0-kids.1", 53739520L, "", "https://github.com/kidseib/PlaytubePS4-kidsyoutube/releases/download/v1.4.0-kids.1/Playtube-Kids.pkg"),
                Ps4AppEntry("calizaps4", "Caliza — PS2 Emulator", "محاكي PlayStation 2 أصلي على PS4 مبني على PCSX2. توافق الألعاب يختلف؛ استخدم صور الألعاب وملفات BIOS التي تملكها فقط.", "ألعاب وبث", "v0.7.0", 64684032L, "", "https://github.com/felipebasurto/caliza/releases/download/v0.7.0/caliza-v0.7.0-ps4.pkg"),
                Ps4AppEntry("v7playerlite", "V7 Player Lite", "مشغل وسائط IPTV وStremio على PS4. أضف مصادر البث القانونية التي تملك حق الوصول إليها؛ لا يتضمن اشتراكاً أو قنوات.", "مشغلات", "v1.2.0", 54067200L, "", "https://github.com/realityofai32-stack/PS4-IPTV-STREMIO/releases/download/v1.2.0/V7-Player-Lite-1.2.0.pkg"),
                Ps4AppEntry("hearbridge1352", "HearBridge — Firmware 13.52 Build", "نسخة HearBridge المخصصة لإصدارات PS4 حتى 13.52. اختَر هذه الحزمة بدلاً من إصدار 14.xx على جهازك؛ تحتاج GoldHEN وملحقات الصوت المتوافقة.", "أدوات", "v1.2.0 • حتى 13.52", 6619136L, "", "https://github.com/X-F1REBALL-X/HearBridge-PS4/releases/download/v1.2.0/HearBridge-PS4-1.2.0-up-to-13.52.pkg"),
                Ps4AppEntry("xcloud4ps4", "XCloud4 — Xbox Cloud Gaming", "عميل بث Xbox Cloud Gaming على PS4. يتطلب اشتراك Game Pass Ultimate صالحاً واتصالاً سريعاً؛ ليس تابعاً لمايكروسوفت أو سوني. إصدار Beta.", "مشغلات", "v1.3.0-beta", 18219008L, "", "https://github.com/asp11edgr/XCloud4/releases/download/v1.3.0-beta/XCloud4-1.3.0-beta-publico.pkg"),
                Ps4AppEntry("ioquake3q00", "ioQuake3 — Package Variant 00", "حزمة ioQuake3 بمعرّف تثبيت QUAK03000. نسخة تثبيت منفصلة من نفس المنفذ؛ تتطلب ملفات اللعبة الأصلية.", "ألعاب وبث", "v1.8", 13762560L, "", "https://github.com/Mayo1970/ioQuake3-PS4/releases/download/1.8/IV0000-QUAK03000_00-IOQ3PS4PORT00000.pkg"),
                Ps4AppEntry("ioquake3q01", "ioQuake3 — Package Variant 01", "حزمة ioQuake3 بمعرّف تثبيت QUAK03001. نسخة منفصلة من نفس المنفذ؛ تتطلب ملفات اللعبة الأصلية.", "ألعاب وبث", "v1.8", 13762560L, "", "https://github.com/Mayo1970/ioQuake3-PS4/releases/download/1.8/IV0000-QUAK03001_00-IOQ3PS4PORT00000.pkg"),
                Ps4AppEntry("ioquake3q02", "ioQuake3 — Package Variant 02", "حزمة ioQuake3 بمعرّف تثبيت QUAK03002. نسخة منفصلة من نفس المنفذ؛ تتطلب ملفات اللعبة الأصلية.", "ألعاب وبث", "v1.8", 13762560L, "", "https://github.com/Mayo1970/ioQuake3-PS4/releases/download/1.8/IV0000-QUAK03002_00-IOQ3PS4PORT00000.pkg"),
                Ps4AppEntry("ioquake3q03", "ioQuake3 — Package Variant 03", "حزمة ioQuake3 بمعرّف تثبيت QUAK03003. نسخة منفصلة من نفس المنفذ؛ تتطلب ملفات اللعبة الأصلية.", "ألعاب وبث", "v1.8", 13107200L, "", "https://github.com/Mayo1970/ioQuake3-PS4/releases/download/1.8/IV0000-QUAK03003_00-IOQ3PS4PORT00000.pkg"),
                Ps4AppEntry("ioquake3q04", "ioQuake3 — Package Variant 04", "حزمة ioQuake3 بمعرّف تثبيت QUAK03004. نسخة منفصلة من نفس المنفذ؛ تتطلب ملفات اللعبة الأصلية.", "ألعاب وبث", "v1.8", 13762560L, "", "https://github.com/Mayo1970/ioQuake3-PS4/releases/download/1.8/IV0000-QUAK03004_00-IOQ3PS4PORT00000.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id }) { result.add(app); changed = true }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave18_20261228", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave19_20261228", false)) {
            val newApps = listOf(
                Ps4AppEntry("nexox4", "Nexo X4 — Xbox Cloud Gaming", "عميل مستقل لبث Xbox Cloud Gaming على PS4 معدل. يتطلب اشتراك Game Pass Ultimate صالحاً واتصالاً مستقراً؛ لا يتضمن اشتراكاً ولا يرتبط رسمياً بمايكروسوفت.", "مشغلات", "v0.2.2", 13565952L, "", "https://github.com/giruai/nexo-x4/releases/download/v0.2.2/Nexo-X4-v0.2.2-ps4.pkg"),
                Ps4AppEntry("jkiv", "JKIV — GTA IV / Vice City Nextgen", "مشغل تجريبي لتشغيل نسخ PC من GTA IV وVice City Nextgen على PS4 عبر Wine وDXVK. الحزمة ضخمة (نحو 889MB) وتتطلب ملفات الألعاب الأصلية؛ الأداء والتوافق غير مضمونين.", "ألعاب وبث", "v1.00", 888995840L, "", "https://github.com/Salru13/JKIV/releases/download/v1.00/JKIV-1.00.pkg"),
                Ps4AppEntry("shatteredpixel", "Shattered Pixel Dungeon", "نسخة PS4 أصلية من لعبة Shattered Pixel Dungeon مع دعم يد DualShock 4 ودقة 1080p. لعبة مستقلة؛ تحقق من متطلبات الإصدار قبل التثبيت.", "ألعاب وبث", "v01.03", 111804416L, "", "https://github.com/iHaiDeeZ/shattered-pixel-dungeon-ps4/releases/download/v01.03/ShatteredPixelDungeon-v01.03.pkg")
            )
            var changed = false
            newApps.forEach { app -> if (result.none { it.id == app.id }) { result.add(app); changed = true } }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave19_20261228", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave20_20261228", false)) {
            val newApps = listOf(
                Ps4AppEntry("hypnotic", "HYPNOTIC Music Player", "مشغل موسيقى USB بصيغ WAV وMP3 وFLAC وOgg مع مؤثرات بصرية كثيرة. إصدار تطويري وقد يتعطل عند الإغلاق؛ أغلقه قبل التحديث.", "مشغلات", "v1.11", 0L, "", "https://store.brewology.com/dl/29518/HYPNOTIC-1.11.pkg"),
                Ps4AppEntry("stremio_unofficial", "Stremio Unofficial", "نسخة Stremio غير رسمية لتسجيل الدخول وتشغيل إضافاتك ومصادرك. تحتاج حساب Stremio وإضافاتك الخاصة؛ المطور أبلغ عن اختبارها على Firmware 13.52.", "مشغلات", "v1.03", 0L, "", "https://store.brewology.com/dl/6323/Stremio-PS4-v1.03.pkg"),
                Ps4AppEntry("stremio_nativo", "Stremio Nativo", "نسخة مبكرة من Stremio؛ تسجيل الدخول والإضافات تعمل لكن تشغيل الفيديو ما زال غير مكتمل ومحدوداً. تجريبية وليست بديلاً مستقراً.", "مشغلات", "v0.5.0", 0L, "", "https://store.brewology.com/dl/5904/Stremio-PS4-0.5.0.pkg"),
                Ps4AppEntry("cyrene_launcher", "Cyrene Launcher", "مشغل Minecraft Java مع تسجيل Microsoft وإدارة نسخ Fabric وForge وModrinth. المشروع مؤرشف ويتطلب حساباً يملك Minecraft Java؛ لا يضمن الأداء.", "ألعاب وبث", "v1.03", 0L, "", "https://store.brewology.com/dl/6052/Cyrene-Launcher-01.03.pkg"),
                Ps4AppEntry("bluetooth_audio_275", "Bluetooth Audio 2.7.5", "إرسال صوت الألعاب إلى سماعات Bluetooth عبر بلوتوث الجهاز نفسه. إصدار تجريبي مخصص حصرياً لـFirmware 13.52؛ لا تستخدمه على إصدار آخر.", "أدوات", "v2.7.5", 0L, "", "https://store.brewology.com/dl/6598/Bluetooth-Audio-2.7.5.pkg"),
                Ps4AppEntry("screen_mirroring", "The Screen Mirroring", "استقبال بث شاشة هاتف Android أو كمبيوتر Windows على التلفاز عبر PS4 والشبكة المحلية. تحتاج تطبيق الإرسال على الجهاز الآخر؛ البث غير مشفر داخل الشبكة.", "مشغلات", "v1.2", 0L, "", "https://store.brewology.com/dl/6596/TheScreenMirroring.pkg"),
                Ps4AppEntry("procon", "ProCon Controller Mapper", "إضافة GoldHEN لتحويل وحدات تحكم USB ولوحة المفاتيح والفأرة إلى مدخلات DualShock 4. تجريبية؛ يلزم إبقاء يد DualShock 4 متصلة، وبعض الأجهزة غير مختبرة.", "أدوات", "v0.3-hotfix", 0L, "", "https://store.brewology.com/dl/6218/ProCon-0.3-hotfix.pkg"),
                Ps4AppEntry("goldhen_plugin_manager", "GoldHEN Plugin Manager", "إدارة إضافات GoldHEN العامة والخاصة بكل لعبة من واجهة سهلة، مع إعدادات لبعض الإضافات. يتطلب GoldHEN 2.4b18 أو أحدث ومحمّل الإضافات.", "أدوات", "v1.1.1", 0L, "", "https://store.brewology.com/dl/6127/goldhen-plugin-manager-v1.1.1.pkg"),
                Ps4AppEntry("dropbear_ssh", "Dropbear SSH Server", "خادم SSH تجريبي للوصول إلى PS4 عبر الشبكة على المنفذ 2222. تحذير أمني مهم: الإصدار يستخدم root/root افتراضياً؛ شغّله فقط على شبكة محلية موثوقة ولا تفتح المنفذ للإنترنت.", "أدوات", "v1.07-build57", 0L, "", "https://store.brewology.com/dl/6359/IV0000-BREW00010_00-DROPBEARSSH00000.pkg"),
                Ps4AppEntry("ps4upload_direkt", "PS4Upload Direkt", "رفع ملفات PKG من متصفح الهاتف إلى PS4 عبر رمز PIN ثم محاولة تثبيتها تلقائياً. لم يؤكد المطور نجاح التثبيت على جهاز PS4 فعلي؛ اعتبره تجريبياً.", "أدوات", "v0.5.3", 0L, "", "https://store.brewology.com/dl/19619/PS4Upload-Direkt-BREW00090.pkg"),
                Ps4AppEntry("pcmanfm_ps4", "PCManFM-PS4", "مدير ملفات متقدم للـPS4 بتبويبات ونافذتين وشجرة مجلدات ونسخ ونقل وحذف في الخلفية. تعليمات المطور تتضمن Firmware 13.52 مع GoldHEN.", "أدوات", "v01.16", 0L, "", "https://store.brewology.com/dl/16639/PCManFM-PS4-v01.16.pkg"),
                Ps4AppEntry("game_language", "Game Language", "تحديد لغة تشغيل الألعاب حسب المنطقة، مع إعدادات لكل منطقة عبر إضافة GoldHEN. يلزم تفعيل Plugin Loader في GoldHEN؛ اللغة المطلوبة يجب أن تكون موجودة داخل اللعبة.", "أدوات", "v1.00", 0L, "", "https://store.brewology.com/dl/16449/GameLanguage-v01.00.pkg"),
                Ps4AppEntry("control4free", "Control4Free", "استخدام متصفح الهاتف أو الكمبيوتر كأربع أيدي تحكم افتراضية DualShock 4 عبر الشبكة. يحتاج GoldHEN 2.4b18.10 أو أحدث وPayLoader Server؛ لا تفعّل معه إضافات تحكم متعارضة.", "أدوات", "v1.3.1", 0L, "", "https://store.brewology.com/dl/6271/Control4Free-1.3.1.pkg"),
                Ps4AppEntry("ps4_hdd_tools", "PS4 HDD Tools", "قراءة حالة SMART وفحص سطحي للقرص الداخلي وUSB دون الكتابة عليه. قد يبطئ الجهاز أثناء الفحص؛ توجد ملاحظة من المطور أن إصلاحاً أحدث لم يصدر بعد.", "أدوات", "v1.3.2.5", 0L, "", "https://store.brewology.com/dl/16454/IV0000-BREW00089_00-PS4HDDTOOLS00000.pkg"),
                Ps4AppEntry("sponsorblock_installer", "SponsorBlock Installer", "مثبّت إضافة حجب الإعلانات وتخطي المقاطع الدعائية في YouTube على PS4. يتطلب تطبيق YouTube 02.32 بمعرّف CUSA01015 وGoldHEN Plugin Loader.", "أدوات", "v1.0.0", 0L, "", "https://store.brewology.com/dl/16508/IV0000-YTSB42069_00-SPONSORBLK000000.pkg"),
                Ps4AppEntry("micropython_ps4", "MicroPython for PS4", "بيئة MicroPython تجريبية على PS4 تفتح موجه أوامر شبكياً على المنفذ 9025. الإصدار الأول محدود الذاكرة ولا يوفر وصولاً للملفات أو واجهة رسومية.", "أدوات", "v0.0.1", 0L, "", "https://store.brewology.com/dl/16496/IV0000-BREW00053_00-MICROPYTHON00000.pkg"),
                Ps4AppEntry("orbisftp", "OrbisFTP", "خادم FTP يعمل في الخلفية بعد مغادرة التطبيق. إصدار قديم ومؤرشف؛ استخدمه فقط إذا كنت تحتاج استمرار FTP بالخلفية.", "أدوات", "v1.0", 0L, "", "https://store.brewology.com/dl/6321/IV0000-OFTP00000_00-FTPINSTALLR00000.pkg"),
                Ps4AppEntry("ps4load", "PS4Load", "أداة للمطورين لإرسال eboot.bin أو ملف ZIP من الكمبيوتر إلى PS4 عبر الشبكة وتشغيله أو فكّه. ليست أداة تثبيت ألعاب للمستخدم العادي.", "أدوات", "v0.5.0", 0L, "", "https://store.brewology.com/dl/5928/IV0000-LOAD00044_00-SDL2GLES20000000.pkg"),
                Ps4AppEntry("payload_guest", "Payload Guest", "قائمة لتشغيل ملفات Payload بصيغة BIN الموجودة على القرص الداخلي أو USB. يتطلب ملفات payload مناسبة؛ لا يحتوي على GoldHEN أو payloads تجارية مدمجة.", "أدوات", "v0.98", 0L, "", "https://store.brewology.com/dl/5883/IV0000-AZIF00003_00-PAYLOADGUEST0000.pkg"),
                Ps4AppEntry("remote_package_installer", "Remote Package Installer Classic", "مثبّت حزم PKG عبر الشبكة على المنفذ 12800. إصدار كلاسيكي؛ لا تشغّله في الجلسة نفسها مع النسخة الأصلية المتعارضة على المنفذ ذاته.", "أدوات", "v1.0", 0L, "", "https://store.brewology.com/dl/5903/IV0000-KPBR01111_00-AAAAAAAAAAAAAAAA.pkg"),
                Ps4AppEntry("ps4_vibe", "PS4 Vibe", "أداة بسيطة لاختبار اهتزاز يد التحكم DualShock 4. إصدار قديم من 2021 لكنه مفيد لفحص محرك الاهتزاز.", "أدوات", "v1.02", 0L, "", "https://store.brewology.com/dl/5886/IV0000-AZIF00001_00-PS4VIBE000000000.pkg"),
                Ps4AppEntry("turbodl", "TurboDL", "مدير تنزيلات خلفي يدعم الاستئناف بعد إعادة التشغيل ولوحة تحكم ويب وتثبيت PKG تلقائياً. يحتاج GoldHEN؛ بعد إعادة التشغيل افتحه لإعادة تشغيل الخدمة.", "أدوات", "v1.0.0", 0L, "", "https://store.brewology.com/dl/16578/TurboDL-1.0.0.pkg"),
                Ps4AppEntry("orbis_eden", "Orbis Eden", "محاكي Nintendo Switch تجريبي موجّه إلى PS4 Pro. الأداء غير كافٍ لتشغيل الألعاب بسلاسة، ويتطلب مفاتيح وFirmware وألعاباً من جهاز Switch تملكه؛ ليس محاكياً جاهزاً للألعاب.", "محاكيات", "2026-11-25", 0L, "", "https://store.brewology.com/dl/28334/IV0000-EDPS00001_00-EDENPS4000000000.pkg"),
                Ps4AppEntry("gb_jit", "GB-JIT", "محاكي Game Boy الأصلي مع حفظ الحالات وأربع لوحات ألوان وتسريع 4x. تحتاج ملفات ألعاب GB الخاصة بك؛ لا يحتاج BIOS خارجي.", "محاكيات", "v1.0.0", 0L, "", "https://store.brewology.com/dl/19618/PS4-GB-JIT-v01.06.pkg"),
                Ps4AppEntry("ppsspp_ps4", "PPSSPP for PS4", "محاكي PSP مبني بإصدار PPSSPP 1.20.4 مع Vulkan. نسخة ما قبل الإصدار؛ ضع ألعاب PSP التي تملكها على USB أو التخزين الداخلي.", "محاكيات", "v0.3-a50bb197", 0L, "", "https://store.brewology.com/dl/16632/IV0000-PPSS00001_00-PPSSPPHOMEBREW00.pkg"),
                Ps4AppEntry("flycast_ps4", "Flycast for PS4", "محاكي Dreamcast وNaomi وAtomiswave مع Vulkan. لا يحتوي على ألعاب؛ بعض أنظمة Naomi وAtomiswave تحتاج ملفات نظام من جهازك الأصلي.", "محاكيات", "v0.2-7adbf3ca", 0L, "", "https://store.brewology.com/dl/16493/IV0000-FLYH00001_00-FLYCAST000000000.pkg"),
                Ps4AppEntry("scummvm_ps4", "ScummVM for PS4", "محاكي ألعاب المغامرات الكلاسيكية Point-and-Click مع دعم يد التحكم والفأرة USB. إصدار Release Candidate؛ ملفات الألعاب وROMs الصوتية غير مرفقة.", "محاكيات", "2026.4.0-rc2", 0L, "", "https://store.brewology.com/dl/16502/ScummVM-PS4-2026.4.0-RC2.pkg"),
                Ps4AppEntry("resonance_ps4", "Resonance", "مشغل ومحاكي Dreamcast وNaomi وAtomiswave مبني على Flycast مع مكتبة ألعاب وتصحيحات شاشة عريضة. يتطلب ملفات ألعابك؛ بعض ملفات أنظمة الأركيد يجب استخراجها من جهازك.", "محاكيات", "v01.41", 0L, "", "https://store.brewology.com/dl/6210/Resonance-v01.41.pkg"),
                Ps4AppEntry("crema_wiiu", "Crema Wii U Emulator", "محاكي Wii U مبني على Cemu مع دعم يد DualShock 4 وشاشة GamePad افتراضية. تجريبي وثقيل؛ يحتاج ألعابك وملفات نظامك، وبعض الألعاب قد تتوقف أو تعمل ببطء.", "محاكيات", "v03.30", 0L, "", "https://store.brewology.com/dl/6169/Crema-v03.30.pkg"),
                Ps4AppEntry("eden4_switch", "Eden4 Switch Emulator", "منفذ تجريبي لمحاكي Eden على PS4؛ عدد قليل من الألعاب جُرّب ومعظمها بطيء وقد يتعطل. يحتاج مفاتيح وFirmware وألعاب Switch الخاصة بك؛ وضع Pro غير مدعوم حسب المطور.", "محاكيات", "v1.0.0-experimental", 0L, "", "https://store.brewology.com/dl/16565/Eden4-01.00.pkg"),
                Ps4AppEntry("r2retro", "R2RETRO", "واجهة محاكيات N64 وGame Boy وGBC وGBA وNES وSNES مع مكتبة XMB وحفظ حالات. تجريبي؛ لا يتضمن ROMs، وأداء N64 غير مضمون.", "محاكيات", "v0.5.13", 0L, "", "https://store.brewology.com/dl/6344/R2RETRO-v0.5.13-installer-fix.pkg"),
                Ps4AppEntry("psydoom", "PsyDoom", "منفذ PS4 للعبتي PlayStation Doom وFinal Doom باستخدام ملفات القرص الأصلية CUE وBIN. أفاد مستخدم بتشغيل إصدار 0.02 على Firmware 13.52؛ بقية الإصدارات غير مؤكدة.", "ألعاب وبث", "v0.02", 0L, "", "https://store.brewology.com/dl/16628/PsyDoom-PS4-0.02.pkg"),
                Ps4AppEntry("doom3_ps4", "Doom 3 Playable Alpha", "منفذ تجريبي لمحرك Doom 3 مع تحكم وصوت. الحزمة لا تحتوي على ملفات اللعبة؛ تحتاج ملفات Doom 3 الأصلية من نسخة الكمبيوتر، ونسخة BFG غير مدعومة.", "ألعاب وبث", "v0.18.0", 0L, "", "https://store.brewology.com/dl/16492/Doom3-PS4-Playable-Alpha-0.18.pkg"),
                Ps4AppEntry("ao_oni", "Ao Oni PS4", "لعبة رعب مجانية من نوع RPG Maker XP بمنفذ أصلي للـPS4 مع حفظ سريع. تتطلب GoldHEN؛ المطور يذكر دعم 720p و1080p و4K على PS4 Pro.", "ألعاب وبث", "v1.0.0", 0L, "", "https://store.brewology.com/dl/15785/IV0000-AONI00001_00-AOONIPS4PORT0000.pkg"),
                Ps4AppEntry("ao_oni_ksofccs", "Ao Oni PS4 — English Edition", "نسخة Ao Oni مستقلة من مطور آخر، حزمة باللغة الإنجليزية مع نسخ لغات أخرى منفصلة. اختر هذه النسخة إذا أردت اللغة الإنجليزية؛ لا تثبت نسخ اللغات فوق بعضها دون مراجعة Title ID.", "ألعاب وبث", "v1.0.0", 0L, "", "https://store.brewology.com/dl/16515/AoOni-PS4-v1.0-English.pkg"),
                Ps4AppEntry("fallout2_ce", "Fallout 2 Community Edition", "محرك Fallout 2 Community Edition مع تحكم DualShock 4. الحزمة تحتوي المحرك فقط؛ يجب توفير ملفات اللعبة الأصلية وملفات CE بنفسك.", "ألعاب وبث", "build-20", 0L, "", "https://store.brewology.com/dl/6544/IV0001-FALL20002_00-FALL200020100000.pkg"),
                Ps4AppEntry("serious_sam_radv", "Serious Sam RADV — First Encounter", "منفذ Serious Sam Classic: The First Encounter برسوم Vulkan عبر RADV. الحزمة لا تتضمن ملفات اللعبة؛ تحتاج نسخة Serious Sam Classic الأصلية، ولا تعمل نسخ HD أو Fusion.", "ألعاب وبث", "v1.0.0", 0L, "", "https://store.brewology.com/dl/16513/IV0000-SSAM00001_00-SERIOUSSAMTFE001.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id }) { result.add(app); changed = true }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave20_20261228", true).apply()
            if (changed) savePs4Apps(result)
        }
        if (!catalogPrefs.getBoolean("ps4_catalog_wave21_20261228", false)) {
            val newApps = listOf(
                Ps4AppEntry("claudeps4", "Claude for PS4", "عميل Claude غير رسمي على PS4 مع واجهة للتلفاز والهاتف، وأدوات لإدارة التخزين ونسخ الحفظ وتثبيت PKG وإدارة إضافات GoldHEN. يحتاج تسجيل دخول Claude؛ استخدام API key قد يترتب عليه دفع حسب الاستهلاك، وبعض وظائف الربط تحتاج كمبيوتر على الشبكة. راجع الأذونات قبل السماح بالتغييرات.", "أدوات", "v01.26", 0L, "", "https://store.brewology.com/dl/16442/IV0000-CLDE00001_00-CLAUDEFORPS40000.pkg"),
                Ps4AppEntry("xscreensaver", "XScreenSaver", "مجموعة شاشات توقف مرئية من مشروع XScreenSaver، بمنفذ أصلي لجهاز PS4. لا تحتاج ملفات ألعاب أو خادم خارجي؛ تتطلب بيئة GoldHEN لتثبيت PKG.", "أخرى", "v0.3", 0L, "", "https://store.brewology.com/dl/16569/IV0000-BGEN00072_00-SCREENSAVERPS400.pkg"),
                Ps4AppEntry("dolbytruehd", "Dolby TrueHD Decoder", "يفك صوت Dolby TrueHD إلى PCM باستخدام مفكك PS4 الداخلي. يستقبل المسار الصوتي عبر الشبكة من كمبيوتر على UDP 7721؛ يحتاج ffmpeg على الكمبيوتر وإعداداً يدوياً، وليس مشغلاً مستقلاً لكل ملفات الصوت.", "مشغلات", "v1.0.1", 0L, "", "https://store.brewology.com/dl/16570/IV0000-BREW03085_00-DOLBYTRUEHDDEC00.pkg")
            )
            var changed = false
            newApps.forEach { app ->
                if (result.none { it.id == app.id || it.name.equals(app.name, ignoreCase = true) }) {
                    result.add(app)
                    changed = true
                }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_wave21_20261228", true).apply()
            if (changed) savePs4Apps(result)
        }
        // One-time migration: discard catalogue sizes that were embedded as estimates.
        // Resolve each downloadable PKG size from the actual HTTP resource instead.
        if (!catalogPrefs.getBoolean("ps4_catalog_verified_sizes_v1", false)) {
            var sizesChanged = false
            for (index in result.indices) {
                val entry = result[index]
                if (entry.url.startsWith("http", true) && !isPs4AppSourceOnly(entry) && entry.size != 0L) {
                    result[index] = entry.copy(size = 0L)
                    sizesChanged = true
                }
            }
            catalogPrefs.edit().putBoolean("ps4_catalog_verified_sizes_v1", true).apply()
            if (sizesChanged) savePs4Apps(result)
        }
        return result
    }

    @Volatile private var catalogRefreshRunning = false
    @Volatile private var lastCatalogRefreshAt = 0L

    private fun refreshPs4AppCatalog(force: Boolean = false) {
        val now = System.currentTimeMillis()
        val catalogPrefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val lastSavedRefresh = catalogPrefs.getLong("ps4_catalog_last_refresh", 0L)
        val lastRefresh = maxOf(lastCatalogRefreshAt, lastSavedRefresh)
        if (catalogRefreshRunning || (!force && now - lastRefresh < TimeUnit.HOURS.toMillis(6))) return
        catalogRefreshRunning = true
        Thread {
            try {
                val repos = linkedMapOf(
                    "apollo" to "bucanero/apollo-ps4",
                    "sspi" to "Xyhlo/SSPI",
                    "orbiskit" to "hiya1985/OrbisKit",
                    "ps4hub" to "laroping/ps4hub",
                    "ps4cheats" to "bucanero/PS4CheatsManager",
                    "ps4store" to "LightningMods/PS4-Store",
                    "orbisfox" to "Wkrotik/OrbisFox",
                    "ezremote" to "cy33hc/ps4-ezremote-client",
                    "fpkgi" to "jw-notes/FPKGiPLUS-PS4",
                    "onefamily" to "ChiricoG/OneFamily",
                    "ytadblock" to "FourZeroCode/PS4-YT-AdBlock-SponsorBlock-Installer",
                    "ps4iptv" to "realityofai32-stack/PS4-IPTV-STREMIO",
                    "playfin" to "LowganDev/PlayfinPS4",
                    "librarian" to "jw-notes/Librarian",
                    "savevault" to "jessyclement2026/SaveVault-PS4",
                    "ps4ambilight" to "mitchshimy/PS4-Ambilight",
                    "jellyfinps4" to "jw-notes/JellyFin-PS4",
                    "switchfin" to "dragonflylee/switchfin",
                    "jtplay" to "ps4-homebrew-dev/jtplay",
                    "moonlightmp" to "natkokrasevac/moonlight-mp-ps4",
                    "hearbridge" to "X-F1REBALL-X/HearBridge-PS4",
                    "sleepless" to "reintse/sleepless",
                    "orbit" to "C2V4ZA/ORBIT",
                    "tvhp" to "ps4-homebrew-dev/tvhp",
                    "rommps" to "s0liton/romm-sync-ps4",
                    "orbisrpc" to "SirHumza/orbisRPC",
                    "emusuni" to "arturofuentes1988/EmuSuNi",
                    "ps4sx2" to "Phoenixx1202/PS4SX2",
                    "rpcs3ps4" to "RoberixStudios/rpcs3-port-for-ps4",
                    "mundocraft" to "giruai/mundocraft-ps4",
                    "orbiscast" to "thedavidweng/orbiscast",
                    "devilutionx" to "diasurgical/DevilutionX",
                    "fallout2ce" to "jaca772/fallout2-ce-ps4",
                    "sonic3air" to "orbis-ports/sonic3air",
                    "dolphinps4" to "iHaiDeeZ/DolphinPS4",
                    "retroarchv" to "orbis-ports/RetroArch",
                    "darkcloudchronicle" to "odiecay/chronicle-ps4",
                    "opengothic" to "orbis-ports/OpenGothic",
                    "ioquake3" to "Mayo1970/ioQuake3-PS4",
                    "gmca" to "thcolin/gamepad-media-center-aggregator",
                    "fpkginative" to "Unrealisedd/FPKGi-OpenOrbis",
                    "ps4packagelink" to "Ninedark9/PS4PackageLink",
                    "picoplay" to "birth1mark/picoplay-ps4",
                    "orbiswin" to "plastikman/orbis-win",
                    "sohps4" to "alechurri/shipofharkinian-ps4",
                    "2ship2harkinian" to "alechurri/2ship2harkinian-ps4",
                    "sohvulkan" to "gatnooro/Ship-of-harkinian-Vulkan-ps4",
                    "ps4mountpanel" to "Vld439/PS4Mount-PS4",
                    "orbisdesk" to "jl-casella/OrbisDesk",
                    "wineps4" to "iHaiDeeZ/WinePS4",
                    "pcps4" to "Skysbed/PCPS4",
                    "touhou06" to "EmiiBytee/Touhou-PS4",
                    "mkxpzps4" to "igi4474/mkxp-z-ps4",
                    "funkinnative" to "KSOFCCS/FunkinNative",
                    "np2kaips4" to "EmiiBytee/np2kai-ps4",
                    "avpps4" to "NichlasEk/AVP-PS4",
                    "umgps4" to "narezy/UMG",
                    "portisstore" to "PortIS4/PortIS-Store",
                    "playtimeguard" to "hmz4z/ps4-playtime-guard",
                    "playtubekids" to "kidseib/PlaytubePS4-kidsyoutube",
                    "calizaps4" to "felipebasurto/caliza",
                    "v7playerlite" to "realityofai32-stack/PS4-IPTV-STREMIO",
                    "xcloud4ps4" to "asp11edgr/XCloud4",
                    "nexox4" to "giruai/nexo-x4",
                    "jkiv" to "Salru13/JKIV",
                    "shatteredpixel" to "iHaiDeeZ/shattered-pixel-dungeon-ps4",
                    "ioquake3q00" to "Mayo1970/ioQuake3-PS4",
                    "vcfg" to "vcfg-labs/vcfg"
                )
                val current = loadPs4Apps().toMutableList()
                for ((id, repository) in repos) {
                    var connection: HttpURLConnection? = null
                    try {
                        connection = DnsFallbackHttp.open(
                            URL("https://api.github.com/repos/" + repository + "/releases?per_page=20"), "GET",
                            mapOf("Accept" to "application/vnd.github+json", "User-Agent" to "PS4-Transfer-Pro/1.0"), 7000, 9000
                        )
                        if (connection.responseCode !in 200..299) continue
                        val releases = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONArray(it.readText()) }
                        var chosenRelease: JSONObject? = null
                        var chosenAsset: JSONObject? = null
                        for (i in 0 until releases.length()) {
                            val release = releases.optJSONObject(i) ?: continue
                            if (release.optBoolean("draft", false)) continue
                            val assets = release.optJSONArray("assets") ?: continue
                            for (j in 0 until assets.length()) {
                                val candidate = assets.optJSONObject(j) ?: continue
                                if (candidate.optString("name").endsWith(".pkg", true)) {
                                    chosenRelease = release
                                    chosenAsset = candidate
                                    break
                                }
                            }
                            if (chosenAsset != null) break
                        }
                        val release = chosenRelease ?: continue
                        val asset = chosenAsset ?: continue
                        val index = current.indexOfFirst { it.id == id }
                        if (index >= 0) {
                            val old = current[index]
                            current[index] = old.copy(
                                version = release.optString("tag_name", old.version),
                                size = asset.optLong("size", old.size),
                                url = asset.optString("browser_download_url", old.url),
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                    } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
                    } finally {
                        connection?.disconnect()
                    }
                }
                savePs4Apps(current)
                lastCatalogRefreshAt = System.currentTimeMillis()
                catalogPrefs.edit().putLong("ps4_catalog_last_refresh", lastCatalogRefreshAt).apply()
                runOnUiThread {
                    if (::ps4AppsBox.isInitialized && pages.getOrNull(4)?.parent?.let { (it as View).visibility == View.VISIBLE } == true) renderPs4Apps()
                }
            } finally {
                catalogRefreshRunning = false
            }
        }.start()
    }

    private fun savePs4Apps(items: List<Ps4AppEntry>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().put("id", item.id).put("name", item.name).put("description", item.description)
                .put("category", item.category).put("version", item.version).put("size", item.size)
                .put("uri", item.uri).put("url", item.url).put("updatedAt", item.updatedAt))
        }
        getSharedPreferences("ps4", MODE_PRIVATE).edit().putString("ps4_app_library", array.toString()).apply()
    }

    private fun loadPs4AppCover(appId: String, target: ImageView) {
        val urls = mapOf(
            "apollo" to "https://raw.githubusercontent.com/bucanero/apollo-ps4/main/sce_sys/icon0.png",
            "sspi" to "https://raw.githubusercontent.com/Xyhlo/SSPI/main/docs/banner.png",
            "orbiskit" to "https://raw.githubusercontent.com/hiya1985/OrbisKit/main/sce_sys/icon0.png",
            "ps4hub" to "https://raw.githubusercontent.com/laroping/ps4hub/main/media/ps4hub.png",
            "orbisfox" to "https://raw.githubusercontent.com/Wkrotik/OrbisFox/main/assets/icon.jpg",
            "ps4store" to "https://raw.githubusercontent.com/LightningMods/PS4-Store/master/App%20Media-Assets/sce_sys/icon0.png",
            "ps4cheats" to "https://raw.githubusercontent.com/bucanero/PS4CheatsManager/main/assets/images/cheat.png",
            "ezremote" to "https://store.brewology.com/v2/shots/ps4/383/icon-df543f0f349a.png",
            "onefamily" to "https://store.brewology.com/v2/shots/ps4/447/icon-e2ef3f05d4b8.png",
            "fpkgi" to "https://store.brewology.com/v2/shots/ps4/5566/icon-9a4a5e996b32.png",
            "ytadblock" to "https://store.brewology.com/v2/shots/ps4/5118/icon-27a5fcbb3a22.png",
            "ps4plugins" to "https://store.brewology.com/v2/shots/ps4/5131/icon-2b88c7e2e072.png",
            "homeeditor" to "https://store.brewology.com/v2/shots/ps4/5166/icon-a0c5690d7250.png",
            "internalpkg" to "https://store.brewology.com/v2/shots/ps4/5115/icon-dc735fe302ab.png",
            "storm" to "https://store.brewology.com/v2/shots/ps4/432/icon-1bee2ff005f9.png",
            "playtube" to "https://store.brewology.com/v2/shots/ps4/5039/icon-504b095b0e7b.png",
            "btaudio4" to "https://store.brewology.com/v2/shots/ps4/5116/icon-dd4db9dcada5.png",
            "fournaise" to "https://store.brewology.com/v2/shots/ps4/8104/icon-7c5de098a5f8.png",
            "pkgmerger" to "https://store.brewology.com/v2/shots/ps4/7836/icon-67f548d69c5e.png",
            "p2ps" to "https://store.brewology.com/v2/shots/ps4/5137/icon-174eea0ff88b.png",
            "apollo" to "https://store.brewology.com/v2/shots/ps4/380/icon-ddbd9b0b9724.png",
            "ps4mtp" to "https://store.brewology.com/v2/shots/ps4/421/icon-55a577d1e76f.png",
            "rpingen" to "https://store.brewology.com/v2/shots/ps4/373/icon-e0096d47731a.png",
            "savesigner" to "https://store.brewology.com/v2/shots/ps4/5161/icon-c447df9173d0.png",
            "goldhencheats" to "https://raw.githubusercontent.com/GoldHEN/GoldHEN_Cheat_Manager/main/sce_sys/icon0.png",
            "itemzflow" to "https://raw.githubusercontent.com/LightningMods/Itemzflow/main/App-Media-Assets/sce_sys/icon0.png",
            "ps4xplorer" to "https://raw.githubusercontent.com/Lapy055/PS4-Xplorer/master/Assets/Imagenes/Icono.png",
            "ps4iptv" to "https://store.brewology.com/v2/shots/ps4/431/icon-ab1684de74fa.png",
            "playfin" to "https://store.brewology.com/v2/shots/ps4/412/icon-5ef5cef80c61.png",
            "librarian" to "https://store.brewology.com/v2/shots/ps4/5036/icon-8bf6e2091a12.png",
            "savevault" to "https://store.brewology.com/v2/shots/ps4/5594/icon-2b619e4119f7.png",
            "ps4ambilight" to "https://store.brewology.com/v2/shots/ps4/451/icon-f343bc0a20d3.png",
            "jellyfinps4" to "https://store.brewology.com/v2/shots/ps4/410/icon-da766eb66e56.png",
            "switchfin" to "https://store.brewology.com/v2/shots/ps4/389/icon-476f9d5094eb.png",
            "jtplay" to "https://store.brewology.com/v2/shots/ps4/427/icon-723d3b54e0e0.png",
            "moonlightmp" to "https://store.brewology.com/v2/shots/ps4/5145/icon-919692e0ee60.png",
            "hearbridge" to "https://store.brewology.com/v2/shots/ps4/444/icon-72ca0f39735d.png",
            "sleepless" to "https://store.brewology.com/v2/shots/ps4/7869/icon-349127dac322.png",
            "orbit" to "https://store.brewology.com/v2/shots/ps4/7739/icon-5e5bebf7f7f0.png",
            "tvhp" to "https://store.brewology.com/v2/shots/ps4/428/icon-b7a409c3575f.png",
            "orbisrpc" to "https://store.brewology.com/v2/shots/ps4/438/icon-9175c8bdf869.png",
            "emusuni" to "https://store.brewology.com/v2/shots/ps4/375/icon-60b085347b66.png",
            "ps4sx2" to "https://store.brewology.com/v2/shots/ps4/5129/icon-3f31610e7a5e.png",
            "rpcs3ps4" to "https://store.brewology.com/v2/shots/ps4/5172/icon-e06573ed6b54.png",
            "mundocraft" to "https://store.brewology.com/v2/shots/ps4/395/icon-4f84ca212958.png",
            "harissa64" to "https://store.brewology.com/v2/shots/ps4/5126/icon-83dec110e9fe.png",
            "nps64" to "https://store.brewology.com/v2/shots/ps4/5168/icon-c7c6c330032c.png",
            "duckstation" to "https://store.brewology.com/v2/shots/ps4/5110/icon-fe77ca45b7d5.png",
            "ps4cloudsave" to "https://store.brewology.com/v2/shots/ps4/5141/icon-1835cad40530.png",
            "ps4hddtools" to "https://store.brewology.com/v2/shots/ps4/5112/icon-d2af0499ee38.png",
            "wiliwili" to "https://store.brewology.com/v2/shots/ps4/446/icon-7398f658f03a.png",
            "ps4webaudio" to "https://store.brewology.com/v2/shots/ps4/5114/icon-6f50a783cd70.png",
            "moonlightpro" to "https://store.brewology.com/v2/shots/ps4/5160/icon-af1b83642594.png",
            "ps4torrent" to "https://store.brewology.com/v2/shots/ps4/436/icon-5a9ff3526c80.png",
            "ps4airplay" to "https://store.brewology.com/v2/shots/ps4/5149/icon-24cbff65ac44.png",
            "scratcheverywhere" to "https://store.brewology.com/v2/shots/ps4/435/icon-7d1222eb11f7.png",
            "sysdvr" to "https://store.brewology.com/v2/shots/ps4/376/icon-325792744c86.png",
            "stremiops4" to "https://store.brewology.com/v2/shots/ps4/5156/icon-e1d6fe4e3d60.png",
            "screenmirror" to "https://store.brewology.com/v2/shots/ps4/452/icon-c14bb1870e26.png",
            "steamlinkps4" to "https://store.brewology.com/v2/shots/ps4/5147/icon-314b2f57990c.png",
            "alvrps4" to "https://store.brewology.com/v2/shots/ps4/5146/icon-d84e2066cd21.png",
            "aichat" to "https://store.brewology.com/v2/shots/ps4/5107/icon-9cee15a6e3a1.png",
            "aether" to "https://store.brewology.com/v2/shots/ps4/402/icon-f5cada71b6b3.png",
            "pshare" to "https://store.brewology.com/v2/shots/ps4/393/icon-0deda185faac.png"
        )
        val key = urls[appId] ?: return
        target.tag = key
        ps4AppCoverCache[key]?.let { target.imageTintList = null; target.setImageBitmap(it); return }
        val targets = ps4CoverTargets.computeIfAbsent(key) { java.util.concurrent.ConcurrentHashMap.newKeySet<ImageView>() }
        targets.add(target)
        if (!ps4AppCoverLoading.add(key)) return
        ps4CoverExecutor.execute {
            var bitmap: Bitmap? = null
            try {
                val directory = File(cacheDir, "ps4-app-covers").apply { if (!exists()) mkdirs() }
                val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                val cachedFile = File(directory, "$digest.img")
                if (cachedFile.isFile && cachedFile.length() in 1L..(4L * 1024L * 1024L)) {
                    bitmap = BitmapFactory.decodeFile(cachedFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = 2 })
                }
                if (bitmap == null) {
                    val imageUrls = mutableListOf(key)
                    val rawMatch = Regex("^https://raw\\.githubusercontent\\.com/([^/]+)/([^/]+)/([^/]+)/(.*)$")
                        .find(key)
                    if (rawMatch != null) {
                        val (owner, repositoryName, branchName, assetPath) = rawMatch.destructured
                        imageUrls.add("https://cdn.jsdelivr.net/gh/$owner/$repositoryName@$branchName/$assetPath")
                    }
                    for (imageUrl in imageUrls.distinct()) {
                        var connection: HttpURLConnection? = null
                        try {
                            connection = DnsFallbackHttp.open(URL(imageUrl), "GET",
                                mapOf("User-Agent" to "PS4-Transfer-Pro/1.0"), 2200, 3500)
                            if (connection.responseCode !in 200..299) continue
                            val bytes = connection.inputStream.use { input ->
                                val output = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(16 * 1024)
                                var total = 0
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > 4 * 1024 * 1024) throw Exception("Cover too large")
                                    output.write(buffer, 0, count)
                                }
                                output.toByteArray()
                            }
                            if (bytes.isEmpty()) continue
                            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                                BitmapFactory.Options().apply { inSampleSize = 2 })
                            if (decoded != null) {
                                try { cachedFile.writeBytes(bytes) } catch (_: Exception) { }
                                bitmap = decoded
                                break
                            }
                        } catch (caughtError: Exception) {
                            if (!isDnsResolutionFailure(caughtError))
                                ErrorLogManager.record(this@MainActivity, "ps4-app-cover-download", caughtError, "url=$imageUrl")
                        } finally { connection?.disconnect() }
                    }
                }
                if (bitmap != null) ps4AppCoverCache[key] = bitmap!!
            } catch (caughtError: Exception) {
                if (!isDnsResolutionFailure(caughtError)) ErrorLogManager.record(this@MainActivity, "ps4-app-cover", caughtError)
            } finally { ps4AppCoverLoading.remove(key) }
            val result = bitmap
            val waitingViews = ps4CoverTargets.remove(key)?.toList() ?: listOf(target)
            if (result != null) {
                ps4CoverRetryCount.remove(key)
                runOnUiThread {
                    // A fast response can arrive before the newly-created card is attached.
                    // The tag guards against stale/reused views; attachment is not required.
                    waitingViews.forEach { view ->
                        if (view.tag == key) {
                            view.imageTintList = null
                            view.setImageBitmap(result)
                        }
                    }
                }
            } else {
                val retry = (ps4CoverRetryCount[key] ?: 0) + 1
                if (retry <= 2) {
                    ps4CoverRetryCount[key] = retry
                    discoveryHandler.postDelayed({
                        val waitingTarget = waitingViews.firstOrNull { it.tag == key }
                        if (waitingTarget != null && !isFinishing && !isDestroyed) loadPs4AppCover(appId, waitingTarget)
                    }, 1200L)
                } else {
                    ps4CoverRetryCount.remove(key)
                }
            }
        }
    }

    private fun appSizeLabel(entry: Ps4AppEntry): String = when {
        entry.size > 0L -> fmt(entry.size)
        appSizeLookupAttempted.contains(entry.id) -> "الحجم غير متاح من المصدر"
        else -> "الحجم غير محدد"
    }

    private fun isDnsResolutionFailure(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.take(12).any { it is java.net.UnknownHostException || it.message?.contains("Unable to resolve host", true) == true }

    private fun resolveUnknownAppSizes(entries: List<Ps4AppEntry>) {
        for (entry in entries) {
            if (entry.size > 0L || isPs4AppSourceOnly(entry) || !entry.url.startsWith("http") ||
                !appSizeLookupAttempted.add(entry.id)) continue
            appSizeExecutor.execute {
                var actualSize = -1L
                var connection: HttpURLConnection? = null
                try {
                    connection = DnsFallbackHttp.open(URL(entry.url), "HEAD", mapOf("User-Agent" to "PS4-Transfer-Pro/1.0"), 7000, 9000)
                    if (connection.responseCode in 200..299) actualSize = connection.contentLengthLong
                } catch (caughtError: Exception) {
                    if (!isDnsResolutionFailure(caughtError)) ErrorLogManager.record(this@MainActivity, "app-size-head", caughtError) else appSizeLookupAttempted.add(entry.id)
                } finally { connection?.disconnect() }

                // Some CDNs reject HEAD. A one-byte Range request is the fallback;
                // never mistake the one-byte response length for the full PKG size.
                if (actualSize <= 0L) {
                    connection = null
                    try {
                        connection = DnsFallbackHttp.open(URL(entry.url), "GET", mapOf("Range" to "bytes=0-0", "User-Agent" to "PS4-Transfer-Pro/1.0"), 7000, 9000)
                        val code = connection.responseCode
                        actualSize = when (code) {
                            HttpURLConnection.HTTP_PARTIAL ->
                                Regex("/(\\d+)").find(connection.getHeaderField("Content-Range").orEmpty())
                                    ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L
                            HttpURLConnection.HTTP_OK -> connection.contentLengthLong
                            else -> -1L
                        }
                    } catch (caughtError: Exception) {
                        if (!isDnsResolutionFailure(caughtError)) ErrorLogManager.record(this@MainActivity, "app-size-range", caughtError) else appSizeLookupAttempted.add(entry.id)
                    } finally { connection?.disconnect() }
                }
                if (actualSize > 0L) {
                    synchronized(appSizeLookupAttempted) {
                        val current = loadPs4Apps().map { app -> if (app.id == entry.id) app.copy(size = actualSize) else app }
                        savePs4Apps(current)
                    }
                    if (ps4AppsSortMode == "size_desc" || ps4AppsSortMode == "size_asc" ||
                        ps4AppsFilterMode == "large" || ps4AppsFilterMode == "small") {
                        appSizeRefreshHandler.removeCallbacks(appSizeRefreshRunnable)
                        appSizeRefreshHandler.postDelayed(appSizeRefreshRunnable, 700L)
                    }
                }
            }
        }
    }

    private fun createBoxLogoView(): View = object : View(this) {
        private val shape = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 39, 64); style = Paint.Style.FILL }
        private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 39, 64); style = Paint.Style.STROKE; strokeWidth = 1.8f
            strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        }
        private fun polygon(canvas: Canvas, points: FloatArray, paint: Paint) {
            val path = Path()
            path.moveTo(points[0], points[1])
            var i = 2
            while (i < points.size) { path.lineTo(points[i], points[i + 1]); i += 2 }
            path.close()
            canvas.drawPath(path, paint)
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val scale = minOf(width, height) / 120f
            if (scale <= 0f) return
            canvas.save()
            canvas.translate((width - 120f * scale) / 2f, (height - 120f * scale) / 2f)
            canvas.scale(scale, scale)
            shape.alpha = 42
            polygon(canvas, floatArrayOf(36f, 46f, 49f, 12f, 81f, 28f, 67f, 57f), shape)
            shape.alpha = 48
            polygon(canvas, floatArrayOf(36f, 46f, 65f, 61f, 96f, 44f, 66f, 29f), shape)
            shape.alpha = 78
            polygon(canvas, floatArrayOf(43f, 47f, 66f, 35f, 88f, 47f, 65f, 60f), shape)
            shape.alpha = 72
            polygon(canvas, floatArrayOf(36f, 46f, 65f, 61f, 65f, 99f, 36f, 82f), shape)
            shape.alpha = 62
            polygon(canvas, floatArrayOf(65f, 61f, 96f, 44f, 96f, 82f, 65f, 99f), shape)
            outline.alpha = 92
            polygon(canvas, floatArrayOf(36f, 46f, 49f, 12f, 81f, 28f, 67f, 57f), outline)
            polygon(canvas, floatArrayOf(36f, 46f, 65f, 61f, 96f, 44f, 66f, 29f), outline)
            polygon(canvas, floatArrayOf(36f, 46f, 65f, 61f, 65f, 99f, 36f, 82f), outline)
            polygon(canvas, floatArrayOf(65f, 61f, 96f, 44f, 96f, 82f, 65f, 99f), outline)
            canvas.restore()
        }
    }

    private fun loadLocalPkgIconOnly(uri: Uri, target: ImageView) {
        gameCoverExecutor.execute {
            val icon = try { extractPkgIconFromUri(uri) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
            if (icon != null) runOnUiThread {
                if (!isFinishing && !isDestroyed && target.isAttachedToWindow) {
                    target.setImageBitmap(icon)
                    (target.tag as? View)?.visibility = View.GONE
                }
            }
        }
    }

    private data class LocalPkgCard(val file: File, val metadata: Ps4ParamSfo.Metadata?) {
        val title: String get() = metadata?.title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
        val version: String get() = metadata?.appVersion.orEmpty()
        val category: String get() = when (metadata?.category?.lowercase(Locale.ROOT)) {
            "gd", "gde" -> "الألعاب"
            "al" -> "التطبيقات"
            "gp", "gdp", "gdl" -> "التحديثات"
            else -> "غير مصنف"
        }
    }
    private val localPkgMetadataCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, LocalPkgCard>>()
    private val localPkgCardViewCache = LinkedHashMap<String, LinearLayout>()
    private val popularPs4Games = listOf(
        "Elden Ring", "The Last of Us Part II", "God of War Ragnarök",
        "Marvel's Spider-Man: Miles Morales", "Red Dead Redemption 2", "Ghost of Tsushima",
        "Horizon Forbidden West", "Gran Turismo 7", "Uncharted 4", "Resident Evil 4"
    )

    private fun compareVersions(left: String, right: String): Int {
        val a = Regex("\\d+").findAll(left).mapNotNull { it.value.toIntOrNull() }.toList()
        val b = Regex("\\d+").findAll(right).mapNotNull { it.value.toIntOrNull() }.toList()
        for (i in 0 until maxOf(a.size, b.size)) {
            val compared = (a.getOrElse(i) { 0 }).compareTo(b.getOrElse(i) { 0 })
            if (compared != 0) return compared
        }
        return left.compareTo(right, ignoreCase = true)
    }

    private fun renderLocalPkgApps() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) renderLocalPkgApps() }
            return
        }
        if (!::ps4AppsBox.isInitialized || !::ps4AppsCategoryBar.isInitialized) return
        val generation = ++ps4AppsRenderGeneration
        localPkgCardViewCache.values.forEach { (it.parent as? ViewGroup)?.removeView(it) }
        ps4AppsBox.removeAllViews()
        ps4AppsBox.addView(text("جارٍ فحص ملفات PKG على الهاتف...", 13f, gray, false).apply {
            gravity = Gravity.CENTER
            setPadding(8, dp(22), 8, dp(22))
        })
        Thread {
            val root = try { Environment.getExternalStorageDirectory().canonicalFile } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
            val found = mutableListOf<File>()
            if (root != null && root.exists()) {
                val queue = java.util.ArrayDeque<Pair<File, Int>>()
                queue.add(root to 0)
                val visited = HashSet<String>()
                while (queue.isNotEmpty() && found.size < 500) {
                    val (dir, depth) = queue.removeFirst()
                    val canonical = try { dir.canonicalPath } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); continue }
                    if (!visited.add(canonical)) continue
                    val children = try { dir.listFiles()?.toList().orEmpty() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); emptyList() }
                    children.forEach { child ->
                        if (child.isFile && child.extension.equals("pkg", true) && child.length() > 0L) found.add(child)
                        else if (child.isDirectory && depth < 4 && !child.name.startsWith(".")) queue.add(child to depth + 1)
                    }
                }
            }
            val entries = found.map { file ->
                val key = try { file.canonicalPath } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); file.absolutePath }
                val stamp = file.lastModified() xor file.length()
                localPkgMetadataCache[key]?.takeIf { it.first == stamp }?.second ?: run {
                    LocalPkgCard(file, Ps4ParamSfo.readFromPkg(file) { operation, error -> ErrorLogManager.record(this@MainActivity, operation, error) }).also { localPkgMetadataCache[key] = stamp to it }
                }
            }.filter { it.category != "غير مصنف" }
                .groupBy { it.metadata?.title?.trim()?.lowercase(Locale.ROOT)?.takeIf(String::isNotBlank) ?: it.file.nameWithoutExtension.lowercase(Locale.ROOT) }
                .values.mapNotNull { versions ->
                    versions.maxWithOrNull(Comparator { left, right ->
                        compareVersions(left.version, right.version).takeIf { it != 0 }
                            ?: left.file.lastModified().compareTo(right.file.lastModified())
                    })
                }.sortedBy { it.title.lowercase(Locale.ROOT) }
            runOnUiThread {
                if (generation != ps4AppsRenderGeneration || isFinishing || isDestroyed) return@runOnUiThread
                ps4AppsCategoryBar.removeAllViews()
                val categories = listOf("الكل", "الألعاب", "التطبيقات", "التحديثات")
                categories.forEach { category ->
                    val active = ps4AppsCategory == category
                    val tab = text(category, 12f, if (active) Color.WHITE else gray, active).apply {
                        gravity = Gravity.CENTER
                        setPadding(dp(16), dp(8), dp(16), dp(8))
                        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                            if (active) intArrayOf(Color.parseColor("#1677F8"), Color.parseColor("#0750C8"))
                            else intArrayOf(Color.parseColor("#132844"), Color.parseColor("#0B1B32"))).apply {
                                cornerRadius = dp(14).toFloat()
                                setStroke(dp(1), if (active) Color.parseColor("#3E9BFF") else Color.parseColor("#29476B"))
                            }
                        layoutParams = LinearLayout.LayoutParams(dp(92), dp(44)).apply { setMargins(dp(4), dp(2), dp(4), dp(2)) }
                        setOnClickListener { ps4AppsCategory = category; renderLocalPkgApps() }
                    }
                    ps4AppsCategoryBar.addView(tab)
                }
                ps4AppsBox.removeAllViews()
                val visible = entries.filter { item ->
                    (ps4AppsCategory == "الكل" || item.category == ps4AppsCategory) &&
                    (ps4AppsSearchTerm.isBlank() || item.title.contains(ps4AppsSearchTerm, true) || item.file.name.contains(ps4AppsSearchTerm, true))
                }
                if (visible.isEmpty()) {
                    ps4AppsBox.addView(text(
                        if (entries.isEmpty()) "لم يتم العثور على ملفات PKG مصنفة على الهاتف." else "لا توجد ملفات ضمن هذا التصنيف.",
                        13f, gray, false).apply { gravity = Gravity.CENTER; setPadding(dp(12), dp(16), dp(12), dp(16)) })
                }
                var gridRow: LinearLayout? = null
                var gridCount = 0
                visible.forEach { item ->
                    val cacheKey = (try { item.file.canonicalPath } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); item.file.absolutePath }) +
                        "|" + item.file.length() + "|" + item.file.lastModified()
                    val card = localPkgCardViewCache.getOrPut(cacheKey) { LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = rounded(cardColor, 14f)
                        setPadding(dp(5), dp(5), dp(5), dp(5))
                        minimumHeight = dp(0)
                        val coverFrame = FrameLayout(this@MainActivity).apply {
                            background = rounded(Color.parseColor("#132A4A"), 10f)
                            clipToOutline = true
                            layoutParams = LinearLayout.LayoutParams(-1, dp(132))
                        }
                        val initials = item.title.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                            .take(2).map { it.take(1) }.joinToString("").ifBlank { item.file.name.take(2) }.uppercase(Locale.ROOT)
                        val fallback = TextView(this@MainActivity).apply {
                            text = initials
                            textSize = 23f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.WHITE)
                            gravity = Gravity.CENTER
                            background = android.graphics.drawable.GradientDrawable(
                                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                                intArrayOf(Color.parseColor("#245DA8"), Color.parseColor("#101D35"))
                            ).apply { cornerRadius = dp(10).toFloat() }
                            layoutParams = FrameLayout.LayoutParams(-1, -1)
                        }
                        coverFrame.addView(fallback)
                        val cover = ImageView(this@MainActivity).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            layoutParams = FrameLayout.LayoutParams(-1, -1)
                            contentDescription = item.title
                            tag = fallback
                        }
                        coverFrame.addView(cover)
                        addView(coverFrame)
                        loadLocalPkgIconOnly(Uri.fromFile(item.file), cover)
                        addView(text(item.title, 10.5f, Color.WHITE, true).apply {
                            maxLines = 2
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            gravity = Gravity.CENTER
                            setPadding(0, dp(7), 0, dp(3))
                        })
                        val detail = "الإصدار " + item.version.removePrefix("v") + " • الحجم " + fmt(item.file.length())
                        addView(text(detail, 10f, gray, false).apply {
                            gravity = Gravity.CENTER
                            maxLines = 1
                            setPadding(0, dp(2), 0, dp(7))
                        })
                        addView(Button(this@MainActivity).apply {
                            text = "إضافة إلى قائمة الرفع"
                            isAllCaps = false
                            textSize = 12f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.WHITE)
                            background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#2F80ED"), Color.parseColor("#1558D8"))).apply { cornerRadius = dp(10).toFloat() }
                            minimumHeight = 0
                            minHeight = 0
                            includeFontPadding = false
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(2) }
                            setOnClickListener { enqueueFiles(listOf(Uri.fromFile(item.file)), startImmediately = true) }
                        })
                        setOnClickListener {
                            val versionText = item.version.ifBlank { "غير متاح" }
                            val categoryText = when (item.metadata?.category?.lowercase(Locale.ROOT)) {
                                "gd", "gde" -> "لعبة"
                                "al" -> "تطبيق"
                                "gp", "gdp", "gdl" -> "تحديث"
                                else -> "غير متاح"
                            }
                            val details = LinearLayout(this@MainActivity).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(dp(20), dp(12), dp(20), dp(8))
                            }
                            details.addView(text("اسم الملف", 12f, gray, false))
                            details.addView(text(item.file.name, 12f, Color.WHITE, false).apply {
                                textDirection = View.TEXT_DIRECTION_LTR
                                maxLines = 1
                                ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                                includeFontPadding = false
                            })
                            details.addView(text("الإصدار: $versionText\nالتصنيف: $categoryText\nالحجم: ${fmt(item.file.length())}", 14f, Color.WHITE, false))
                            val dialog = AlertDialog.Builder(this@MainActivity).setTitle(item.title).setView(details)
                                .setPositiveButton("نقل وبدء") { _, _ -> enqueueFiles(listOf(Uri.fromFile(item.file)), startImmediately = true) }
                                .setNegativeButton("إغلاق", null).create()
                            dialog.setOnShowListener {
                                dialog.window?.setBackgroundDrawable(rounded(cardColor, 22f).apply {
                                    setStroke(dp(1), Color.parseColor("#2F80ED"))
                                })
                            }
                            dialog.show()
                        }
                    } }
                    if (gridRow == null || gridCount >= 2) {
                        gridRow = row().apply { gravity = Gravity.TOP; layoutParams = LinearLayout.LayoutParams(-1, -2) }
                        ps4AppsBox.addView(gridRow)
                        gridCount = 0
                    }
                    card.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
                    gridRow?.addView(card)
                    gridCount++
                }
                if (gridCount == 1) gridRow?.addView(View(this@MainActivity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                // Only real packages found on the phone are shown; no fabricated game cards.
                setStatus("تم العثور على ${entries.size} ملف PKG صالح على الهاتف.")
            }
        }.start()
    }

    private fun renderPs4Apps() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) renderPs4Apps() }
            return
        }
        if (!::ps4AppsBox.isInitialized || !::ps4AppsCategoryBar.isInitialized) return
        ++ps4AppsRenderGeneration
        val entries = loadPs4Apps()
        fun catalogIcon(size: Int): ImageView = ImageView(this).apply {
            setImageDrawable(materialIconDrawable("apps", Color.parseColor("#65C8FF"), size))
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        ps4AppsCategoryBar.removeAllViews()
        val categories = listOf("الكل") + entries.map { it.category.ifBlank { "أخرى" } }.distinct().sorted()
        categories.forEach { category ->
            val active = ps4AppsCategory == category
            val count = if (category == "الكل") entries.size else entries.count { (it.category.ifBlank { "أخرى" }) == category }
            val tab = text("$category  $count", 12f, if (active) Color.WHITE else gray, active).apply {
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(8), dp(13), dp(8))
                background = rounded(if (active) Color.parseColor("#087CC4") else Color.parseColor("#102746"), 13f).apply {
                    if (active) setStroke(dp(1), Color.parseColor("#55C8FF")) else setStroke(dp(1), Color.parseColor("#203F66"))
                }
                layoutParams = LinearLayout.LayoutParams(-2, dp(42)).apply { setMargins(dp(4), dp(2), dp(4), dp(2)) }
                setOnClickListener { ps4AppsCategory = category; renderPs4Apps() }
            }
            ps4AppsCategoryBar.addView(tab)
        }
        val visible = entries.asSequence()
            .filter { ps4AppsCategory == "الكل" || it.category.ifBlank { "أخرى" } == ps4AppsCategory }
            .filter { ps4AppsSearchTerm.isBlank() || it.name.contains(ps4AppsSearchTerm, true) || it.description.contains(ps4AppsSearchTerm, true) || it.id.contains(ps4AppsSearchTerm, true) }
            .filter { entry ->
                when (ps4AppsFilterMode) {
                    "direct_pkg" -> entry.uri.isNotBlank() || try { URL(entry.url).path.endsWith(".pkg", true) } catch (_: Exception) { false }
                    "source_only" -> isPs4AppSourceOnly(entry)
                    "known_size" -> entry.size > 0L
                    "unknown_size" -> entry.size <= 0L
                    "large" -> entry.size >= 10L * 1024L * 1024L * 1024L
                    "small" -> entry.size in 1L until (10L * 1024L * 1024L * 1024L)
                    else -> true
                }
            }
            .let { sequence -> when (ps4AppsSortMode) {
                "name_desc" -> sequence.sortedByDescending { it.name.lowercase(Locale.ROOT) }
                "size_desc" -> sequence.sortedByDescending { it.size }
                "size_asc" -> sequence.sortedBy { if (it.size > 0L) it.size else Long.MAX_VALUE }
                else -> sequence.sortedBy { it.name.lowercase(Locale.ROOT) }
            } }.toList()
        ps4AppsBox.removeAllViews()
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#123B68"), Color.parseColor("#071329"))).apply {
                cornerRadius = dp(18).toFloat(); setStroke(dp(1), Color.parseColor("#2879B8"))
            }
            setPadding(dp(15), dp(14), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(4), dp(5), dp(4), dp(8)) }
        }
        val heroTop = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        heroTop.addView(catalogIcon(30).apply { layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) } })
        val heroText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        heroText.addView(text("مكتبة تطبيقات PS4", 18f, Color.WHITE, true))
        heroText.addView(text("استعرض التطبيقات والأدوات المتاحة في الكتالوج.", 11f, Color.parseColor("#B7D2EF"), false))
        heroTop.addView(heroText)
        hero.addView(heroTop)
        hero.addView(text("${entries.size} عنصر في المكتبة  •  ${visible.size} معروض حالياً", 11f, Color.parseColor("#75CFFF"), true).apply { setPadding(0, dp(10), 0, 0) })
        ps4AppsBox.addView(hero)
        val toolbar = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(dp(4), dp(2), dp(4), dp(5)) }
        toolbar.addView(text("التطبيقات", 14f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        toolbar.addView(smallBtn("تصفية") { showPs4AppsFilterDialog() }.apply {
            textSize = 10f; minHeight = dp(38); minimumHeight = dp(38)
            background = rounded(Color.parseColor("#142B4B"), 11f)
        })
        toolbar.addView(smallBtn("ترتيب") { showPs4AppsSortDialog() }.apply {
            textSize = 10f; minHeight = dp(38); minimumHeight = dp(38)
            background = rounded(Color.parseColor("#142B4B"), 11f)
        })
        ps4AppsBox.addView(toolbar)
        if (visible.isEmpty()) {
            val empty = outlinedCard().apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(16), dp(25), dp(16), dp(25))
                addView(catalogIcon(34).apply { layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { bottomMargin = dp(8) } })
                addView(text("لا توجد نتائج", 15f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
                addView(text("جرّب تغيير عبارة البحث أو اختيار تصنيف آخر.", 11f, Color.parseColor("#9DB4D4"), false).apply { gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0) })
            }
            ps4AppsBox.addView(empty)
        } else {
            var gridRow: LinearLayout? = null
            var gridCount = 0
            visible.forEach { entry ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#122945"), Color.parseColor("#09182D"))).apply {
                        cornerRadius = dp(15).toFloat(); setStroke(dp(1), Color.parseColor("#24486F"))
                    }
                    setPadding(dp(8), dp(8), dp(8), dp(9))
                    isClickable = true; isFocusable = true
                    setOnClickListener { showPs4AppDetails(entry) }
                    setOnLongClickListener { showPs4AppActions(entry); true }
                }
                val coverFrame = FrameLayout(this).apply {
                    background = rounded(Color.parseColor("#10233D"), 11f)
                    clipToOutline = true
                    layoutParams = LinearLayout.LayoutParams(-1, dp(112)).apply { bottomMargin = dp(8) }
                }
                val cover = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(materialIconDrawable("apps", Color.parseColor("#65C8FF"), 30))
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                    contentDescription = entry.name
                }
                coverFrame.addView(cover)
                card.addView(coverFrame)
                card.addView(text(entry.name, 12f, Color.WHITE, true).apply {
                    maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.CENTER
                    minHeight = dp(34)
                })
                val categoryText = entry.category.ifBlank { "أخرى" }
                card.addView(text(categoryText, 10f, Color.parseColor("#72CFFF"), true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(3)) })
                val metadata = listOf(entry.version.takeIf { it.isNotBlank() }, appSizeLabel(entry).takeIf { entry.size > 0L }).filterNotNull().joinToString("  •  ")
                if (metadata.isNotBlank()) card.addView(text(metadata, 9.5f, Color.parseColor("#AABBD4"), false).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                if (gridRow == null || gridCount >= 2) {
                    gridRow = row().apply { gravity = Gravity.TOP; layoutParams = LinearLayout.LayoutParams(-1, -2) }
                    ps4AppsBox.addView(gridRow)
                    gridCount = 0
                }
                card.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
                gridRow?.addView(card)
                gridCount++
                loadPs4AppCover(entry.id, cover)
            }
            if (gridCount == 1) gridRow?.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        }
        resolveUnknownAppSizes(entries)
    }
    private fun showPs4AppsFilterDialog() {
        val modes = listOf("all", "direct_pkg", "source_only", "known_size", "unknown_size", "large", "small")
        val labels = arrayOf("الكل", "ملفات PKG مباشرة", "مصادر فقط", "حجم معروف", "حجم غير معروف", "أكبر من 10 GB", "أقل من 10 GB")
        val selected = modes.indexOf(ps4AppsFilterMode).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("تصفية التطبيقات")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                ps4AppsFilterMode = modes[which]
                dialog.dismiss()
                renderPs4Apps()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showPs4AppsSortDialog() {
        val modes = listOf("name_asc", "name_desc", "size_desc", "size_asc")
        val labels = arrayOf("الاسم: أ إلى ي", "الاسم: ي إلى أ", "الحجم: الأكبر أولاً", "الحجم: الأصغر أولاً")
        val selected = modes.indexOf(ps4AppsSortMode).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("ترتيب التطبيقات")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                ps4AppsSortMode = modes[which]
                dialog.dismiss()
                renderPs4Apps()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun isPs4AppSourceOnly(entry: Ps4AppEntry): Boolean {
        if (entry.uri.isNotBlank()) return false
        val path = try { URL(entry.url).path } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); "" }
        return entry.id == "itemzflow" || entry.id == "ps4xplorer" ||
            entry.id == "ps4mountpayload" || !path.endsWith(".pkg", ignoreCase = true)
    }

    private fun openPs4AppSource(entry: Ps4AppEntry) {
        if (entry.url.isBlank()) {
            setStatus("رابط المصدر غير متوفر لهذا التطبيق.")
            return
        }
        if (isPs4AppSourceOnly(entry)) {
            setStatus("هذا التطبيق يفتح صفحة المشروع وليس ملف PKG مباشراً. افتح المصدر واختر ملف PKG أولاً.")
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(entry.url)))
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
            setStatus("تعذر فتح مصدر التطبيق.")
        }
    }

    private fun showOfficialPs4Libraries() {
        val names = arrayOf(
            "Homebrew Store — PS4-Store",
            "Itemzflow — مدير الألعاب",
            "PS4-Xplorer — مدير الملفات",
            "Apollo Save Tool",
            "PS4 Cheats Manager",
            "GoldHEN Cheats Manager",
            "GoldHEN",
            "Apollo Saves Database",
            "Brewology — أحدث التطبيقات",
            "Brewology — أدوات PS4",
            "FPKGi+ — مصدر التطبيق",
            "ezRemote Client — المصدر الرسمي",
            "PKG-Zone — Itemzflow",
            "nexHEN — مشروع HEN وأدوات PS4/PS5",
            "PS4-Xplorer — صفحة المطور",
            "LapyGames — تطبيقات المطور",
            "GameBrew — دليل تطبيقات PS4",
            "PSX-Place — مكتبة موارد PS4 Homebrew",
            "دليل تطبيقات Homebrew — GitHub",
            "Brewology — كل الإصدارات الجديدة",
            "Brewology — محاكيات PS4",
            "PKG-Zone — تطبيقات Homebrew فقط",
            "ConsoleMods — دليل Homebrew Store",
            "FPKGi Catalog Hub — تطبيقات",
            "FPKGi Catalog Hub — Homebrew",
            "دليل Homebrew — تطبيقات النظام",
            "PS4 4PT — مدير مستودعات PKG",
            "Jobee'sLair — متجر PS4 (تطبيقات وأدوات)",
            "PS4 Homebrew — دليل المشاريع والمكتبات",
            "EmuDeck Wiki — معلومات المحاكيات (مرجع)",
            "RetroArch — المصدر الرسمي",
            "Libretro Docs — قائمة الأنوية المدعومة",
            "Internet Archive — ملفات قانونية ومجانية فقط",
            "GitHub — مشاريع PS4 Emulator",
            "Brewology — ألعاب PS4 Homebrew",
            "Brewology — دليل ألعاب Homebrew"
        )
        val urls = arrayOf(
            "https://github.com/LightningMods/PS4-Store",
            "https://github.com/LightningMods/Itemzflow",
            "https://github.com/Lapy055/PS4-Xplorer",
            "https://github.com/bucanero/apollo-ps4",
            "https://github.com/bucanero/PS4CheatsManager",
            "https://github.com/GoldHEN/GoldHEN_Cheat_Manager",
            "https://github.com/GoldHEN/GoldHEN",
            "https://github.com/bucanero/apollo-saves",
            "https://store.brewology.com/ps4/apps/",
            "https://store.brewology.com/ps4/tools/",
            "https://github.com/jw-notes/FPKGiPLUS-PS4",
            "https://github.com/cy33hc/ps4-ezremote-client",
            "https://pkg-zone.com/details/ITEM00001",
            "https://github.com/ItsJokerZz/nexHEN",
            "https://github.com/Lapy055/PS4-Xplorer",
            "https://lapygames.wordpress.com/apps/",
            "https://www.gamebrew.org/wiki/Category:PlayStation_4_homebrew",
            "https://www.psx-place.com/resources/",
            "https://github.com/CaptainTuckerRvB/PS4-Native-Ports-Recomps-Emulators-Apps-Directory",
            "https://store.brewology.com/ps4/new/",
            "https://store.brewology.com/ps4/emulators/",
            "https://pkg-zone.com/?category=hb",
            "https://consolemods.org/wiki/PS4:Homebrew_Store",
            "https://raw.githubusercontent.com/Dinos17/FPKGi-Catalog-Hub/main/ps4/apps.json",
            "https://raw.githubusercontent.com/Dinos17/FPKGi-Catalog-Hub/main/ps4/homebrew.json",
            "https://github.com/CaptainTuckerRvB/PS4-Native-Ports-Recomps-Emulators-Apps-Directory/tree/main/docs",
            "https://github.com/victorrjimenezz/PS4-4PT",
            "https://jobees.org/",
            "https://www.gamebrew.org/wiki/Category:PlayStation_4_homebrew",
            "https://emudeck.github.io/",
            "https://www.retroarch.com/",
            "https://docs.libretro.com/",
            "https://archive.org/details/software",
            "https://github.com/topics/ps4-emulator",
            "https://store.brewology.com/ps4/games/",
            "https://www.gamebrew.org/wiki/Category:PlayStation_4_homebrew"
        )
        showDarkDialog(AlertDialog.Builder(this)
            .setTitle("مكتبات ومصادر PS4 الرسمية")
            .setItems(names) { _, which ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urls[which])))
                } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
                    setStatus("تعذر فتح رابط المصدر.")
                }
            }.setNegativeButton("إغلاق", null))
    }

    private var ps4DetailsOverlay: View? = null

    private fun closePs4AppDetails() {
        val overlay = ps4DetailsOverlay ?: return
        (overlay.parent as? ViewGroup)?.removeView(overlay)
        ps4DetailsOverlay = null
    }

    override fun onBackPressed() {
        if (ps4DetailsOverlay != null) {
            closePs4AppDetails()
            return
        }
        super.onBackPressed()
    }

    private fun showPs4AppDetails(entry: Ps4AppEntry) {
        closePs4AppDetails()
        val sourceOnly = isPs4AppSourceOnly(entry)
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor("#071329"))
            isFocusableInTouchMode = true
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        val back = smallBtn("رجوع إلى جميع التطبيقات") { closePs4AppDetails() }.apply {
            textSize = 14f
            minHeight = dp(48); minimumHeight = dp(48)
            background = rounded(Color.parseColor("#142B4B"), 14f)
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(14) }
        }
        details.addView(back)
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = rounded(Color.parseColor("#10233D"), 18f)
            setImageDrawable(materialIconDrawable("apps", Color.parseColor("#65C8FF"), 42))
            layoutParams = LinearLayout.LayoutParams(-1, dp(260)).apply { bottomMargin = dp(18) }
            contentDescription = entry.name
        }
        details.addView(cover)
        loadPs4AppCover(entry.id, cover)
        details.addView(text(entry.name, 22f, Color.WHITE, true).apply {
            gravity = Gravity.END
            maxLines = 3
            setPadding(dp(2), 0, dp(2), dp(10))
        })
        details.addView(text(entry.description, 14f, Color.parseColor("#C4D4E8"), false).apply {
            gravity = Gravity.END
            setPadding(dp(2), 0, dp(2), dp(18))
        })
        val infoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.parseColor("#0B1B36"), 16f).apply {
                setStroke(dp(1), Color.parseColor("#244B78"))
            }
            setPadding(dp(15), dp(13), dp(15), dp(13))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) }
        }
        infoCard.addView(text("معلومات التطبيق", 15f, Color.parseColor("#65C8FF"), true).apply {
            gravity = Gravity.END
            setPadding(0, 0, 0, dp(7))
        })
        fun addInfoRow(label: String, value: String) {
            if (value.isBlank()) return
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(0, dp(7), 0, dp(7))
            }
            line.addView(text(label, 13f, Color.parseColor("#79BFFF"), true))
            line.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(10), 1) })
            line.addView(text(value, 13f, Color.WHITE, false).apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                gravity = Gravity.END
                textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            })
            infoCard.addView(line)
        }
        addInfoRow("التصنيف", entry.category)
        addInfoRow("الإصدار", entry.version)
        addInfoRow("الحجم", appSizeLabel(entry))
        val sourceLabel = if (sourceOnly) "صفحة المشروع الرسمية" else if (entry.url.isNotBlank()) "رابط PKG مباشر" else if (entry.uri.isNotBlank()) "ملف محفوظ على الهاتف" else ""
        addInfoRow("المصدر", sourceLabel)
        details.addView(infoCard)

        fun actionButton(label: String, primary: Boolean, action: () -> Unit) {
            details.addView(smallBtn(label, action).apply {
                textSize = 15f
                minHeight = dp(54); minimumHeight = dp(54)
                background = rounded(if (primary) Color.parseColor("#087CC4") else Color.parseColor("#142B4B"), 15f).apply {
                    setStroke(dp(1), if (primary) Color.parseColor("#45B8F5") else Color.parseColor("#28517C"))
                }
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(10) }
            })
        }
        actionButton(if (sourceOnly) "فتح المصدر الرسمي" else "تثبيت التطبيق", true) {
            closePs4AppDetails()
            if (sourceOnly) openPs4AppSource(entry) else showPs4AppInstallTarget(entry)
        }
        actionButton("خيارات التطبيق", false) {
            closePs4AppDetails()
            showPs4AppActions(entry)
        }
        scroll.addView(details)
        screen.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val content = findViewById<ViewGroup>(android.R.id.content)
        content.addView(screen, ViewGroup.LayoutParams(-1, -1))
        ps4DetailsOverlay = screen
        screen.requestFocus()
    }

    private fun showPs4AppInstallTarget(entry: Ps4AppEntry) {
        if (isPs4AppSourceOnly(entry)) {
            openPs4AppSource(entry)
            return
        }
        showModernChoiceDialog(
            "اختر وجهة التطبيق",
            entry.name + " • اختر ما تريد فعله بملف PKG.",
            listOf(
                "تثبيت مباشر على PS4" to "إرسال الحزمة عبر الشبكة مباشرة إلى Remote Package Installer على PS4.",
                "تنزيل إلى الهاتف" to "حفظ تلقائياً داخل Download/PS4 Transfer Pro مع إشعار تقدم وإكمال."
            )
        ) { which ->
            if (which == 0) {
                // Direct install is the explicit user choice; start it immediately without a second confirmation.
                installPs4App(entry)
            } else {
                downloadPs4AppToDownloads(entry)
            }
        }
    }

    private fun showPs4AppActions(entry: Ps4AppEntry) {
        val sourceOnly = isPs4AppSourceOnly(entry)
        val choices = if (sourceOnly) listOf(
            "فتح المصدر الرسمي" to "فتح صفحة المشروع للحصول على معلومات التنزيل والحزمة.",
            "حذف من المكتبة" to "إزالة البطاقة من المكتبة فقط.",
            "معلومات التطبيق" to "عرض وصف التطبيق وإصدار المصدر."
        ) else listOf(
            "تثبيت على PS4" to "إرسال ملف PKG إلى جهاز PS4.",
            "تنزيل إلى الهاتف" to "حفظ نسخة داخل مجلد Download.",
            "حذف من المكتبة" to "إزالة البطاقة من المكتبة فقط، دون حذف ملف المصدر.",
            "معلومات التطبيق" to "عرض الإصدار والحجم والمصدر."
        )
        showModernChoiceDialog(entry.name, "إدارة التطبيق داخل مكتبة PS4 Transfer Pro.", choices) { which ->
            if (sourceOnly) {
                when (which) {
                    0 -> openPs4AppSource(entry)
                    1 -> showModernChoiceDialog("حذف من المكتبة", "سيُحذف العنصر من المكتبة فقط.", listOf("تأكيد الحذف" to entry.name)) {
                        savePs4Apps(loadPs4Apps().filterNot { it.id == entry.id })
                        renderPs4Apps()
                    }
                    2 -> showPs4AppDetails(entry)
                }
            } else {
                when (which) {
                    0 -> showPs4AppInstallTarget(entry)
                    1 -> downloadPs4AppToDownloads(entry)
                    2 -> showModernChoiceDialog("حذف من المكتبة", "سيُحذف العنصر من المكتبة فقط، ولن يُحذف ملف PKG الأصلي.", listOf("تأكيد الحذف" to entry.name)) {
                        savePs4Apps(loadPs4Apps().filterNot { it.id == entry.id })
                        renderPs4Apps()
                    }
                    3 -> showPs4AppDetails(entry)
                }
            }
        }
    }

    private fun installPs4App(entry: Ps4AppEntry) {
        if (isPs4AppSourceOnly(entry)) {
            openPs4AppSource(entry)
            return
        }
        if (entry.uri.isBlank() && entry.url.isBlank()) {
            setStatus("لا يوجد ملف PKG أو رابط تنزيل صالح لهذا التطبيق.")
            return
        }
        if (queueRunning || urlDownloadRunning || phoneCopyRunning || directInstallServer != null || directPkgPreparing) {
            setStatus("أنه عملية النقل أو تجهيز التثبيت الحالية أولاً ثم حاول تثبيت التطبيق.")
            return
        }
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        setStatus("جارٍ تجهيز التثبيت المباشر لـ " + entry.name + "...")
        Thread {
            try {
                if (entry.uri.isNotBlank()) {
                    val uri = Uri.parse(entry.uri)
                    val sourceName = try { fileName(uri) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); entry.name }
                    val pkgName = if (sourceName.endsWith(".pkg", true)) sourceName else entry.name + ".pkg"
                    val size = fileSize(uri).takeIf { it > 0L } ?: entry.size
                    if (size <= 0L) throw Exception("تعذر تحديد حجم ملف PKG.")
                    runOnUiThread {
                        setStatus("تم تجهيز " + pkgName + ". جارٍ إرسال أمر التثبيت إلى PS4...")
                        startDirectInstall(uri, pkgName, size)
                    }
                } else {
                    val parsed = URL(entry.url)
                    if (parsed.protocol != "http" && parsed.protocol != "https") throw Exception("رابط PKG غير مدعوم.")
                    var pkgName = try { java.net.URLDecoder.decode(parsed.path.substringAfterLast('/'), "UTF-8") } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); "" }
                    if (pkgName.isBlank() || !pkgName.endsWith(".pkg", true)) pkgName = entry.id + ".pkg"
                    val size = probeRemotePkgSize(entry.url)
                    runOnUiThread {
                        setStatus("تم تحديد مصدر الحزمة. جارٍ إرسال طلب التثبيت إلى PS4 والتحقق من استجابته...")
                        startDirectInstallFromUrl(entry.url, pkgName, size)
                    }
                }
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                val dnsFailure = generateSequence(e as Throwable?) { it.cause }.any {
                    it is java.net.UnknownHostException ||
                        (it.message?.contains("Unable to resolve host", true) == true) ||
                        (it.message?.contains("تعذر حل اسم الخادم", true) == true)
                }
                val reason = if (dnsFailure)
                    "تعذر الاتصال بخادم الحزمة. تحقق من الإنترنت أو جرّب لاحقاً."
                else (e.message ?: "تعذر بدء العملية.")
                setStatus("تعذر بدء التثبيت المباشر لـ " + entry.name + ":\n" + reason +
                    "\nتأكد أيضاً من اتصال PS4 وتشغيل Remote Package Installer على المنفذ 12800.")
            }
        }.start()
    }

    private fun probeRemotePkgSize(sourceUrl: String): Long {
        var connection: HttpURLConnection? = null
        try {
            connection = DnsFallbackHttp.open(
                URL(sourceUrl), "HEAD",
                mapOf("User-Agent" to "PS4-Transfer-Pro/1.0"),
                connectTimeoutMs = 15000, readTimeoutMs = 20000
            )
            if (connection.responseCode in 200..299 && connection.contentLengthLong > 0L) return connection.contentLengthLong
        } finally { connection?.disconnect() }

        connection = null
        try {
            connection = DnsFallbackHttp.open(
                URL(sourceUrl), "GET",
                mapOf("Range" to "bytes=0-0", "User-Agent" to "PS4-Transfer-Pro/1.0"),
                connectTimeoutMs = 15000, readTimeoutMs = 20000
            )
            val code = connection.responseCode
            val size = when (code) {
                HttpURLConnection.HTTP_PARTIAL ->
                    Regex("/(\\d+)").find(connection.getHeaderField("Content-Range").orEmpty())
                        ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L
                HttpURLConnection.HTTP_OK -> connection.contentLengthLong
                else -> -1L
            }
            if (size > 0L) return size
            throw Exception("مصدر PKG لا يعلن الحجم الكامل بصورة موثوقة (HTTP $code).")
        } finally { connection?.disconnect() }
    }

    private fun skipInputFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) remaining -= skipped
            else {
                if (input.read() < 0) throw Exception("انتهى مصدر PKG قبل موضع الجزء المطلوب.")
                remaining--
            }
        }
    }

    private fun openPkgRange(uri: Uri, start: Long, end: Long): InputStream {
        if (start < 0L || end < start) throw IllegalArgumentException("نطاق ملف PKG غير صالح.")
        val uriKey = uri.toString()
        val cached = synchronized(localPkgCacheLock) {
            if (localPkgCacheUri == uriKey) localPkgCacheFile?.takeIf { it.isFile && it.length() > end } else null
        }
        if (cached != null) return FileInputStream(cached).apply { channel.position(start) }

        if (uri.scheme.equals("file", true)) {
            val file = File(uri.path ?: throw IllegalArgumentException("مسار PKG غير صالح"))
            if (!file.isFile || file.length() <= end) throw Exception("ملف PKG غير موجود أو حجمه غير كافٍ.")
            return FileInputStream(file).apply { channel.position(start) }
        }

        // Prefer a seekable descriptor. Some cloud/SAF providers return a pipe instead.
        var descriptor: android.os.ParcelFileDescriptor? = null
        try {
            descriptor = contentResolver.openFileDescriptor(uri, "r")
            if (descriptor != null) {
                val seekable = android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)
                descriptor = null
                try {
                    seekable.channel.position(start)
                    return seekable
                } catch (caughtError: Exception) {
                    ErrorLogManager.record(this@MainActivity, "pkg-range-not-seekable", caughtError,
                        "uri_scheme=${uri.scheme}; start=$start; end=$end")
                    try { seekable.close() } catch (closeError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", closeError); }
                }
            }
        } catch (caughtError: Exception) {
            ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError)
            try { descriptor?.close() } catch (closeError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", closeError); }
        }

        // Do not reopen a pipe and skip from byte zero for every HTTP range.
        // Materialize it once on the worker thread, then serve all ranges by file seek.
        val cacheFile = synchronized(localPkgCacheLock) {
            val existing = if (localPkgCacheUri == uriKey) localPkgCacheFile else null
            if (existing != null && existing.isFile && existing.length() > end) {
                existing
            } else {
                val expectedSize = fileSize(uri).coerceAtLeast(0L)
                val directory = externalCacheDir?.takeIf { it.isDirectory || it.mkdirs() } ?: cacheDir
                val required = expectedSize.takeIf { it > 0L } ?: (end + 1L)
                val available = try { StatFs(directory.absolutePath).availableBytes } catch (caughtError: Exception) {
                    ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); 0L
                }
                if (required <= 0L || available < required + 16L * 1024L * 1024L) {
                    throw Exception("مصدر الملف لا يدعم القراءة العشوائية، والمساحة الحرة غير كافية لإنشاء نسخة مؤقتة آمنة.")
                }
                val temporary = File.createTempFile("ps4-local-pkg-", ".cache", directory)
                try {
                    val copyStarted = android.os.SystemClock.elapsedRealtimeNanos()
                    var bytesCopied = 0L
                    var readCalls = 0L
                    openPkgInputStream(uri).use { input ->
                        FileOutputStream(temporary).use { output ->
                            val buffer = ByteArray(1024 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                readCalls++
                                if (count < 0) break
                                if (count == 0) continue
                                output.write(buffer, 0, count)
                                bytesCopied += count
                            }
                            output.flush()
                        }
                    }
                    if (expectedSize > 0L && bytesCopied != expectedSize)
                        throw Exception("لم تكتمل النسخة المؤقتة لملف PKG؛ الحجم المقروء لا يطابق الحجم الأصلي.")
                    if (temporary.length() <= end) throw Exception("انتهى مصدر PKG قبل النطاق المطلوب.")
                    ErrorLogManager.record(this@MainActivity, "pkg-range-source-cache", null,
                        "bytes=$bytesCopied; read_calls=$readCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - copyStarted) / 1_000_000}; buffer_bytes=1048576")
                    try { localPkgCacheFile?.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); }
                    localPkgCacheUri = uriKey
                    localPkgCacheFile = temporary
                    temporary
                } catch (error: Exception) {
                    try { temporary.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); }
                    throw error
                }
            }
        }
        if (cacheFile.length() <= end) throw Exception("النطاق المطلوب يتجاوز حجم ملف PKG.")
        return FileInputStream(cacheFile).apply { channel.position(start) }
    }

    private fun openRemotePkgRange(sourceUrl: String, expectedSize: Long, start: Long, end: Long): InputStream {
        if (expectedSize <= 0L || start < 0L || end < start || end >= expectedSize)
            throw Exception("نطاق بيانات PKG أو حجمه المتوقع غير صالح.")
        val connection = try {
            DnsFallbackHttp.open(
                URL(sourceUrl), "GET",
                mapOf("Range" to "bytes=$start-$end", "User-Agent" to "PS4-Transfer-Pro/1.0"),
                connectTimeoutMs = 20000, readTimeoutMs = 60000
            )
        } catch (error: Exception) {
            ErrorLogManager.record(this@MainActivity, "pkg-remote-source-open", error,
                "host=${runCatching { URL(sourceUrl).host }.getOrDefault("unknown")}; range=$start-$end")
            throw error
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw Exception("مصدر PKG أعاد HTTP $code أثناء الإرسال.")
            val rangeHeader = connection.getHeaderField("Content-Range").orEmpty()
            if (code == HttpURLConnection.HTTP_PARTIAL) {
                val match = Regex("bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)", RegexOption.IGNORE_CASE).find(rangeHeader)
                val returnedStart = match?.groupValues?.getOrNull(1)?.toLongOrNull()
                val returnedEnd = match?.groupValues?.getOrNull(2)?.toLongOrNull()
                val returnedTotal = match?.groupValues?.getOrNull(3)?.takeUnless { it == "*" }?.toLongOrNull()
                // A server may legally return a larger range than requested;
                // it must still begin at the requested byte, cover the span and match the known PKG size.
                if (returnedStart != start || returnedEnd == null || returnedEnd < end ||
                    returnedEnd >= expectedSize || (returnedTotal != null && returnedTotal != expectedSize))
                    throw Exception("مصدر PKG أعاد نطاقاً أو حجماً لا يطابق الملف المتوقع.")
            } else if (start == 0L && connection.contentLengthLong > 0L &&
                connection.contentLengthLong != expectedSize) {
                throw Exception("حجم ملف PKG من الرابط لا يطابق الحجم المتوقع.")
            }
            val input = connection.inputStream
            if (code == HttpURLConnection.HTTP_OK && start > 0L) {
                // Some download hosts silently ignore Range and return the whole PKG.
                // Save that response once, then serve later offsets with local file seeks.
                activeRemoteCacheConnections.add(connection)
                try {
                    val cachedFile = synchronized(remotePkgCacheLock) {
                    val existing = remotePkgCacheFile
                    if (remotePkgCacheUrl == sourceUrl && existing != null &&
                        existing.isFile && existing.length() == expectedSize && existing.length() > end) {
                        try { input.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                        connection.disconnect()
                        existing
                    } else {
                        val cacheDirectory = externalCacheDir?.takeIf { it.isDirectory || it.mkdirs() } ?: cacheDir
                        val requiredBytes = expectedSize.coerceAtLeast(end + 1L)
                        val availableBytes = try { StatFs(cacheDirectory.absolutePath).availableBytes } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); 0L }
                        if (requiredBytes <= 0L || availableBytes < requiredBytes + 16L * 1024L * 1024L) {
                            throw Exception("المساحة الحرة غير كافية لتجهيز ملف PKG مؤقتاً. يلزم توفر نحو " +
                                fmt(requiredBytes + 16L * 1024L * 1024L) + " على الهاتف.")
                        }
                        val temp = File.createTempFile("ps4-remote-pkg-", ".cache", cacheDirectory)
                        try {
                            runOnUiThread {
                                setStatus("مصدر ملف PKG لا يدعم تقسيم التحميل؛ جارٍ تجهيز نسخة مؤقتة لتجنب إعادة تنزيل الملف مع كل جزء...")
                            }
                            input.use { source ->
                                FileOutputStream(temp).use { destination ->
                                    val buffer = ByteArray(1024 * 1024)
                                    while (true) {
                                        if (TransferRuntime.cancelRequested)
                                            throw InterruptedException("أُلغيت عملية التثبيت المباشر.")
                                        val count = source.read(buffer)
                                        if (count < 0) break
                                        if (count > 0) destination.write(buffer, 0, count)
                                    }
                                    destination.flush()
                                }
                            }
                            if (temp.length() != expectedSize || temp.length() <= end)
                                throw Exception("حجم ملف PKG الذي جُهز لا يطابق الحجم المتوقع؛ أُوقف التثبيت لحماية الملف.")
                            try { remotePkgCacheFile?.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                            remotePkgCacheUrl = sourceUrl
                            remotePkgCacheFile = temp
                            connection.disconnect()
                            temp
                        } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                            try { temp.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                            throw e
                        }
                    }
                    }
                    return openCachedRemoteRange(cachedFile, start, end)
                } finally {
                    activeRemoteCacheConnections.remove(connection)
                }
            }
            return object : java.io.FilterInputStream(input) {
                override fun close() {
                    try { super.close() } finally { connection.disconnect() }
                }
            }
        } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            connection.disconnect()
            throw e
        }
    }

    private fun startDirectInstallFromUrl(sourceUrl: String, name: String, size: Long) {
        if (queueRunning || directInstallServer != null || directPkgPreparing || urlDownloadRunning || phoneCopyRunning) {
            setStatus("أوقف عملية النقل الحالية أولاً قبل تجهيز حزمة التثبيت.")
            return
        }
        if (size <= 0L) { setStatus("حجم حزمة PKG غير معروف؛ تعذر تجهيزها."); return }
        val available = android.os.StatFs(cacheDir.absolutePath).availableBytes
        if (available < size + 16L * 1024L * 1024L) {
            setStatus("المساحة الحرة في الهاتف لا تكفي لتجهيز الحزمة مؤقتاً. وفر مساحة ثم أعد المحاولة.")
            return
        }
        directPkgPreparing = true
        setStatus("جارٍ تجهيز الحزمة قبل إرسالها إلى PS4...")
        Thread {
            val temp = File(cacheDir, "ps4-direct-source-" + UUID.randomUUID().toString() + ".pkg")
            var connection: HttpURLConnection? = null
            var handedOff = false
            try {
                connection = DnsFallbackHttp.open(URL(sourceUrl), "GET",
                    mapOf("User-Agent" to "PS4-Transfer-Pro/1.0", "Accept" to "application/octet-stream"),
                    15000, 60000)
                val code = connection.responseCode
                if (code !in 200..299) throw Exception("خادم تنزيل الحزمة أعاد HTTP " + code)
                val expected = connection.contentLengthLong
                var received = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(temp).use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            output.write(buffer, 0, count)
                            received += count
                            if (received > size) throw Exception("مصدر PKG أرسل بيانات أكبر من الحجم المتوقع.")
                        }
                        output.fd.sync()
                    }
                }
                if (received != size || (expected > 0L && received != expected))
                    throw Exception("لم يكتمل تنزيل الحزمة المؤقتة: " + fmt(received) + " من " + fmt(size) + ".")
                FileInputStream(temp).use { input ->
                    val magic = ByteArray(4)
                    if (input.read(magic) != 4 || magic[0] != 0x7f.toByte() || magic[1] != 0x43.toByte() ||
                        magic[2] != 0x4e.toByte() || magic[3] != 0x54.toByte())
                        throw Exception("الرابط لم يُرجع ملف PS4 PKG صالحاً.")
                }
                remoteDirectInstallTemp = temp
                handedOff = true
                runOnUiThread {
                    directPkgPreparing = false
                    startDirectInstall(Uri.fromFile(temp), name, size)
                }
            } catch (error: Exception) {
                try { temp.delete() } catch (_: Exception) { }
                directPkgPreparing = false
                val dnsFailure = generateSequence(error as Throwable?) { it.cause }.any {
                    it is java.net.UnknownHostException || it.message?.contains("Unable to resolve host", true) == true
                }
                val reason = if (dnsFailure) "تعذر الاتصال بخادم الحزمة. تحقق من الإنترنت أو جرّب لاحقاً."
                    else (error.message ?: "تعذر تجهيز الملف.")
                setStatus("تعذر تجهيز حزمة التطبيق: " + reason)
            } finally {
                connection?.disconnect()
                if (!handedOff) directPkgPreparing = false
            }
        }.start()
    }

    private fun downloadPs4AppToDownloads(entry: Ps4AppEntry, startNow: Boolean = false) {
        if (isPs4AppSourceOnly(entry)) {
            openPs4AppSource(entry)
            return
        }
        if (queueRunning || urlDownloadRunning || phoneCopyRunning || directInstallServer != null || directPkgPreparing) {
            setStatus("أوقف عملية النقل أو تجهيز التثبيت الحالية أولاً، ثم حاول تنزيل التطبيق.")
            return
        }
        if (!startNow) {
            pendingLibraryDownloadId = entry.id
            setStatus("تم تجهيز تنزيل " + entry.name + ". اضغط «بدء النقل» لبدء تحميل ملف PKG إلى الهاتف.")
            return
        }
        if (entry.uri.isBlank()) {
            val title = if (entry.name.endsWith(".pkg", true)) entry.name else entry.name + ".pkg"
            startUrlDownloadToDownloads(entry.url, title)
            return
        }
        if (Build.VERSION.SDK_INT < 29) {
            pendingLibraryDownloadId = entry.id
            val title = if (entry.name.endsWith(".pkg", true)) entry.name else entry.name + ".pkg"
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_TITLE, title)
            }
            startActivityForResult(intent, 107)
            return
        }
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        queuePaused = false
        urlDownloadPaused = false
        urlDownloadCancelled = false
        urlDownloadRunning = true
        urlDownloadControls?.visibility = View.VISIBLE
        urlPauseButton?.text = tr("إيقاف مؤقت")
        setStatus("جارٍ تنزيل " + entry.name + " إلى مجلد Download...")
        if (!startTransferKeepAlive()) {
            urlDownloadRunning = false
            urlDownloadControls?.visibility = View.GONE
            return
        }
        Thread {
            var connection: HttpURLConnection? = null
            var target: Uri? = null
            var serviceStarted = true
            try {
                val safeName = (if (entry.name.endsWith(".pkg", true)) entry.name else entry.name + ".pkg")
                    .map { if (it in "/\\\\:*?\"<>|") '_' else it }.joinToString("")
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.playstation.package")
                    put(MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/PS4 Transfer Pro")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                target = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw Exception("تعذر إنشاء الملف داخل مجلد Download.")
                val source: InputStream = if (entry.uri.isNotBlank()) {
                    openPkgInputStream(Uri.parse(entry.uri))
                } else {
                    connection = DnsFallbackHttp.open(URL(entry.url), "GET", mapOf("User-Agent" to "PS4-Transfer-Pro/1.0"), 15000, 30000)
                    if (connection!!.responseCode !in 200..299) throw Exception("HTTP " + connection!!.responseCode)
                    connection!!.inputStream
                }
                activeLibraryDownloadInput = source
                val total = connection?.getHeaderFieldLong("Content-Length", entry.size) ?: entry.size
                updateTransferNotification(safeName, 0, "Starting download")
                var copied = 0L
                var ioReadNanos = 0L; var ioWriteNanos = 0L; var ioReadCalls = 0L; var ioWriteCalls = 0L
                val ioStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                var lastSampleTime = android.os.SystemClock.elapsedRealtime()
                var lastSampleBytes = 0L
                var speedBytes = 0.0
                source.use { input ->
                    val output = contentResolver.openOutputStream(target!!, "w")
                        ?: throw Exception("تعذر فتح ملف Download للكتابة.")
                    output.use { out ->
                        val buffer = ByteArray(128 * 1024)
                        var lastUi = 0L
                        while (true) {
                            while ((urlDownloadPaused || TransferRuntime.paused) && !urlDownloadCancelled && !TransferRuntime.cancelRequested) {
                                synchronized(urlDownloadLock) { urlDownloadLock.wait(300L) }
                            }
                            if (urlDownloadCancelled || TransferRuntime.cancelRequested) throw InterruptedException("تم إلغاء تنزيل التطبيق.")
                            val readStarted = android.os.SystemClock.elapsedRealtimeNanos()
                            val count = input.read(buffer)
                            ioReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStarted; ioReadCalls++
                            if (count < 0) break
                            if (urlDownloadCancelled || TransferRuntime.cancelRequested) throw InterruptedException("تم إلغاء تنزيل التطبيق.")
                            val writeStarted = android.os.SystemClock.elapsedRealtimeNanos()
                            out.write(buffer, 0, count)
                            ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStarted; ioWriteCalls++
                            copied += count
                            val elapsedNow = android.os.SystemClock.elapsedRealtime()
                            if (elapsedNow - lastSampleTime >= 300L) {
                                val measured = (copied - lastSampleBytes) / ((elapsedNow - lastSampleTime) / 1000.0)
                                speedBytes = if (speedBytes <= 0.0) measured else speedBytes * 0.65 + measured * 0.35
                                lastSampleTime = elapsedNow
                                lastSampleBytes = copied
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastUi >= 250L) {
                                lastUi = now
                                val percent = if (total > 0L) (copied * 100L / total).toInt().coerceIn(0, 99) else 0
                                val speedLabel = String.format(Locale.US, "%.2f MB/s", speedBytes / 1048576.0)
                                val eta = if (total > copied && speedBytes > 1.0) formatEta(kotlin.math.ceil((total - copied) / speedBytes).toLong()) else if (total > 0L && copied >= total) "0 ثانية" else "جارٍ حساب الوقت..."
                                val detail = fmt(copied) + (if (total > 0L) " / " + fmt(total) else "") + " • " + speedLabel
                                updateTransferNotification(safeName, percent, detail)
                                runOnUiThread {
                                    progress.max = 1000
                                    progress.progress = if (total > 0L) (copied * 1000L / total).toInt().coerceIn(0, 1000) else 0
                                    speedText.text = "تنزيل " + entry.name + " • " + detail + "\n" + tr("الوقت المتبقي: ") + eta
                                }
                            }
                        }
                        val flushStarted = android.os.SystemClock.elapsedRealtimeNanos(); out.flush()
                        ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStarted
                    }
                }
                ErrorLogManager.record(this@MainActivity, "catalog-download-io-metrics", null, "bytes=$copied; read_ms=${ioReadNanos / 1_000_000}; write_ms=${ioWriteNanos / 1_000_000}; read_calls=$ioReadCalls; write_calls=$ioWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - ioStartedNanos) / 1_000_000}")
                if (copied <= 0L) throw Exception("تم استلام ملف فارغ.")
                if (total > 0L && copied != total) throw Exception("التنزيل غير مكتمل: تم استلام " + fmt(copied) + " من " + fmt(total))
                // Validate locally saved catalog packages too; URL downloads already validate their PKG header.
                val pkgMagic = ByteArray(4)
                val headerBytesRead = contentResolver.openInputStream(target!!)?.use { input ->
                    var read = 0
                    while (read < pkgMagic.size) {
                        val count = input.read(pkgMagic, read, pkgMagic.size - read)
                        if (count < 0) break
                        read += count
                    }
                    read
                } ?: 0
                if (headerBytesRead != 4 || pkgMagic[0] != 0x7f.toByte() || pkgMagic[1] != 0x43.toByte() ||
                    pkgMagic[2] != 0x4e.toByte() || pkgMagic[3] != 0x54.toByte())
                    throw Exception("الملف المحفوظ ليس حزمة PS4 PKG صحيحة؛ حُذف الملف غير الصالح.")
                contentResolver.update(target!!, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                updateTransferNotification(safeName, 100, "Download complete")
                postDownloadCompleteNotification(entry.name)
                setStatus("اكتمل تنزيل " + entry.name + " داخل Download/PS4 Transfer Pro.")
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                target?.let { try { contentResolver.delete(it, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);} }
                if (urlDownloadCancelled || TransferRuntime.cancelRequested || e is InterruptedException) {
                    setStatus("تم إلغاء تنزيل " + entry.name + " وحذف الملف الجزئي.")
                } else {
                    setStatus("فشل تنزيل " + entry.name + ": " + (e.message ?: "خطأ غير معروف"))
                }
            } finally {
                activeLibraryDownloadInput = null
                connection?.disconnect()
                urlDownloadRunning = false
                urlDownloadPaused = false
                val cancelled = urlDownloadCancelled || TransferRuntime.cancelRequested
                urlDownloadCancelled = cancelled
                TransferRuntime.cancelRequested = false
                TransferRuntime.paused = false
                synchronized(urlDownloadLock) { urlDownloadLock.notifyAll() }
                runOnUiThread {
                    urlDownloadControls?.visibility = View.GONE
                    urlPauseButton?.text = tr("إيقاف مؤقت")
                    if (::speedText.isInitialized) speedText.text = ""
                    if (::progress.isInitialized) progress.progress = 0
                }
                if (serviceStarted) stopTransferKeepAlive()
            }
        }.start()
    }

    private fun postDownloadCompleteNotification(appName: String, title: String = "اكتمل التنزيل", detail: String = appName + " • Download/PS4 Transfer Pro") {
        try {
            val channelId = "ps4_transfer_completed"
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    android.app.NotificationChannel(channelId, "اكتملت التنزيلات", android.app.NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            val pending = launch?.let {
                android.app.PendingIntent.getActivity(this, 4202, it,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_IMMUTABLE else 0))
            }
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                android.app.Notification.Builder(this, channelId)
            } else {
                android.app.Notification.Builder(this)
            }
            builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(detail)
                .setAutoCancel(true)
                .setContentIntent(pending)
            manager.notify(4202, builder.build())
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
    }

    private fun downloadPs4AppToUri(entry: Ps4AppEntry, targetUri: Uri) {
        if (urlDownloadRunning || queueRunning || phoneCopyRunning || directInstallServer != null) {
            setStatus("أنه عملية النقل أو التثبيت الحالية أولاً ثم حاول التنزيل.")
            return
        }
        if (!startTransferKeepAlive()) return
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        urlDownloadPaused = false
        urlDownloadCancelled = false
        urlDownloadRunning = true
        urlDownloadControls?.visibility = View.VISIBLE
        urlPauseButton?.text = tr("إيقاف مؤقت")
        setStatus("بدأ تنزيل " + entry.name + " إلى الهاتف.")
        Thread {
            var connection: HttpURLConnection? = null
            var input: InputStream? = null
            var copied = 0L
            var ioReadNanos = 0L; var ioWriteNanos = 0L; var ioReadCalls = 0L; var ioWriteCalls = 0L
            val ioStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
            var completed = false
            var failure: String? = null
            val expectedSize = entry.size.takeIf { it > 0L } ?: -1L
            val header = ByteArray(4)
            var headerRead = 0
            try {
                if (entry.uri.isNotBlank()) {
                    input = contentResolver.openInputStream(Uri.parse(entry.uri))
                        ?: throw Exception("تعذر فتح ملف PKG.")
                } else {
                    connection = DnsFallbackHttp.open(URL(entry.url), "GET", mapOf("User-Agent" to "PS4-Transfer-Pro/1.0"), 15000, 30000)
                    if (connection!!.responseCode !in 200..299) throw Exception("HTTP " + connection!!.responseCode)
                    input = connection!!.inputStream
                }
                activeLibraryDownloadInput = input
                val output = contentResolver.openOutputStream(targetUri, "wt")
                    ?: throw Exception("تعذر إنشاء الملف على الهاتف.")
                input!!.use { source ->
                    output.use { destination ->
                        val buffer = ByteArray(128 * 1024)
                        while (!urlDownloadCancelled && !TransferRuntime.cancelRequested) {
                            synchronized(urlDownloadLock) {
                                while ((urlDownloadPaused || TransferRuntime.paused) &&
                                    !urlDownloadCancelled && !TransferRuntime.cancelRequested) {
                                    urlDownloadLock.wait(500L)
                                }
                            }
                            if (urlDownloadCancelled || TransferRuntime.cancelRequested) break
                            val readStarted = android.os.SystemClock.elapsedRealtimeNanos()
                            val count = source.read(buffer)
                            ioReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStarted; ioReadCalls++
                            if (count < 0) {
                                completed = true
                                break
                            }
                            if (count == 0) continue
                            if (headerRead < header.size) {
                                val take = minOf(header.size - headerRead, count)
                                System.arraycopy(buffer, 0, header, headerRead, take)
                                headerRead += take
                            }
                            val writeStarted = android.os.SystemClock.elapsedRealtimeNanos()
                            destination.write(buffer, 0, count)
                            ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStarted; ioWriteCalls++
                            copied += count
                            val percent = if (expectedSize > 0L) (copied * 100L / expectedSize).toInt().coerceIn(0, 99) else 0
                            updateTransferNotification(entry.name, percent, fmt(copied) +
                                if (expectedSize > 0L) " / " + fmt(expectedSize) else "")
                            runOnUiThread {
                                progress.max = 1000
                                progress.progress = if (expectedSize > 0L)
                                    ((copied.toDouble() / expectedSize) * 1000.0).toInt().coerceIn(0, 1000) else 0
                                speedText.text = "تنزيل " + entry.name + "\n" + fmt(copied) +
                                    if (expectedSize > 0L) " / " + fmt(expectedSize) else ""
                            }
                        }
                        val flushStarted = android.os.SystemClock.elapsedRealtimeNanos(); destination.flush()
                        ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStarted
                    }
                }
                ErrorLogManager.record(this@MainActivity, "catalog-download-uri-io-metrics", null, "bytes=$copied; read_ms=${ioReadNanos / 1_000_000}; write_ms=${ioWriteNanos / 1_000_000}; read_calls=$ioReadCalls; write_calls=$ioWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - ioStartedNanos) / 1_000_000}")
                if (urlDownloadCancelled || TransferRuntime.cancelRequested) {
                    try { contentResolver.delete(targetUri, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                    setStatus("تم إلغاء تنزيل " + entry.name + " وحذف الملف الجزئي إن أمكن.")
                } else if (completed) {
                    if (headerRead != 4 || header[0] != 0x7f.toByte() ||
                        header[1] != 0x43.toByte() || header[2] != 0x4e.toByte() ||
                        header[3] != 0x54.toByte()) {
                        try { contentResolver.delete(targetUri, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                        throw Exception("المصدر لا يحتوي على ترويسة PS4 PKG صحيحة؛ حُذف الملف غير الصالح.")
                    }
                    if (expectedSize > 0L && copied != expectedSize)
                        throw Exception("حجم التنزيل لا يطابق الحجم المتوقع؛ حُذف الملف غير المكتمل.")
                    postDownloadCompleteNotification(entry.name)
                    recordTransfer("تنزيل تطبيق PS4", entry.name)
                    setStatus("اكتمل تنزيل " + entry.name + " إلى الهاتف • " + fmt(copied))
                }
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                failure = e.message ?: "خطأ غير معروف"
                try { contentResolver.delete(targetUri, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                if (!urlDownloadCancelled && !TransferRuntime.cancelRequested)
                    setStatus("فشل تنزيل PKG: " + failure)
            } finally {
                activeLibraryDownloadInput = null
                try { input?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                connection?.disconnect()
                urlDownloadConnection = null
                val wasCancelled = urlDownloadCancelled || TransferRuntime.cancelRequested
                urlDownloadRunning = false
                urlDownloadPaused = false
                urlDownloadCancelled = wasCancelled
                TransferRuntime.cancelRequested = false
                TransferRuntime.paused = false
                synchronized(urlDownloadLock) { urlDownloadLock.notifyAll() }
                runOnUiThread {
                    urlDownloadControls?.visibility = View.GONE
                    urlPauseButton?.text = tr("إيقاف مؤقت")
                    if (::speedText.isInitialized) speedText.text = ""
                    if (::progress.isInitialized) progress.progress = 0
                }
                stopTransferKeepAlive()
            }
        }.start()
    }

    private fun moveNavIndicator(index: Int, animated: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) moveNavIndicator(index, animated) }
            return
        }
        val container = navContainer ?: return
        val indicator = navIndicator ?: return
        if (!::navBtns.isInitialized || index !in navBtns.indices) return
        val button = navBtns[index]
        if (container.width <= 0 || button.width <= 0) {
            container.post { moveNavIndicator(index, animated) }
            return
        }
        val targetWidth = (button.width + 6).coerceAtLeast(1)
        val params = indicator.layoutParams as FrameLayout.LayoutParams
        if (params.width != targetWidth) {
            params.width = targetWidth
            indicator.layoutParams = params
        }
        val targetX = button.left - 3f
        indicator.animate().cancel()
        if (animated) { indicator.setLayerType(View.LAYER_TYPE_HARDWARE, null); indicator.animate().translationX(targetX).setDuration(145L).setInterpolator(android.view.animation.DecelerateInterpolator(1.5f)).start() }
        else indicator.translationX = targetX
    }

    private fun showPage(index: Int) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) showPage(index) }
            return
        }
        if (index !in pages.indices) return
        historyDialog?.dismiss(); historyDialog = null
        navigationCount++
        for (i in pages.indices) (pages[i].parent as View).visibility = if (i == index) View.VISIBLE else View.GONE
        val navIndex = navPageIndices.indexOf(index)
        if (navIndex >= 0) {
            selectedPageIndex = navIndex
            for(i in navBtns.indices){
                val selected=i==navIndex
                navBtns[i].setTextColor(if(selected)Color.WHITE else Color.parseColor("#C7D2E2"))
                navBtns[i].background=rounded(Color.TRANSPARENT,12f)
                val item = navBtns[i].parent as? LinearLayout
                item?.background = rounded(if(selected)Color.parseColor("#16345D")else Color.TRANSPARENT,16f)
                (item?.getChildAt(0) as? ImageView)?.setImageDrawable(materialIconDrawable(listOf("settings","folder","apps","upload")[i],if(selected)Color.WHITE else Color.parseColor("#C7D2E2"),22))
            }
            moveNavIndicator(navIndex,true)
        }
        filesBackButton.visibility = if (index == 2) View.VISIBLE else View.GONE
        filesFloatingBackButton.visibility = View.GONE
        updateFloatingPasteButton()
        if (index == 2) {
            updateFileSourceTabs()
            if (!filesVisited) { filesVisited = true; if (showingPhoneFiles) showPhoneFiles() else showFiles() }
        } else if (index == 4) {
            if (!appsVisited) {
                appsVisited = true
                renderPs4Apps()
            }
            // Refresh the catalogue in the background on first entry / after its six-hour TTL.
            // Cover requests are started by renderPs4Apps immediately, without waiting for sorting.
            refreshPs4AppCatalog()
        }
    }

    private fun updateFloatingPasteButton() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) updateFloatingPasteButton() }
            return
        }
        val visiblePage = pages.getOrNull(2)?.parent as? View
        val show = visiblePage?.visibility == View.VISIBLE && !showingPhoneFiles &&
            (pendingPhoneCopyUri != null || pendingRemoteCopyPath != null)
        filesFloatingPasteButton?.visibility = View.GONE
        filesFloatingPasteButton?.isEnabled = false
    }

    private fun openExternal(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); setStatus("تعذر فتح الرابط. تحقق من وجود متصفح أو Keeper.") }
    }
    private fun openSupportWallet() {
        openExternal("https://app.tonkeeper.com/transfer/UQAaudGJwDeqpZrgJH0YYhk7wVX_BYqV8fojCbBE-E6eRsGp")
    }
    private fun showUsageGuide() {
        startActivity(Intent(this, UsageGuideActivity::class.java)
            .putExtra(UsageGuideActivity.EXTRA_LANGUAGE, appLanguage()))
    }

    private fun saveAll() {
        pathText.text = "📁 " + (if (currentPath == "/") "المجلد الرئيسي (/)" else currentPath)
        getSharedPreferences("ps4", MODE_PRIVATE).edit()
            .putString("ip", ipInput.text.toString())
            .putString("port", portInput.text.toString())
            .putString("dest", destInput.text.toString()).apply()
    }

    private fun setStatus(t: String) {
        if (BuildConfig.DEBUG && (t.startsWith("فشل") || t.startsWith("تعذر") || t.startsWith("خطأ") || t.startsWith("Failed") || t.startsWith("Unable") || t.startsWith("Error"))) {
            ErrorLogManager.record(this, "status-error", null, t)
        }
        runOnUiThread {
            val english = appLanguage() == "en"
            val message = if (english) translateStatus(t) else t
            statusText.text = (if (english) "Status: " else "الحالة: ") + "\u2068" + message + "\u2069"
        }
    }

    private fun setConnectionStatus(message: String, success: Boolean? = null) {
        runOnUiThread {
            connStatusText.text="\u2068" + tr(message) + "\u2069"
            connStatusText.setTextColor(if(success==true)Color.parseColor("#4CAF50")else if(success==false)Color.parseColor("#FF6B6B")else Color.WHITE)
            ps4ConnectionVerified=success==true
            homeConnectionStatus?.text=if(ps4ConnectionVerified)"● FTP متصل" else if(success==false)"● FTP لا يرد" else "● غير متصل"
            homeConnectionStatus?.setTextColor(if(ps4ConnectionVerified)Color.parseColor("#34D399")else Color.parseColor("#E0A84E"))
            if(::ipInput.isInitialized) homeIpValue?.text = if (success == true) ipInput.text?.toString().orEmpty()
                else getSharedPreferences("ps4", MODE_PRIVATE).getString("ip", "").orEmpty().ifBlank { "لم يتم العثور على PS4 بعد" }
        }
    }

    private fun translateStatus(message: String): String {
        val prefixes = listOf(
            "جارٍ رفع:" to "Uploading:",
            "تم تجهيز خادم الملف. جارٍ إرسال أمر التثبيت إلى PS4..." to "File server is ready. Sending the install request to PS4...",
            "قبل PS4 طلب التثبيت. جارٍ إرسال " to "PS4 accepted the install request. Sending ",
            "أرسل PS4 جميع بيانات الملف. تحقق من شاشة التنزيلات على الجهاز لاكتمال التثبيت." to "PS4 received all package data. Check the console Downloads screen to confirm installation.",
            "فشل بدء التثبيت المباشر:" to "Could not start direct installation:",
            "جارٍ تنزيل " to "Downloading ",
            "تم تنزيل " to "Downloaded ",
            "فشل التنزيل:" to "Download failed:",
            "تمت إضافة " to "Added ",
            "فشل نقل " to "Transfer failed for ",
            "تنبيه: بطارية الهاتف منخفضة (" to "Warning: phone battery is low (",
            "توقف مركز النقل:" to "Transfer center stopped:",
            "تعذر تشغيل خدمة النقل في الخلفية:" to "Could not start background transfer service:",
            "فشل جلب القائمة:" to "Could not load file list:",
            "تم جلب " to "Loaded ",
            "تم إنشاء المجلد:" to "Created folder:",
            "فشل إنشاء المجلد:" to "Could not create folder:",
            "تم الحذف:" to "Deleted:",
            "فشل الحذف:" to "Delete failed:",
            "فشلت إعادة التسمية:" to "Rename failed:",
            "تمت إعادة التسمية بنجاح" to "Rename completed successfully",
            "تم إيقاف قائمة النقل مؤقتاً." to "Transfer queue paused.",
            "تمت متابعة قائمة النقل." to "Transfer resumed.",
            "لا يوجد نقل جارٍ لإيقافه." to "No active transfer to pause.",
            "لا توجد ملفات جاهزة للنقل." to "No files are ready to transfer.",
            "اكتمل نقل الملفات الموجودة في القائمة." to "All queued files have been transferred.",
            "مسح قائمة النقل" to "Clear transfer queue",
            "توجد ملفات فاشلة. استخدم «إعادة محاولة الفاشل» لبدء نقلها مجدداً." to "Some files failed. Use Retry failed files to try again.",
            "جارٍ اختبار الاتصال..." to "Testing connection...",
            "الاتصال ناجح" to "Connection successful",
            "فشل الاتصال:" to "Connection failed:",
            "جارٍ تحديد شبكة Wi-Fi والبحث عن جهاز PS4..." to "Searching the local Wi-Fi network for PS4...",
            "لم يتم العثور على PS4." to "PS4 was not found.",
            "تعذر البحث عن PS4:" to "Could not search for PS4:",
            "جارٍ جلب قائمة الملفات..." to "Loading file list...",
            "فشل جلب القائمة:" to "Could not load the list:",
            "اكتمل الرفع بنجاح" to "Upload completed successfully",
            "فشل الرفع:" to "Upload failed:"
        )
        val match = prefixes.firstOrNull { message.startsWith(it.first) }
        return if (match != null) match.second + message.removePrefix(match.first) else tr(message)
    }

    private fun ps4Ip(): String {
        val host = ipInput.text.toString().trim()
        val parsed = host.split(".")
        if (parsed.size != 4 || parsed.any { part ->
                part.isEmpty() || part.length > 3 || part.any { !it.isDigit() } ||
                    (part.toIntOrNull() ?: 256) !in 0..255
            }) {
            throw IllegalArgumentException("عنوان IP غير صالح. أدخل عنوان IPv4 مثل 192.168.1.13")
        }
        return parsed.joinToString(".") { it.toInt().toString() }
    }

    private fun ftpPort(): Int {
        val raw = portInput.text.toString().trim()
        val port = raw.toIntOrNull() ?: throw IllegalArgumentException("منفذ FTP غير صالح.")
        if (port !in 1..65535) throw IllegalArgumentException("منفذ FTP يجب أن يكون بين 1 و65535.")
        return port
    }
    private fun destPath(): String {
        val raw = destInput.text.toString().trim().ifEmpty { "/" }
        if (!raw.startsWith("/") || raw.contains("\r") || raw.contains("\n") || raw.contains("\u0000")) {
            throw IllegalArgumentException("مسار الوجهة غير صالح. استخدم مساراً يبدأ بـ /.")
        }
        if (raw.split("/").any { it == "." || it == ".." }) {
            throw IllegalArgumentException("مسار الوجهة لا يمكن أن يحتوي على . أو ..")
        }
        return raw.trimEnd('/').ifEmpty { "/" }
    }

    private fun safeRemoteName(name: String): String {
        val value = name.trim()
        if (value.isEmpty() || value == "." || value == ".." || value.contains("/") ||
            value.contains("\\") || value.contains("\r") || value.contains("\n") || value.contains("\u0000")) {
            throw IllegalArgumentException("اسم الملف غير صالح.")
        }
        return value
    }

    private fun askName(title: String, action: (String) -> Unit) {
        val input = EditText(this)
        showDarkDialog(AlertDialog.Builder(this)
            .setTitle(tr(title))
            .setView(input)
            .setPositiveButton(tr("موافق")) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) action(name)
            }
            .setNegativeButton("إلغاء", null))
    }

    private fun discover() {
        val port = portInput.text.toString().trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            setConnectionStatus("أدخل رقم منفذ صالحاً قبل البحث.", false)
            return
        }
        if (discoveryRunning) {
            setConnectionStatus("البحث عن PS4 جارٍ بالفعل.")
            return
        }
        discoveryRunning = true
        saveAll()
        val savedIp = try { ps4Ip() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); "" }
        setConnectionStatus("جارٍ البحث عن عنوان IP...")
        Thread {
            var executor: java.util.concurrent.ExecutorService? = null
            try {
                val hosts = linkedSetOf<String>()
                val localSubnetPrefixes = linkedSetOf<String>()
                val interfaces = NetworkInterface.getNetworkInterfaces()
                    ?: throw Exception("تعذر الوصول إلى معلومات الشبكة.")
                while (interfaces.hasMoreElements()) {
                    val network = interfaces.nextElement()
                    val interfaceName = network.name.lowercase(Locale.US)
                    val isExcludedInterface = interfaceName.startsWith("lo") ||
                        interfaceName.startsWith("tun") || interfaceName.startsWith("rmnet") ||
                        interfaceName.startsWith("ccmni") || interfaceName.startsWith("pdp")
                    if (!network.isUp || network.isLoopback || isExcludedInterface) continue
                    for (interfaceAddress in network.interfaceAddresses) {
                        val address = interfaceAddress.address
                        if (address !is Inet4Address || !address.isSiteLocalAddress ||
                            address.isLoopbackAddress || address.isLinkLocalAddress) continue
                        localSubnetPrefixes.add(address.hostAddress.substringBeforeLast('.'))
                        val prefix = interfaceAddress.networkPrefixLength.toInt().coerceIn(1, 30)
                        // Scan the actual subnet for normal home networks; cap unusually large
                        // subnets to the phone's /24 segment to avoid a 65K-host scan.
                        val scanPrefix = if (prefix >= 22) prefix else 24
                        val mask = (-1L shl (32 - scanPrefix)) and 0xFFFFFFFFL
                        val bytes = address.address
                        val localIp = ((bytes[0].toLong() and 255L) shl 24) or
                            ((bytes[1].toLong() and 255L) shl 16) or
                            ((bytes[2].toLong() and 255L) shl 8) or
                            (bytes[3].toLong() and 255L)
                        val subnet = localIp and mask
                        val broadcast = subnet or (mask.inv() and 0xFFFFFFFFL)
                        var candidate = subnet + 1L
                        while (candidate < broadcast) {
                            if (candidate != localIp) {
                                hosts.add(
                                    ((candidate ushr 24) and 255L).toString() + "." +
                                    ((candidate ushr 16) and 255L).toString() + "." +
                                    ((candidate ushr 8) and 255L).toString() + "." +
                                    (candidate and 255L).toString()
                                )
                            }
                            candidate++
                        }
                    }
                }
                if (hosts.isEmpty()) throw Exception("لم يتم العثور على شبكة Wi-Fi محلية قابلة للفحص.")
                if (savedIp.isNotBlank() && hasFtpService(savedIp, port)) {
                    runOnUiThread {
                        ipInput.setText(savedIp)
                        saveAll()
                        setConnectionStatus("عنوان الجهاز المحفوظ يستجيب لخادم FTP: " + savedIp, true)
                    }
                    return@Thread
                }
                val candidates = hosts.filter { it != savedIp }.sortedWith(
                    compareBy<String> { if (localSubnetPrefixes.contains(it.substringBeforeLast('.'))) 0 else 1 }
                        .thenBy { if (it.substringBeforeLast('.') == savedIp.substringBeforeLast('.')) 0 else 1 }
                        .thenBy { kotlin.math.abs((it.substringAfterLast('.').toIntOrNull() ?: 0) - (savedIp.substringAfterLast('.').toIntOrNull() ?: 1)) }
                )
                executor = Executors.newFixedThreadPool(48)
                val completion = ExecutorCompletionService<String?>(executor)
                candidates.forEach { host ->
                    completion.submit(Callable { if (hasFtpService(host, port)) host else null })
                }
                var completed = 0
                var foundIp: String? = null
                while (completed < candidates.size && foundIp == null) {
                    val future = completion.poll(250, TimeUnit.MILLISECONDS)
                    if (future != null) {
                        completed++
                        val candidateHost = try { future.get() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
                        if (candidateHost != null) foundIp = candidateHost
                        if (completed % 24 == 0 || completed == candidates.size) {
                            setConnectionStatus("جارٍ البحث عن عنوان IP...")
                        }
                    }
                }
                if (foundIp != null) {
                    val discoveredIp = foundIp
                    runOnUiThread {
                        ipInput.setText(discoveredIp)
                        saveAll()
                        setConnectionStatus("تم العثور على خادم FTP يستجيب عند: " + discoveredIp +
                            " • تأكد أن هذا هو جهاز PS4 المقصود.", true)
                    }
                } else {
                    setConnectionStatus("لم يتم العثور على خادم FTP على المنفذ المحدد. تأكد من تشغيل خادم FTP على PS4 وأن الهاتف والجهاز على الشبكة نفسها.", false)
                }
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setConnectionStatus("تعذر البحث عن PS4: " + (e.message ?: "تحقق من اتصال Wi-Fi."), false)
            } finally {
                executor?.shutdownNow()
                discoveryRunning = false
            }
        }.start()
    }

    private fun hasFtpService(host: String, port: Int): Boolean {
        val socket = Socket()
        return try {
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(host, port), 250)
            socket.soTimeout = 350
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
            val writer = socket.getOutputStream()
            fun readFtpReply(): String {
                var line = reader.readLine() ?: return ""
                if (line.length > 3 && line[3] == '-') {
                    val code = line.substring(0, 3)
                    repeat(20) {
                        val next = reader.readLine() ?: return line
                        line = next
                        if (next.length > 3 && next.substring(0, 3) == code && next[3] == ' ') return line
                    }
                }
                return line
            }
            // A valid FTP 220 banner is sufficient to identify the console service.
            // Avoid USER/PASS/PWD round-trips for every candidate on the subnet.
            readFtpReply().startsWith("220")
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
            false
        } finally {
            try { socket.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        }
    }

    private fun testConnection() {
        saveAll()
        val host = try { ps4Ip() } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setConnectionStatus(e.message ?: "عنوان IP غير صالح", false); return }
        val port = try { ftpPort() } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setConnectionStatus(e.message ?: "منفذ FTP غير صالح", false); return }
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
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                val reason = (e.message?.takeIf { it.isNotBlank() } ?: "تعذر الوصول إلى خادم FTP").take(120)
                setConnectionStatus("✕ فشل الاتصال: " + reason, false)
            }
        }.start()
    }

    private fun launchDocumentPicker(requestCode: Int, multiple: Boolean) {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                if (multiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(intent, requestCode)
        } catch (e: android.content.ActivityNotFoundException) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            setStatus("لا يوجد مدير ملفات يدعم اختيار المستندات على هذا الهاتف.")
        } catch (e: SecurityException) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            setStatus("رفض Android فتح منتقي الملفات. تحقق من صلاحيات التطبيق.")
        } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            setStatus("تعذر فتح منتقي الملفات: " + (e.message ?: "خطأ غير معروف"))
        }
    }

    private fun pickPkgForInstall() = launchDocumentPicker(102, false)
    private fun pickFiles() = launchDocumentPicker(100, true)

    @SuppressLint("WrongConstant") // Intent flags are filtered to the two SAF persistable-grant bits below.
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode == 100 || requestCode == 102) && resultCode == RESULT_OK) {
            val selected = mutableListOf<Uri>()
            try {
                data?.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) clip.getItemAt(i)?.uri?.let(selected::add)
                }
                if (selected.isEmpty()) data?.data?.let(selected::add)
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setStatus("تعذر قراءة نتيجة اختيار الملف: " + (e.message ?: "بيانات غير صالحة"))
                return
            }
            if (selected.isEmpty()) {
                setStatus("لم يتم اختيار ملف.")
                return
            }
            selected.forEach { uri ->
                try {
                    val flags = data?.flags ?: 0
                    val granted = flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
                    if (granted != 0) contentResolver.takePersistableUriPermission(uri, granted)
                } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); /* temporary URI grant remains usable for this session */ }
            }
            if (requestCode == 100) {
                enqueueFiles(selected)
                setStatus("جارٍ فحص الملفات المختارة وإضافتها إلى قائمة الانتظار...")
            } else {
                val uri = selected.first()
                Thread {
                    try {
                        val name = fileName(uri)
                        if (!name.lowercase(Locale.ROOT).endsWith(".pkg")) throw Exception("الملف المحدد ليس ملف PKG.")
                        val size = fileSize(uri)
                        if (size <= 0L) throw Exception("تعذر معرفة حجم الملف أو أن الملف فارغ.")
                        contentResolver.openInputStream(uri)?.use { input ->
                            if (input.read() < 0) throw Exception("ملف PKG فارغ أو غير قابل للقراءة.")
                        } ?: throw Exception("تعذر فتح ملف PKG للقراءة.")
                        runOnUiThread {
                            pendingDirectInstallUri = uri
                            pendingDirectInstallName = name
                            pendingDirectInstallSize = size
                            setStatus("تم اختيار ملف PKG بنجاح: " + name + " • " + fmt(size) + ". اضغط بدء النقل.")
                        }
                    } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                        runOnUiThread {
                            pendingDirectInstallUri = null
                            pendingDirectInstallName = ""
                            pendingDirectInstallSize = 0L
                            setStatus("تعذر تجهيز ملف PKG: " + (e.message ?: "خطأ في مزود الملفات."))
                        }
                    }
                }.start()
            }
        } else if (requestCode == 101 && resultCode == RESULT_OK && data?.data != null) {
            val targetUri = data.data!!
            val remoteName = pendingDownloadName
            Thread {
                try {
                    ftp { f ->
                        val remotePath = currentPath.trimEnd('/') + "/" + remoteName
                        val sizeReply = f.send("SIZE " + remotePath)
                        val total = if (sizeReply.startsWith("213")) sizeReply.substringAfter("213").trim().toLongOrNull() ?: -1L else -1L
                        val ds = f.data()
                        val response = f.send("RETR " + remotePath)
                        if (!response.startsWith("1")) { ds.close(); throw Exception("تعذر بدء التنزيل: " + response) }
                        val output = contentResolver.openOutputStream(targetUri) ?: throw Exception("تعذر إنشاء الملف على الهاتف")
                        var received = 0L
                        var ioReadNanos = 0L; var ioWriteNanos = 0L; var ioReadCalls = 0L; var ioWriteCalls = 0L
                        val ioStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                        var lastSampleTime = android.os.SystemClock.elapsedRealtime()
                        var lastSampleBytes = 0L
                        var speedBytes = 0.0
                        var lastUi = 0L
                        BufferedInputStream(ds.getInputStream(), 1024 * 1024).use { input ->
                            BufferedOutputStream(output, 1024 * 1024).use { out ->
                                val buffer = ByteArray(256 * 1024)
                                while (true) {
                                    val readStarted = android.os.SystemClock.elapsedRealtimeNanos()
                                    val count = input.read(buffer)
                                    ioReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStarted; ioReadCalls++
                                    if (count < 0) break
                                    val writeStarted = android.os.SystemClock.elapsedRealtimeNanos()
                                    out.write(buffer, 0, count)
                                    ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStarted; ioWriteCalls++
                                    received += count
                                    val now = android.os.SystemClock.elapsedRealtime()
                                    if (now - lastSampleTime >= 300L || (total > 0L && received >= total)) {
                                        val measured = (received - lastSampleBytes) / ((now - lastSampleTime).coerceAtLeast(1L) / 1000.0)
                                        speedBytes = if (speedBytes == 0.0) measured else speedBytes * 0.45 + measured * 0.55
                                        lastSampleTime = now
                                        lastSampleBytes = received
                                    }
                                    if (now - lastUi >= 250L) {
                                        lastUi = now
                                        val eta = if (total > received && speedBytes > 1.0) formatEta(kotlin.math.ceil((total - received) / speedBytes).toLong()) else if (total > 0L && received >= total) "0 ثانية" else "جارٍ حساب الوقت..."
                                        runOnUiThread {
                                            progress.max = 1000
                                            progress.progress = if (total > 0L) ((received.toDouble() / total) * 1000.0).toInt().coerceIn(0, 1000) else 0
                                            speedText.text = "تنزيل: " + remoteName + "\n" + fmt(received) + (if (total > 0L) " / " + fmt(total) else "") +
                                                " • " + String.format(Locale.US, "%.2f MB/s", speedBytes / 1048576.0) +
                                                "\n" + tr("الوقت المتبقي: ") + eta
                                        }
                                    }
                                }
                                val flushStarted = android.os.SystemClock.elapsedRealtimeNanos(); out.flush()
                                ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStarted
                            }
                        }
                        ErrorLogManager.record(this@MainActivity, "ps4-to-phone-ftp-download-io-metrics", null, "bytes=$received; read_ms=${ioReadNanos / 1_000_000}; write_ms=${ioWriteNanos / 1_000_000}; read_calls=$ioReadCalls; write_calls=$ioWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - ioStartedNanos) / 1_000_000}")
                        ds.close()
                        val completed = f.readReply()
                        if (!completed.startsWith("2")) throw Exception("اكتمل النقل بشكل غير مؤكد: " + completed)
                        recordTransfer("تنزيل", remoteName)
                        setStatus("تم تنزيل " + remoteName + " بنجاح • " + fmt(received))
                    }
                } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus("فشل التنزيل: " + e.message) }
            }.start()
        } else if (requestCode == 103 && resultCode == RESULT_OK && data?.data != null) {
            val targetUri = data.data!!
            try { contentResolver.takePersistableUriPermission(targetUri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            startUrlDownload(pendingUrlDownload, targetUri, pendingUrlDownloadName)
        } else if (requestCode == 107 && resultCode == RESULT_OK && data?.data != null) {
            val entry = loadPs4Apps().firstOrNull { it.id == pendingLibraryDownloadId }
            pendingLibraryDownloadId = null
            if (entry != null) downloadPs4AppToUri(entry, data.data!!)
        } else if (requestCode == 105 && resultCode == RESULT_OK && data?.data != null) {
            val treeUri = data.data!!
            val hasReadGrant = (data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0
            val hasWriteGrant = (data.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0
            val persistedFlags = when {
                hasReadGrant && hasWriteGrant -> Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                hasReadGrant -> Intent.FLAG_GRANT_READ_URI_PERMISSION
                hasWriteGrant -> Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                else -> Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            }
            try { contentResolver.takePersistableUriPermission(treeUri, persistedFlags) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            val hasGrant = contentResolver.persistedUriPermissions.any { it.uri == treeUri && it.isReadPermission }
            if (!hasGrant) {
                phoneTreeUri = null
                getSharedPreferences("ps4", MODE_PRIVATE).edit().remove("phone_tree_uri").apply()
                setStatus("لم يتم منح إذن قراءة مجلد الهاتف. اختر المجلد ووافق على السماح بالوصول.")
                showPhoneFiles()
                return
            }
            phoneTreeUri = treeUri
            phoneCurrentDocId = try { DocumentsContract.getTreeDocumentId(treeUri) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
            phoneFolderStack.clear()
            getSharedPreferences("ps4", MODE_PRIVATE).edit().putString("phone_tree_uri", treeUri.toString()).apply()
            showingPhoneFiles = true
            showPage(2)
        }
    }

    private fun showUrlDownloadDialog() {
        val urlInput = input("").apply {
            hint = "https://example.com/file.pkg"
            setSingleLine(true)
        }
        showDarkDialog(AlertDialog.Builder(this)
            .setTitle("تنزيل ملف من رابط")
            .setMessage("أدخل رابط تنزيل مباشر يبدأ بـ http أو https.")
            .setView(urlInput)
            .setPositiveButton("التالي") { _, _ ->
                val value = urlInput.text.toString().trim()
                val parsed = try { URL(value) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
                if (parsed == null || (parsed.protocol != "http" && parsed.protocol != "https")) {
                    setStatus("الرابط غير صالح. استخدم رابط HTTP أو HTTPS مباشر.")
                    return@setPositiveButton
                }
                pendingUrlDownload = value
                pendingUrlDownloadName = try {
                    java.net.URLDecoder.decode(parsed.path.substringAfterLast('/').ifBlank { "download.bin" }, "UTF-8")
                } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); "download.bin" }
                pendingUrlStart = true
                setStatus("تم تجهيز الرابط: " + pendingUrlDownloadName + ". اضغط «بدء النقل» لبدء التنزيل.")
            }
            .setNegativeButton("إلغاء", null))
    }

    private fun startUrlDownloadToDownloads(url: String, name: String) {
        if (Build.VERSION.SDK_INT < 29) {
            pendingUrlDownload = url
            pendingUrlDownloadName = name
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_TITLE, name)
            }
            startActivityForResult(intent, 103)
            return
        }
        val safeName = name.map { if (it in "/\\:*?\"<>|") '_' else it }.joinToString("").ifBlank { "download.bin" }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, safeName)
            put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/PS4 Transfer Pro")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val target = try { contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
        if (target == null) {
            setStatus("تعذر إنشاء الملف داخل Download/PS4 Transfer Pro.")
            return
        }
        startUrlDownload(url, target, safeName, true)
    }

    private fun startUrlDownload(url: String, targetUri: Uri, name: String, saveToDownloads: Boolean = false) {
        if (urlDownloadRunning || queueRunning || phoneCopyRunning || directInstallServer != null) {
            if (saveToDownloads) try { contentResolver.delete(targetUri, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            setStatus("أنه عملية النقل أو التثبيت الحالية أولاً ثم حاول تنزيل الرابط.")
            return
        }
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        if (!startTransferKeepAlive()) {
            if (saveToDownloads) try { contentResolver.delete(targetUri, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            return
        }
        urlDownloadPaused = false
        urlDownloadCancelled = false
        urlDownloadRunning = true
        urlDownloadControls?.visibility = View.VISIBLE
        urlPauseButton?.text = tr("إيقاف مؤقت")
        setStatus("بدأ تنزيل الرابط: " + name)
        Thread {
            var offset = 0L
            var total = -1L
            var completed = false
            var failure: String? = null
            var ioReadNanos = 0L
            var ioWriteNanos = 0L
            var ioReadCalls = 0L
            var ioWriteCalls = 0L
            val ioStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
            var speedBytes = 0.0
            var lastSampleTime = android.os.SystemClock.elapsedRealtime()
            var lastSampleBytes = 0L
            var lastUi = 0L
            try {
                while (!completed && !urlDownloadCancelled && !TransferRuntime.cancelRequested) {
                    var resumedAfterPause = false
                    synchronized(urlDownloadLock) {
                        while ((urlDownloadPaused || TransferRuntime.paused) && !urlDownloadCancelled && !TransferRuntime.cancelRequested) {
                            resumedAfterPause = true
                            urlDownloadLock.wait(500L)
                        }
                    }
                    if (resumedAfterPause) {
                        lastSampleTime = android.os.SystemClock.elapsedRealtime()
                        lastSampleBytes = offset
                        speedBytes = 0.0
                    }
                    if (urlDownloadCancelled || TransferRuntime.cancelRequested) break
                    if (total > 0L && offset >= total) {
                        completed = true
                        break
                    }
                    val requestHeaders = mutableMapOf("User-Agent" to "PS4-Transfer-Pro/1.0")
                    if (offset > 0L) requestHeaders["Range"] = "bytes=$offset-"
                    val connection = DnsFallbackHttp.open(URL(url), "GET", requestHeaders, 15000, 30000)
                    urlDownloadConnection = connection
                    try {
                        connection.connect()
                        val response = connection.responseCode
                        if (response !in 200..299) throw Exception("HTTP $response")
                        if (offset > 0L && response != HttpURLConnection.HTTP_PARTIAL) {
                            offset = 0L
                            total = -1L
                            lastSampleBytes = 0L
                            lastSampleTime = android.os.SystemClock.elapsedRealtime()
                            speedBytes = 0.0
                            setStatus("الخادم لا يدعم الاستئناف الجزئي؛ سيُعاد التنزيل من البداية.")
                        }
                        val contentLength = connection.getHeaderFieldLong("Content-Length", -1L)
                        val rangeHeader = connection.getHeaderField("Content-Range")
                        if (offset > 0L && response == HttpURLConnection.HTTP_PARTIAL) {
                            val returnedStart = Regex("bytes\\s+(\\d+)-", RegexOption.IGNORE_CASE).find(rangeHeader.orEmpty())
                                ?.groupValues?.getOrNull(1)?.toLongOrNull()
                            if (returnedStart != offset) throw Exception("الخادم أعاد جزءاً غير مطابق لموضع الاستئناف؛ أوقفنا الإضافة لحماية الملف من التلف.")
                        }
                        val rangeTotal = rangeHeader?.substringAfterLast('/')?.toLongOrNull() ?: -1L
                        total = when {
                            rangeTotal > 0L -> rangeTotal
                            contentLength > 0L -> offset + contentLength
                            else -> -1L
                        }
                        val outputMode = if (offset > 0L && response == HttpURLConnection.HTTP_PARTIAL) "wa" else "wt"
                        val output = contentResolver.openOutputStream(targetUri, outputMode)
                            ?: throw Exception("تعذر فتح الملف الذي اخترته للكتابة.")
                        val input = connection.inputStream
                        var pausedDuringRead = false
                        input.use { source ->
                            output.use { destination ->
                                val buffer = ByteArray(128 * 1024)
                                while (!urlDownloadCancelled && !TransferRuntime.cancelRequested) {
                                    if (urlDownloadPaused || TransferRuntime.paused) {
                                        pausedDuringRead = true
                                        break
                                    }
                                    val readStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                                    val count = source.read(buffer)
                                    ioReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStartedNanos; ioReadCalls++
                                    if (count < 0) {
                                        if (urlDownloadPaused || TransferRuntime.paused) {
                                            pausedDuringRead = true
                                            break
                                        }
                                        if (total > 0L && offset < total) throw Exception("انقطع الاتصال قبل اكتمال تنزيل الملف.")
                                        completed = true
                                        break
                                    }
                                    if (count == 0) continue
                                    val writeStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                                    destination.write(buffer, 0, count)
                                    ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStartedNanos; ioWriteCalls++
                                    offset += count
                                    val now = android.os.SystemClock.elapsedRealtime()
                                    if (now - lastSampleTime >= 300L) {
                                        val measured = (offset - lastSampleBytes) / ((now - lastSampleTime) / 1000.0)
                                        speedBytes = if (speedBytes == 0.0) measured else speedBytes * 0.65 + measured * 0.35
                                        lastSampleTime = now
                                        lastSampleBytes = offset
                                    }
                                    if (now - lastUi >= 250L) {
                                        lastUi = now
                                        val eta = if (total > offset && speedBytes > 1.0) formatEta(kotlin.math.ceil((total - offset) / speedBytes).toLong()) else if (total > 0L && offset >= total) "0 ثانية" else "جارٍ حساب الوقت..."
                                                                                val percent = if (total > 0L) (offset * 100L / total).toInt().coerceIn(0, 99) else 0
                                        updateTransferNotification(name, percent, fmt(offset) + (if (total > 0L) " / " + fmt(total) else ""))
runOnUiThread {
                                            progress.max = 1000
                                            progress.progress = if (total > 0L) ((offset.toDouble() / total) * 1000.0).toInt().coerceIn(0, 1000) else 0
                                            speedText.text = name + "\n" + fmt(offset) + (if (total > 0L) " / " + fmt(total) else "") +
                                                " • " + String.format(Locale.US, "%.2f MB/s", speedBytes / 1048576.0) +
                                                "\n" + tr("الوقت المتبقي: ") + eta
                                        }
                                    }
                                }
                                val flushStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                                destination.flush()
                                ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStartedNanos
                            }
                        }
                        if (!urlDownloadPaused && !TransferRuntime.paused && !urlDownloadCancelled && !TransferRuntime.cancelRequested && !pausedDuringRead) completed = true
                    } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                        if (!urlDownloadPaused && !TransferRuntime.paused && !urlDownloadCancelled && !TransferRuntime.cancelRequested) throw e
                    } finally {
                        try { connection.disconnect() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                        if (urlDownloadConnection === connection) urlDownloadConnection = null
                    }
                    if ((urlDownloadPaused || TransferRuntime.paused) && !urlDownloadCancelled && !TransferRuntime.cancelRequested) {
                        setStatus("التنزيل متوقف مؤقتاً عند " + fmt(offset) + ". اضغط استئناف للمتابعة.")
                    }
                }
                if (urlDownloadCancelled || TransferRuntime.cancelRequested) {
                    val deleted = try { contentResolver.delete(targetUri, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); 0 }
                    if (deleted <= 0) {
                        try { DocumentsContract.deleteDocument(contentResolver, targetUri) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                    }
                    setStatus("تم إلغاء تنزيل الرابط وحذف الملف الجزئي إن سمح مزود الملفات بذلك.")
                } else if (completed) {
                    if (name.endsWith(".pkg", true)) {
                        val magic = ByteArray(4)
                        val read = contentResolver.openInputStream(targetUri)?.use { input ->
                            var totalRead = 0
                            while (totalRead < magic.size) {
                                val count = input.read(magic, totalRead, magic.size - totalRead)
                                if (count < 0) break
                                totalRead += count
                            }
                            totalRead
                        } ?: 0
                        if (read != 4 || magic[0] != 0x7f.toByte() || magic[1] != 0x43.toByte() || magic[2] != 0x4e.toByte() || magic[3] != 0x54.toByte())
                            throw Exception("الرابط لا يحتوي على ملف PS4 PKG صحيح؛ حُذف الملف غير الصالح.")
                    }
                    if (saveToDownloads) contentResolver.update(targetUri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                    updateTransferNotification(name, 100, "Download complete")
                    postDownloadCompleteNotification(name)
                    recordTransfer("تنزيل من رابط", name)
                    setStatus("اكتمل تنزيل " + name + " بنجاح • " + fmt(offset) +
                        (if (saveToDownloads) " • Download/PS4 Transfer Pro" else ""))
                }
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                failure = e.message ?: "خطأ غير معروف"
                // Remove partial files for both MediaStore downloads and user-picked documents.
                val deleted = try { contentResolver.delete(targetUri, null, null) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); 0 }
                if (deleted <= 0) try { DocumentsContract.deleteDocument(contentResolver, targetUri) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                setStatus("فشل تنزيل الرابط: " + failure)
            } finally {
                val wasCancelled = urlDownloadCancelled || TransferRuntime.cancelRequested
                urlDownloadConnection = null
                urlDownloadRunning = false
                urlDownloadPaused = false
                urlDownloadCancelled = wasCancelled
                TransferRuntime.cancelRequested = false
                TransferRuntime.paused = false
                runOnUiThread {
                    urlDownloadControls?.visibility = View.GONE
                    urlPauseButton?.text = tr("إيقاف مؤقت")
                    if (completed) {
                        progress.max = 1000
                        progress.progress = 1000
                        speedText.text = name + " • اكتمل التنزيل"
                    } else if (urlDownloadCancelled || TransferRuntime.cancelRequested) {
                        progress.max = 1000
                        progress.progress = 0
                        speedText.text = ""
                    }
                }
                synchronized(urlDownloadLock) { urlDownloadLock.notifyAll() }
                ErrorLogManager.record(this@MainActivity, "url-download-io-metrics", null,
                    "bytes=$offset; read_ms=${ioReadNanos / 1_000_000}; write_ms=${ioWriteNanos / 1_000_000}; read_calls=$ioReadCalls; write_calls=$ioWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - ioStartedNanos) / 1_000_000}; outcome=${if (completed) "success" else if (wasCancelled) "cancelled" else "incomplete"}")
                stopTransferKeepAlive()
            }
        }.start()
    }

    private fun toggleUrlDownloadPause() {
        if (!urlDownloadRunning) return
        urlDownloadPaused = !urlDownloadPaused
        TransferRuntime.paused = urlDownloadPaused
        if (urlDownloadPaused) {
            urlDownloadConnection?.disconnect()
            urlPauseButton?.text = tr("استئناف النقل")
            setStatus("تم إيقاف التنزيل مؤقتاً.")
        } else {
            urlPauseButton?.text = tr("إيقاف مؤقت")
            synchronized(urlDownloadLock) { urlDownloadLock.notifyAll() }
            setStatus("جارٍ استئناف التنزيل...")
        }
    }

    private fun cancelUrlDownload() {
        if (!urlDownloadRunning) return
        urlDownloadCancelled = true
        urlDownloadPaused = false
        TransferRuntime.cancelRequested = true
        urlDownloadConnection?.disconnect()
        try { activeLibraryDownloadInput?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        synchronized(urlDownloadLock) { urlDownloadLock.notifyAll() }
        setStatus("جارٍ إلغاء التنزيل...")
    }

    private fun openPkgInputStream(uri: Uri): InputStream {
        return when (uri.scheme?.lowercase(Locale.ROOT)) {
            "file" -> java.io.FileInputStream(java.io.File(uri.path ?: throw IllegalArgumentException("مسار PKG غير صالح")))
            "content" -> contentResolver.openInputStream(uri) ?: throw IllegalStateException("تعذر فتح ملف PKG")
            else -> throw IllegalArgumentException("مصدر ملف PKG غير مدعوم")
        }
    }

    private fun startDirectInstall(uri: Uri, name: String, size: Long) {
        startDirectInstallSource(name, size) { start, end -> openPkgRange(uri, start, end) }
    }

    private fun startDirectInstallSource(name: String, size: Long, openRange: (Long, Long) -> InputStream) {
        if (queueRunning || urlDownloadRunning || phoneCopyRunning || directInstallServer != null) {
            setStatus("انتظر انتهاء عملية النقل أو التثبيت الحالية أولاً.")
            return
        }
        clearRemotePkgCache()
        saveAll()
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        queuePaused = false
        if (::pauseButton.isInitialized) pauseButton.text = tr("إيقاف مؤقت")
        val host = try { ps4Ip() } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus(e.message ?: "عنوان PS4 غير صالح"); stopTransferKeepAlive(); return }
        val localHost = try { localIpv4() } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus(e.message ?: "تعذر تحديد عنوان الهاتف على الشبكة"); stopTransferKeepAlive(); return }
        clearLocalPkgCache()
        Thread {
            var server: LocalPkgHttpServer? = null
            var connection: HttpURLConnection? = null
            var directLastSpeedMb = 0.0
            var directLastSpeedAt = 0L
            fun awaitDirectInstallResume() {
                synchronized(queueLock) {
                    while (queuePaused && !TransferRuntime.cancelRequested) queueLock.wait(300L)
                }
                if (TransferRuntime.cancelRequested) throw InterruptedException("تم إلغاء التثبيت المباشر أثناء التجهيز.")
            }
            try {
                awaitDirectInstallResume()
                // Validate and, when needed, spool a non-seekable SAF source before PS4 starts requesting ranges.
                openRange(0L, 3L).use { input ->
                    val magic = ByteArray(4)
                    var read = 0
                    while (read < magic.size) {
                        val count = input.read(magic, read, magic.size - read)
                        if (count < 0) throw Exception("مصدر PKG انتهى قبل قراءة ترويسة الحزمة.")
                        read += count
                    }
                    if (magic[0] != 0x7f.toByte() || magic[1] != 0x43.toByte() ||
                        magic[2] != 0x4e.toByte() || magic[3] != 0x54.toByte())
                        throw Exception("الرابط أو الملف لا يحتوي على ترويسة PS4 PKG صحيحة.")
                }
                awaitDirectInstallResume()
                val previousServer = directInstallServer
                directInstallServer = null
                previousServer?.close()
                val currentServer = LocalPkgHttpServer(
                    name, size,
                    openRange,
                    { sent, total, currentSpeed, averageSpeed ->
                        val now = android.os.SystemClock.elapsedRealtime()
                        val previousSent = liveTransferSent
                        liveTransferName = name
                        liveTransferTotal = total
                        liveTransferSent = sent
                        if (sent > previousSent || currentSpeed > 0.0) liveTransferLastDataAt = now
                        if (currentSpeed > 0.0) liveTransferSpeed = currentSpeed
                        else if (TransferRuntime.paused) liveTransferSpeed = 0.0
                        liveTransferAverageSpeed = averageSpeed
                        if (liveTransferStartedAt == 0L) liveTransferStartedAt = now
                        runOnUiThread {
                            progress.visibility = View.VISIBLE
                            progress.max = 1000
                            progress.progress = ((sent.toDouble() / total.toDouble()) * 1000.0).toInt().coerceIn(0, 1000)
                            transferCurrentSpeedText?.text = String.format(Locale.US, "%.2f MB/s", currentSpeed / 1_048_576.0)
                            transferAverageText?.text = String.format(Locale.US, "%.2f MB/s", averageSpeed / 1_048_576.0)
                            transferEtaText?.text = if (currentSpeed > 1.0) formatEta(kotlin.math.ceil((total - sent).coerceAtLeast(0L) / currentSpeed).toLong()) else if (sent <= 0L) "بانتظار PS4 لطلب الملف..." else "بانتظار بيانات من PS4..."
                            transferPercentText?.text = String.format(Locale.US, "%.1f%%", sent * 100.0 / total.coerceAtLeast(1L))
                            transferFilesText?.text = "1"
                            transferProgressHeader?.visibility = View.VISIBLE
                            transferMetrics?.visibility = View.VISIBLE
                            speedText.text = name
                            activeTransferNameText?.text = name
                            updateTransferNotification(name, ((sent * 100L) / total).toInt(), fmt(sent) + " / " + fmt(total) + " • " + String.format(Locale.US, "%.2f MB/s", currentSpeed / 1_048_576.0))
                        }
                    },
                    {
                        runOnUiThread {
                            progress.progress = 1000
                            updateTransferNotification(name, 100, "Package sent to PS4 • verify installation on console")
                            postDownloadCompleteNotification(name, "تم إرسال PKG إلى PS4", name + " • تحقق من شاشة التنزيلات على PS4")
                            activeDirectQueueTaskId?.let { taskId ->
                                synchronized(queueLock) {
                                    transferQueue.firstOrNull { it.id == taskId }?.apply {
                                        state = "done"; sent = size; error = ""
                                    }
                                    persistQueueLocked()
                                }
                                renderQueue()
                            }
                            setStatus("أرسل PS4 جميع بيانات الملف. تحقق من شاشة التنزيلات على الجهاز لاكتمال التثبيت.")
                        }
                    },
                    {
                        clearRemotePkgCache()
                        clearLocalPkgCache()
                        try { remoteDirectInstallTemp?.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "remote-direct-temp-cleanup", caughtError) }
                        remoteDirectInstallTemp = null
                        activeDirectQueueTaskId = null
                        runOnUiThread {
                            if (directInstallServer === server) {
                                directInstallServer = null
                                stopTransferKeepAlive()
                                if (::progress.isInitialized) {
                                    progress.max = 1000
                                    progress.progress = if (TransferRuntime.cancelRequested) 0 else 1000
                                }
                                if (::speedText.isInitialized && TransferRuntime.cancelRequested) speedText.text = ""
                                if (::pauseButton.isInitialized) pauseButton.text = tr("إيقاف مؤقت")
                            }
                        }
                    },
                    { operation, error, details -> ErrorLogManager.record(this@MainActivity, operation, error, details) },
                    {
                        runOnUiThread {
                            activeTransferNameText?.text = "جارٍ إرسال " + name + " إلى PS4"
                            setStatus("بدأ PS4 طلب Range الفعلي للحزمة. جارٍ إرسال " + name + "؛ سيُحدّث التقدم مع وصول البيانات.")
                        }
                        updateTransferNotification(name, 0, "PS4 requested first byte range")
                    }
                )
                server = currentServer
                if (!startTransferKeepAlive()) throw IllegalStateException("تعذر تشغيل خدمة إبقاء خادم الملف متاحاً")
                liveTransferName = name
                liveTransferSent = 0L
                liveTransferTotal = size
                liveTransferSpeed = 0.0
                liveTransferAverageSpeed = 0.0
                liveTransferLastDataAt = android.os.SystemClock.elapsedRealtime()
                liveTransferStartedAt = liveTransferLastDataAt
                directInstallServer = currentServer
                currentServer.setPaused(queuePaused)
                val port = currentServer.start()
                liveSpeedHandler.removeCallbacks(liveSpeedTicker)
                liveSpeedHandler.postDelayed(liveSpeedTicker, 1000L)
                runOnUiThread {
                    if (::pauseButton.isInitialized) {
                        pauseButton.isEnabled = true
                        pauseButton.text = tr("إيقاف مؤقت")
                    }
                }
                val packageUrl = "http://" + localHost + ":" + port + currentServer.requestPath
                runOnUiThread {
                    homeConnectionStatus?.text = "● RPI جارٍ الاتصال"
                    homeConnectionStatus?.setTextColor(Color.parseColor("#D9A441"))
                }
                setStatus("جارٍ الاتصال بـ Remote Package Installer على PS4. يجب أن تكون خدمته تعمل على المنفذ 12800...")
                val endpoint = URL("http://" + host + ":12800/api/install")
                connection = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 20000
                    doOutput = true
                    useCaches = false
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                val payload = JSONObject().put("type", "direct").put("packages", JSONArray().put(packageUrl)).toString()
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)); it.flush() }
                val code = connection.responseCode
                val response = try {
                    (if (code in 200..299) connection.inputStream else connection.errorStream)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); "" }
                val responseLower = response.lowercase(Locale.ROOT)
                val explicitReject = responseLower.contains("\"success\":false") ||
                    responseLower.contains("\"status\":\"error\"") ||
                    responseLower.contains("\"error\"") || responseLower.contains("failed")
                if (code !in 200..299 || explicitReject) {
                    throw Exception("رفض خادم التثبيت الطلب (HTTP " + code + "): " + response.take(240))
                }
                runOnUiThread {
                    ps4ConnectionVerified = true
                    homeConnectionStatus?.text = "● RPI استجاب"
                    homeConnectionStatus?.setTextColor(Color.parseColor("#34D399"))
                }
                runOnUiThread {
                    activeTransferNameText?.text = "جارٍ إرسال " + name + " إلى PS4"
                }
                setStatus("استجاب Remote Package Installer لطلب البدء. بانتظار أول طلب Range من PS4 قبل إعلان بدء التثبيت.")
                runOnUiThread { progress.progress = 0; speedText.text = name + "\n" + fmt(0L) + " / " + fmt(size) }
                updateTransferNotification(name, 0, fmt(0L) + " / " + fmt(size) + " • Waiting for PS4 Range")
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                if (directInstallServer === server || server == null) {
                    directInstallServer = null
                    stopTransferKeepAlive()
                }
                server?.close()
                clearRemotePkgCache()
                clearLocalPkgCache()
                try { remoteDirectInstallTemp?.delete() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "remote-direct-temp-cleanup", caughtError) }
                remoteDirectInstallTemp = null
                val dnsFailure = generateSequence(e as Throwable?) { it.cause }.any {
                    it is java.net.UnknownHostException ||
                        (it.message?.contains("Unable to resolve host", true) == true)
                }
                val refused = generateSequence(e as Throwable?) { it.cause }.take(12).any { it is java.net.ConnectException || it.message?.contains("ECONNREFUSED", true) == true || it.message?.contains("failed to connect", true) == true }
                val reason = when {
                    refused -> "Remote Package Installer لا يرد على العنوان " + host + ":12800. افتح Remote Package Installer على PS4 ثم أعد المحاولة."
                    dnsFailure -> "تعذر الاتصال بخادم الحزمة. تحقق من الإنترنت أو جرّب لاحقاً."
                    else -> e.message ?: "خطأ غير معروف"
                }
                activeDirectQueueTaskId?.let { taskId ->
                    synchronized(queueLock) {
                        transferQueue.firstOrNull { it.id == taskId }?.apply { state = "failed"; error = reason }
                        persistQueueLocked()
                    }
                    activeDirectQueueTaskId = null
                    renderQueue()
                }
                runOnUiThread {
                    if (refused) {
                        ps4ConnectionVerified = false
                        homeConnectionStatus?.text = "● RPI لا يرد"
                        homeConnectionStatus?.setTextColor(Color.parseColor("#FF6B6B"))
                    }
                }
                setStatus("فشل بدء التثبيت المباشر:\n" + reason)
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun localIpv4(): String {
        val found = mutableListOf<Pair<Int, String>>()
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: throw Exception("لا توجد واجهات شبكة متاحة")
        while (interfaces.hasMoreElements()) {
            val network = interfaces.nextElement()
            val n = network.name.lowercase(Locale.US)
            if (!network.isUp || network.isLoopback || n.startsWith("lo") || n.startsWith("tun") || n.startsWith("rmnet")) continue
            for (address in network.interfaceAddresses) {
                val ip = address.address
                if (ip is Inet4Address && ip.isSiteLocalAddress && !ip.isLoopbackAddress) {
                    val priority = if (n.startsWith("wlan") || n.startsWith("wifi") || n.startsWith("p2p")) 0 else 1
                    val hostAddress = ip.hostAddress ?: continue
                    found.add(priority to hostAddress)
                }
            }
        }
        return found.sortedBy { it.first }.firstOrNull()?.second
            ?: throw Exception("اتصل بشبكة Wi-Fi نفسها المتصل بها جهاز PS4 ثم أعد المحاولة")
    }

    private fun fileCard(icon: String, name: String, sub: String, grid: Boolean = false, localUri: Uri? = null): LinearLayout {
        if (grid) {
            val c = LinearLayout(this)
            c.orientation = LinearLayout.VERTICAL
            c.gravity = Gravity.CENTER_HORIZONTAL
            c.background = rounded(cardColor, 16f)
            c.setPadding(10, 10, 10, 10)
            if (icon == "🎮") {
                val cover = ImageView(this)
                cover.scaleType = ImageView.ScaleType.CENTER_CROP
                cover.background = rounded(surfaceAlt, 10f)
                cover.setImageResource(android.R.drawable.ic_menu_gallery)
                cover.layoutParams = LinearLayout.LayoutParams(88, 88)
                c.addView(cover)
                if (localUri != null) loadLocalGameCover(localUri, cover)
                else loadRemoteGameCover(currentPath.trimEnd('/') + "/" + name, name, cover)
            } else {
                val iconView = ImageView(this).apply {
                    setImageDrawable(materialIconDrawable(icon, if (icon == "folder") Color.parseColor("#4B9BFF") else Color.parseColor("#9AB6DD"), 38))
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    layoutParams = LinearLayout.LayoutParams(dp(88), dp(88))
                    contentDescription = name
                }
                c.addView(iconView)
            }
            val title = text(name, 12f, Color.WHITE, true)
            title.maxLines = 2
            title.gravity = Gravity.CENTER
            title.setPadding(0, 7, 0, 2)
            c.addView(title)
            val detail = text(sub, 10f, gray, false)
            detail.gravity = Gravity.CENTER
            detail.maxLines = 2
            c.addView(detail)
            return c
        }
        val c = card()
        val r = row()
        r.gravity = Gravity.CENTER_VERTICAL
        if (icon == "🎮") {
            val cover = ImageView(this)
            cover.scaleType = ImageView.ScaleType.CENTER_CROP
            cover.background = rounded(cardColor, 10f)
            cover.setImageResource(android.R.drawable.ic_menu_gallery)
            val coverParams = LinearLayout.LayoutParams(64, 64)
            coverParams.setMargins(0, 0, 16, 0)
            cover.layoutParams = coverParams
            r.addView(cover)
            if (localUri != null) loadLocalGameCover(localUri, cover)
            else loadRemoteGameCover(currentPath.trimEnd('/') + "/" + name, name, cover)
        } else {
            val iconView = ImageView(this).apply {
                setImageDrawable(materialIconDrawable(icon, if (icon == "folder") Color.parseColor("#4B9BFF") else Color.parseColor("#9AB6DD"), 28))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(10) }
                contentDescription = name
            }
            r.addView(iconView)
        }
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        col.addView(text(name, 15f, Color.WHITE, true).apply { textDirection = View.TEXT_DIRECTION_FIRST_STRONG_LTR; gravity = Gravity.START; setPadding(dp(4), 0, 0, 0) })
        col.addView(text(sub, 12f, gray, false))
        r.addView(col)
        c.addView(r)
        return c
    }

    private fun showFileSearchDialog() {
        val query = EditText(this).apply { setText(searchTerm); setSelection(text.length) }
        AlertDialog.Builder(this)
            .setTitle("البحث في المجلد الحالي")
            .setView(query)
            .setPositiveButton("بحث") { _, _ ->
                searchTerm = query.text.toString().trim()
                if (showingPhoneFiles) showPhoneFiles() else showFiles()
            }
            .setNeutralButton("مسح البحث") { _, _ ->
                searchTerm = ""
                if (showingPhoneFiles) showPhoneFiles() else showFiles()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun downloadRemotePkgForDirectInstall(name: String, size: Long) {
        if (size <= 0L) { setStatus("حجم ملف PKG على PS4 غير معروف؛ تعذر التثبيت المباشر."); return }
        if (queueRunning || directInstallServer != null || urlDownloadRunning || phoneCopyRunning) {
            setStatus("أنه عملية النقل الحالية أولاً قبل تثبيت ملف PS4.")
            return
        }
        val remotePath = currentPath.trimEnd('/') + "/" + safeRemoteName(name)
        setStatus("جارٍ تجهيز نسخة محلية من ملف PKG الموجود على PS4 للتثبيت...")
        Thread {
            val temp = File(cacheDir, "ps4-remote-direct-" + UUID.randomUUID().toString() + ".pkg")
            try {
                ftp { f ->
                    val data = f.data()
                    try {
                        val response = f.send("RETR " + remotePath)
                        if (!response.startsWith("1")) throw Exception("رفض FTP قراءة ملف PKG من PS4: " + response)
                        data.getInputStream().use { input ->
                            FileOutputStream(temp).use { output ->
                                val buffer = ByteArray(512 * 1024)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    if (count > 0) output.write(buffer, 0, count)
                                }
                                output.flush()
                            }
                        }
                        val completion = f.readReply()
                        if (!completion.startsWith("2")) throw Exception("لم يكتمل تنزيل ملف PKG من PS4: " + completion)
                    } finally { try { data.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "remote-pkg-data-close", caughtError) } }
                }
                if (!temp.isFile || temp.length() != size) throw Exception("حجم النسخة المنقولة من PS4 لا يطابق الحجم المسجل.")
                FileInputStream(temp).use { input ->
                    val magic = ByteArray(4)
                    if (input.read(magic) != 4 || magic[0] != 0x7f.toByte() || magic[1] != 0x43.toByte() ||
                        magic[2] != 0x4e.toByte() || magic[3] != 0x54.toByte())
                        throw Exception("الملف الموجود على PS4 ليس حزمة PKG صالحة.")
                }
                remoteDirectInstallTemp = temp
                runOnUiThread { startDirectInstall(Uri.fromFile(temp), name, size) }
            } catch (error: Exception) {
                try { temp.delete() } catch (_: Exception) { }
                setStatus("تعذر تجهيز ملف PKG من PS4: " + (error.message ?: "خطأ غير معروف"))
            }
        }.start()
    }

    private fun showRemoteFileActions(name: String, size: Long) {
        val path = currentPath.trimEnd('/') + "/" + name
        showModernChoiceDialog(
            name,
            "الحجم: " + fmt(size) + "\nالمسار: " + currentPath,
            (if (name.endsWith(".pkg", true)) listOf("تثبيت مباشر" to "تنزيل الملف مؤقتاً إلى الهاتف ثم إرساله إلى Remote Package Installer.") else emptyList()) + listOf(
                "تنزيل إلى الهاتف" to "حفظ الملف في الهاتف.",
                "نسخ داخل PS4" to "نسخ الملف إلى مجلد آخر على جهاز PS4.",
                "إعادة تسمية" to "تغيير اسم الملف.",
                "حذف" to "حذف الملف من جهاز PS4."
            )
        ) { which ->
            val pkg = name.endsWith(".pkg", true)
            when {
                pkg && which == 0 -> downloadRemotePkgForDirectInstall(name, size)
                pkg && which == 1 || !pkg && which == 0 -> startDownload(name)
                pkg && which == 2 || !pkg && which == 1 -> {
                    pendingRemoteCopyPath = path
                    pendingRemoteCopyName = name
                    runOnUiThread { pasteButton?.visibility = View.VISIBLE; updateFloatingPasteButton() }
                    setStatus("تم نسخ الملف إلى الحافظة. اضغط زر لصق الظاهر أعلى الملفات.")
                }
                pkg && which == 3 || !pkg && which == 2 -> askName("الاسم الجديد") { newName -> renameRemote(name, newName) }
                pkg && which == 4 || !pkg && which == 3 -> requestDeleteRemote(name)
            }
        }
    }

    private fun fileName(uri: Uri): String {
        if (uri.scheme == "file") return File(uri.path ?: "").name.ifBlank { "file.bin" }
        return try {
            var name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.contains('.') } ?: "file.bin"
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) name = cursor.getString(idx)?.takeIf { it.isNotBlank() } ?: name
            }
            name
        } catch (caughtError: SecurityException) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); uri.lastPathSegment?.substringAfterLast('/') ?: "file.bin" }
          catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); uri.lastPathSegment?.substringAfterLast('/') ?: "file.bin" }
    }

    private fun fileSize(uri: Uri): Long {
        if (uri.scheme == "file") return try { File(uri.path ?: "").length().coerceAtLeast(0L) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); 0L }
        if (uri.scheme == "content") {
            try { contentResolver.openFileDescriptor(uri, "r")?.use { descriptor -> if (descriptor.statSize > 0L) return descriptor.statSize } } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        }
        return try {
            var size = 0L
            contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst() && idx >= 0 && !cursor.isNull(idx)) size = cursor.getLong(idx).coerceAtLeast(0L)
            }
            size
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); 0L }
    }

    private fun fmt(bytes: Long): String = "\u2066" + ByteSizeFormatter.format(bytes) + "\u2069"

    private fun formatEta(secondsRaw: Long): String {
        val seconds = secondsRaw.coerceAtLeast(0L)
        val english = appLanguage() == "en"
        if (english) {
            val days = seconds / 86400
            val hours = (seconds % 86400) / 3600
            val minutes = (seconds % 3600) / 60
            val secs = seconds % 60
            return when {
                days > 0 -> "${days}d ${hours}h"
                hours > 0 -> "${hours}h ${minutes}m"
                minutes > 0 -> "${minutes}m ${secs}s"
                else -> "${secs}s"
            }
        }
        val days = seconds / 86400
        val hours = (seconds % 86400) / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        fun unit(value: Long, one: String, two: String, many: String): String =
            value.toString() + " " + when (value) { 1L -> one; 2L -> two; else -> many }
        return when {
            days > 0 -> unit(days, "يوم", "يومان", "أيام") + (if (hours > 0) " و" + unit(hours, "ساعة", "ساعتان", "ساعات") else "")
            hours > 0 -> unit(hours, "ساعة", "ساعتان", "ساعات") + (if (minutes > 0) " و" + unit(minutes, "دقيقة", "دقيقتان", "دقائق") else "")
            minutes > 0 -> unit(minutes, "دقيقة", "دقيقتان", "دقائق") + (if (secs > 0) " و" + unit(secs, "ثانية", "ثانيتان", "ثوانٍ") else "")
            else -> unit(secs, "ثانية", "ثانيتان", "ثوانٍ")
        }
    }

    private fun ftpIoTimeout(): Int =
        if (getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("stable", false)) 120000 else 60000

    inner class Ftp(private val host: String, private val port: Int, private val ioTimeout: Int = ftpIoTimeout()) {
        private val socket = Socket()
        private lateinit var reader: BufferedReader
        private lateinit var writer: OutputStream
        private val dataSockets = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()

        fun connect() {
            if (host.isBlank() || port !in 1..65535) throw Exception("عنوان PS4 أو منفذ FTP غير صالح")
            socket.connect(InetSocketAddress(host, port), 10000)
            socket.soTimeout = ioTimeout
            socket.tcpNoDelay = true
            try { socket.sendBufferSize = 1024 * 1024 } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            try { socket.receiveBufferSize = 1024 * 1024 } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.US_ASCII))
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
            writer.write((cmd + "\r\n").toByteArray(Charsets.ISO_8859_1))
            writer.flush()
            return readReply()
        }

        fun data(): Socket {
            val reply = send("PASV")
            if (!reply.startsWith("227")) throw Exception("رفض خادم FTP وضع PASV: " + reply)
            val match = Regex("""\((\d{1,3}(?:,\d{1,3}){5})\)""").find(reply)
                ?: throw Exception("رد PASV غير مفهوم من PS4: " + reply)
            val parts = match.groupValues[1].split(",").mapNotNull { it.trim().toIntOrNull() }
            if (parts.size != 6 || parts.any { it !in 0..255 }) throw Exception("عنوان PASV غير صالح: " + reply)
            val advertisedIp = parts.take(4).joinToString(".")
            val dataPort = parts[4] * 256 + parts[5]
            if (dataPort !in 1..65535) throw Exception("منفذ بيانات FTP غير صالح")
            // PS4 FTP servers sometimes advertise an unreachable or private PASV host.
            val targetIp = if (advertisedIp == "0.0.0.0" || advertisedIp.startsWith("127.") ||
                advertisedIp.startsWith("169.254.") || advertisedIp != host) host else advertisedIp
            val ds = try {
                TransferSocketPipeline.connect(targetIp, dataPort, ioTimeout) { operation, error -> ErrorLogManager.record(this@MainActivity, operation, error) }
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                throw Exception("تعذر فتح قناة بيانات FTP على $targetIp:$dataPort: ${e.message}", e)
            }
            val bufferSize = if (getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("max_speed", true)) 4 * 1024 * 1024 else 256 * 1024
            try { ds.sendBufferSize = bufferSize } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            try { ds.receiveBufferSize = bufferSize } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            dataSockets.add(ds)
            return ds
        }

        fun close() {
            dataSockets.forEach { try { it.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);} }
            dataSockets.clear()
            try {
                if (socket.isConnected && !socket.isClosed) {
                    writer.write("QUIT\r\n".toByteArray(Charsets.ISO_8859_1))
                    writer.flush()
                }
            } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            try { socket.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        }
    }

    private fun ftp(block: (Ftp) -> Unit) {
        var lastConnectError: Exception? = null
        for (attempt in 0..2) {
            val f = Ftp(ps4Ip(), ftpPort())
            try {
                try {
                    f.connect()
                } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                    lastConnectError = e
                    if (attempt >= 2) throw e
                    try { Thread.sleep(350L) } catch (caughtError: InterruptedException) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
                        Thread.currentThread().interrupt()
                        throw e
                    }
                    continue
                }
                block(f)
                return
            } finally {
                f.close()
            }
        }
        throw lastConnectError ?: Exception("تعذر الاتصال بخادم FTP.")
    }

    private fun enqueueFiles(uris: List<Uri>, startImmediately: Boolean = false) {
        if (uris.isEmpty()) { setStatus("لم يتم اختيار ملفات لإضافتها."); return }
        setStatus("جارٍ فحص " + uris.size + " ملف في الخلفية...")
        Thread {
            val accepted = mutableListOf<TransferTask>()
            val rejected = mutableListOf<String>()
            for (uri in uris) {
                try {
                    val name = fileName(uri)
                    val size = fileSize(uri)
                    if (size <= 0L) throw Exception("الحجم غير معروف أو الملف فارغ")
                    val readable = contentResolver.openInputStream(uri)?.use { it.read() >= 0 } ?: false
                    if (!readable) throw Exception("تعذرت قراءة الملف")
                    accepted.add(TransferTask(UUID.randomUUID().toString(), uri, name, size))
                } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                    rejected.add((try { fileName(uri) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); uri.lastPathSegment ?: "ملف" }) + ": " + (e.message ?: "تعذر الوصول"))
                }
            }
            var added = 0
            synchronized(queueLock) {
                for (task in accepted) {
                    if (transferQueue.any { it.uri.toString() == task.uri.toString() && it.state != "done" }) continue
                    transferQueue.add(task); added++
                }
                persistQueueLocked()
            }
            runOnUiThread {
                renderQueue()
                setStatus((if (startImmediately && added > 0) "أُضيف " + added + " ملف وبدأ النقل." else "أُضيف " + added + " ملف إلى قائمة الانتظار.") +
                    if (rejected.isEmpty()) "" else " تعذر إضافة " + rejected.size + " ملف: " + rejected.take(2).joinToString("؛ "))
                if (startImmediately && added > 0) {
                    showPage(0)
                    upload()
                }
            }
        }.start()
    }

    private fun persistQueueLocked() {
        val array = JSONArray()
        for (task in transferQueue) {
            val item = JSONObject()
            item.put("id", task.id)
            item.put("uri", task.uri.toString())
            item.put("name", task.name)
            item.put("size", task.size)
            item.put("state", if (task.state == "running") "queued" else task.state)
            item.put("sent", task.sent)
            item.put("error", task.error)
            item.put("attempts", task.attempts)
            item.put("sha256", task.sha256)
            array.put(item)
        }
        getSharedPreferences("ps4", MODE_PRIVATE).edit().putString("transfer_queue", array.toString()).apply()
    }

    private fun restoreQueue() {
        val raw = getSharedPreferences("ps4", MODE_PRIVATE).getString("transfer_queue", "[]") ?: "[]"
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val uri = Uri.parse(item.getString("uri"))
                val state = item.optString("state", "queued")
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                // Older saved queue entries may not contain a usable size. Refresh it
                // from the selected document before the transfer UI performs percentage/ETA math.
                val restoredSize = item.optLong("size", 0L).takeIf { it > 0L }
                    ?: try { fileSize(uri) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); 0L }
                if (restoredSize <= 0L) {
                    // restoreQueue() runs before the status view is created in onCreate.
                    // Skip inaccessible legacy entries here; never touch UI during restoration.
                    continue
                }
                transferQueue.add(TransferTask(
                    item.optString("id", UUID.randomUUID().toString()), uri,
                    item.optString("name", "file.pkg"), restoredSize,
                    if (state == "running") "queued" else state,
                    item.optLong("sent", 0L).coerceIn(0L, restoredSize), item.optString("error", ""),
                    item.optInt("attempts", 0), item.optString("sha256", "")
                ))
            }
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
            transferQueue.clear()
        }
    }

    private fun installQueuedPkgDirect(taskId: String) {
        if (queueRunning || directInstallServer != null || urlDownloadRunning || phoneCopyRunning) {
            setStatus("أنه عملية النقل الحالية أولاً قبل بدء التثبيت المباشر.")
            return
        }
        val task = synchronized(queueLock) {
            transferQueue.firstOrNull { it.id == taskId && it.name.endsWith(".pkg", true) &&
                (it.state == "queued" || it.state == "failed" || it.state == "cancelled") }?.copy()
        }
        if (task == null) { setStatus("هذه المهمة غير جاهزة للتثبيت المباشر."); return }
        synchronized(queueLock) {
            transferQueue.firstOrNull { it.id == task.id }?.apply { state = "running"; sent = 0L; error = "" }
            persistQueueLocked()
        }
        activeDirectQueueTaskId = task.id
        renderQueue()
        startDirectInstall(task.uri, task.name, task.size)
    }

    private fun renderQueue() {
        if (!::queueBox.isInitialized) return
        val snapshot = synchronized(queueLock) { transferQueue.map { it.copy() } }
        runOnUiThread {
            queueBox.removeAllViews()
            queueManagerRefresh?.invoke()
            activeProgressBar = null
            val done = snapshot.count { it.state == "done" }
            val failed = snapshot.count { it.state == "failed" }
            val waiting = snapshot.count { it.state == "queued" || it.state == "running" || it.state == "paused" }
            val english = appLanguage() == "en"
            queueSummary.text = if (english) "Transfer statistics" else "إحصائيات النقل"
            queueStatsBox.removeAllViews()
            val statItems = if (english) listOf("Total" to snapshot.size, "Waiting" to waiting, "Done" to done, "Failed" to failed) else listOf("الإجمالي" to snapshot.size, "قيد الانتظار" to waiting, "مكتمل" to done, "فاشل" to failed)
            statItems.forEach { (label, value) ->
                val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = rounded(surfaceAlt, 10f); setPadding(dp(3), dp(7), dp(3), dp(7)); layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f).apply { setMargins(dp(3), 0, dp(3), 0) } }
                cell.addView(text(value.toString(), 17f, Color.WHITE, true).apply { gravity = Gravity.CENTER; includeFontPadding = false })
                cell.addView(text(label, 9f, gray, true).apply { gravity = Gravity.CENTER; maxLines = 1; includeFontPadding = false })
                queueStatsBox.addView(cell)
            }
            val currentTask = snapshot.firstOrNull { it.state == "running" }
            val hasActiveTransfer = currentTask != null || directInstallServer != null
            transferProgressHeader?.visibility = if (hasActiveTransfer) View.VISIBLE else View.GONE
            progress.visibility = if (hasActiveTransfer) View.VISIBLE else View.GONE
            transferMetrics?.visibility = if (hasActiveTransfer) View.VISIBLE else View.GONE
            if (!hasActiveTransfer) {
                transferPercentText?.text = "—"
                transferCurrentSpeedText?.text = "—"
                transferEtaText?.text = "—"
                transferAverageText?.text = "—"
            }
            if (::pauseButton.isInitialized) {
                val canStart = queueRunning || directInstallServer != null || activeDirectQueueTaskId != null || snapshot.any { it.state == "queued" }
                pauseButton.isEnabled = canStart
                pauseButton.alpha = if (canStart) 1f else 0.48f
                pauseButton.text = if (queueRunning || directInstallServer != null || activeDirectQueueTaskId != null) tr(if (TransferRuntime.paused) "استئناف النقل" else "إيقاف مؤقت") else tr("بدء النقل إلى PS4")
            }
            val visibleTasks = snapshot.filter { it.state == "running" || it.state == "queued" || it.state == "failed" }
                .take(5)
            if (currentTask == null && visibleTasks.isEmpty()) {
                queueBox.addView(text("لا توجد مهام نشطة. أضف ملفات PKG للبدء.", 13f, gray, false))
            }
            for (task in visibleTasks) {
                val c = LinearLayout(this)
                c.orientation = LinearLayout.VERTICAL
                c.background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#102746"),Color.parseColor("#0B1C35"))).apply {
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.parseColor("#203F65"))
                }
                c.setPadding(dp(14), dp(14), dp(14), dp(14))
                val gameRow = row()
                val titleId = Regex("(?i)(CUSA[0-9]{5}|PPSA[0-9]{5})").find(task.name)?.value?.uppercase(Locale.US)
                val cover = ImageView(this)
                cover.scaleType = ImageView.ScaleType.CENTER_CROP
                cover.background = rounded(cardColor, 10f)
                cover.setImageDrawable(android.graphics.drawable.ColorDrawable(cardColor))
                val coverParams = LinearLayout.LayoutParams(dp(76), dp(76))
                coverParams.setMargins(0, 0, 12, 6)
                cover.layoutParams = coverParams
                gameRow.addView(cover)
                if (titleId != null) {
                    val cached = gameCoverCache[titleId]
                    if (cached != null) cover.setImageBitmap(cached) else loadGameCover(titleId, cover)
                } else {
                    loadLocalGameCover(task.uri, cover)
                }
                val info = LinearLayout(this)
                info.orientation = LinearLayout.VERTICAL
                info.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                val titleView = text(task.name, 13f, Color.WHITE, true)
                info.addView(titleView)
                info.addView(text(titleId ?: "ملف PKG", 10f, gray, false))
                val runningLabel = if (activeDirectQueueTaskId == task.id) {
                    if (directInstallServer == null) "جارٍ تجهيز التثبيت المباشر"
                    else if (liveTransferSent <= 0L) "بانتظار PS4 لطلب الملف"
                    else "جارٍ الإرسال إلى PS4"
                } else "جارٍ النقل"
                info.addView(text(when (task.state) {
                    "running" -> runningLabel
                    "queued" -> "في الانتظار"
                    "failed" -> "فشل"
                    else -> task.state
                }, 11f, if (task.state == "failed") danger else if (task.state == "running" && activeDirectQueueTaskId != task.id) green else Color.parseColor("#D9A441"), true))
                gameRow.addView(info)
                c.addView(gameRow)
                val percent = if (task.size > 0) (task.sent * 100 / task.size).toInt().coerceIn(0, 100) else 0
                val detail = text(fmt(task.sent) + " / " + fmt(task.size) + "  •  " + percent + "%", 12f, gray, false)
                detail.setPadding(0, 8, 0, 4)
                c.addView(detail)
                val taskProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
                taskProgress.max = 100
                taskProgress.progress = percent
                taskProgress.progressDrawable = android.graphics.drawable.LayerDrawable(arrayOf(
                    rounded(Color.parseColor("#1C2D4A"),10f),
                    android.graphics.drawable.ClipDrawable(
                        GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(Color.parseColor("#1686E8"),Color.parseColor("#16D2F2"))).apply { cornerRadius=dp(10).toFloat() },
                        Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL
                    )
                )).apply { setId(0,android.R.id.background);setId(1,android.R.id.progress) }
                taskProgress.layoutParams = LinearLayout.LayoutParams(-1,dp(9)).apply { topMargin=dp(7);bottomMargin=dp(5) }
                c.addView(taskProgress)
                val cancelRow = row().apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
                if (task.name.endsWith(".pkg", true) && task.state != "running") {
                    cancelRow.addView(smallBtn("تثبيت مباشر") { installQueuedPkgDirect(task.id) }.apply {
                        background = rounded(Color.parseColor("#087CC4"), 9f); setTextColor(Color.WHITE); textSize = 10f
                    })
                }
                cancelRow.addView(smallBtn("إزالة من القائمة") { confirmCancelTask(task.id, task.name) })
                c.addView(cancelRow)
                if (task.error.isNotBlank()) c.addView(text(task.error, 11f, danger, false))
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, 0, 0, 10)
                c.layoutParams = lp
                if (task.state == "running") activeProgressBar = taskProgress
                queueBox.addView(c)
            }
        }
    }

    private fun decodeCoverBitmap(bytes: ByteArray): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
    }

    private fun loadGameCover(titleId: String, target: ImageView, tryPs4Icon: Boolean = true) {
        val cached = gameCoverCache[titleId]
        if (cached != null) {
            runOnUiThread { if (!isFinishing && !isDestroyed) target.setImageBitmap(cached) }
            return
        }
        val missAt = gameCoverMissCache[titleId]
        if (missAt != null && System.currentTimeMillis() - missAt < TimeUnit.MINUTES.toMillis(3)) return
        synchronized(gameCoverLoading) {
            val targets = gameCoverTargets.computeIfAbsent(titleId) {
                java.util.concurrent.ConcurrentHashMap.newKeySet<ImageView>()
            }
            targets.add(target)
            if (!gameCoverLoading.add(titleId)) return
        }
        gameCoverExecutor.execute {
            // Store lookup runs first so a slow PS4 FTP request cannot block the cover.
            var bitmap: Bitmap? = downloadPlayStationStoreCover(titleId)
            if (bitmap == null && tryPs4Icon) {
                try {
                    ftp { f ->
                        val data = f.data()
                        try {
                            val reply = f.send("RETR /user/appmeta/" + titleId + "/icon0.png")
                            if (!reply.startsWith("1")) throw Exception(reply)
                            val bytes = data.getInputStream().use { input ->
                                val output = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(16 * 1024)
                                var total = 0
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > 3 * 1024 * 1024) throw Exception("Cover too large")
                                    output.write(buffer, 0, count)
                                }
                                output.toByteArray()
                            }
                            bitmap = decodeCoverBitmap(bytes)
                        } finally { try { data.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);} }
                        f.readReply()
                    }
                } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); }
            }

            val result = bitmap
            val waitingViews = synchronized(gameCoverLoading) {
                if (result != null) {
                    gameCoverCache[titleId] = result
                    gameCoverMissCache.remove(titleId)
                } else {
                    gameCoverMissCache[titleId] = System.currentTimeMillis()
                }
                val views = gameCoverTargets.remove(titleId)?.toList() ?: listOf(target)
                gameCoverLoading.remove(titleId)
                views
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    waitingViews.forEach { view ->
                        if (result != null) view.setImageBitmap(result)
                        else view.setImageResource(android.R.drawable.ic_menu_gallery)
                    }
                }
            }
        }
    }

    private fun downloadPlayStationStoreCover(titleId: String): Bitmap? {
        val normalizedId = titleId.uppercase(Locale.US).removeSuffix("_00") + "_00"
        // Query two major regions only; avoid long serial waits across ten endpoints.
        val regions = listOf("US/en")
        for (region in regions) {
            var jsonConnection: HttpURLConnection? = null
            try {
                val endpoint = "https://store.playstation.com/store/api/chihiro/00_09_000/titlecontainer/" +
                    region + "/999/" + normalizedId
                jsonConnection = DnsFallbackHttp.open(URL(endpoint), "GET",
                    mapOf("User-Agent" to "Mozilla/5.0", "Accept" to "application/json"), 2500, 3000)
                if (jsonConnection.responseCode !in 200..299) continue
                val jsonText = jsonConnection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val images = JSONObject(jsonText).optJSONArray("images") ?: continue
                val candidates = mutableListOf<Pair<Int, String>>()
                for (i in 0 until images.length()) {
                    val item = images.optJSONObject(i) ?: continue
                    val imageUrl = item.optString("url")
                    // Store CDN image URLs may include query strings or omit a file extension.
                    // Try secure image entries and let BitmapFactory validate the actual bytes.
                    if (imageUrl.startsWith("https://")) {
                        candidates.add(item.optInt("type", 99) to imageUrl)
                    }
                }
                val ordered = candidates.sortedBy {
                    when (it.first) {
                        1 -> 0
                        10 -> 1
                        12 -> 2
                        2 -> 3
                        13 -> 4
                        else -> 5
                    }
                }
                for ((_, imageUrl) in ordered.take(2)) {
                    var imageConnection: HttpURLConnection? = null
                    try {
                        imageConnection = DnsFallbackHttp.open(URL(imageUrl), "GET",
                            mapOf("User-Agent" to "Mozilla/5.0"), 2500, 3000)
                        if (imageConnection.responseCode !in 200..299) continue
                        val bytes = imageConnection.inputStream.use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(16 * 1024)
                            var total = 0
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > 4 * 1024 * 1024) throw Exception("Cover too large")
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        }
                        val decoded = decodeCoverBitmap(bytes)
                        if (decoded != null) return decoded
                    } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
                    } finally {
                        imageConnection?.disconnect()
                    }
                }
            } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
            } finally {
                jsonConnection?.disconnect()
            }
        }
        return null
    }


    private fun titleIdFromPkgHeader(header: ByteArray): String? {
        if (header.size < 0x64 || header[0] != 0x7f.toByte() || header[1] != 0x43.toByte() ||
            header[2] != 0x4e.toByte() || header[3] != 0x54.toByte()) return null
        val contentId = String(header, 0x40, 0x24, Charsets.US_ASCII)
        return Regex("(?i)(CUSA[0-9]{5}|PPSA[0-9]{5})").find(contentId)?.value?.uppercase(Locale.US)
    }

    // PS4 PKG entry 0x1200 is the package's original plaintext sce_sys/icon0.png.
    private fun pkgIconLocationFromPrefix(bytes: ByteArray): Pair<Long, Int>? {
        if (bytes.size < 0x64 || bytes[0] != 0x7f.toByte() || bytes[1] != 0x43.toByte() ||
            bytes[2] != 0x4e.toByte() || bytes[3] != 0x54.toByte()) return null
        return try {
            val header = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.BIG_ENDIAN)
            val entryCount = header.getInt(0x10).toLong() and 0xffffffffL
            val tableOffset = header.getInt(0x18).toLong() and 0xffffffffL
            if (entryCount <= 0L || entryCount > 4096L) return null
            val tableEnd = tableOffset + entryCount * 0x20L
            if (tableOffset < 0L || tableEnd > bytes.size.toLong()) return null
            for (index in 0 until entryCount.toInt()) {
                val pos = (tableOffset + index * 0x20L).toInt()
                if ((header.getInt(pos).toLong() and 0xffffffffL) == 0x1200L) {
                    val offset = header.getInt(pos + 16).toLong() and 0xffffffffL
                    val size = header.getInt(pos + 20).toLong() and 0xffffffffL
                    if (offset >= 0L && size in 1L..(8L * 1024L * 1024L)) return offset to size.toInt()
                }
            }
            null
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
    }

    private fun extractPkgIconFromPrefix(bytes: ByteArray): Bitmap? {
        val location = pkgIconLocationFromPrefix(bytes) ?: return null
        val end = location.first + location.second
        if (end > bytes.size.toLong()) return null
        return decodeCoverBitmap(bytes.copyOfRange(location.first.toInt(), end.toInt()))
    }

    private fun pkgIconLocationFromRemote(f: Ftp, remotePath: String, prefix: ByteArray): Pair<Long, Int>? {
        if (prefix.size < 0x64 || prefix[0] != 0x7f.toByte() || prefix[1] != 0x43.toByte() ||
            prefix[2] != 0x4e.toByte() || prefix[3] != 0x54.toByte()) return null
        return try {
            val header = java.nio.ByteBuffer.wrap(prefix).order(java.nio.ByteOrder.BIG_ENDIAN)
            val entryCount = header.getInt(0x10).toLong() and 0xffffffffL
            val tableOffset = header.getInt(0x18).toLong() and 0xffffffffL
            if (entryCount <= 0L || entryCount > 4096L) return null
            val tableLength = (entryCount * 0x20L).toInt()
            val tableEnd = tableOffset + tableLength.toLong()
            val tableBytes = if (tableOffset <= prefix.size.toLong() && tableEnd <= prefix.size.toLong()) {
                prefix.copyOfRange(tableOffset.toInt(), tableEnd.toInt())
            } else {
                // The PKG entry table may be beyond the first 512 KiB. Fetch only
                // that table using FTP REST, without downloading the whole package.
                val tableData = f.data()
                try {
                    val restartReply = f.send("REST " + tableOffset)
                    if (!restartReply.startsWith("3")) return null
                    val tableReply = f.send("RETR " + remotePath)
                    if (!tableReply.startsWith("1")) return null
                    val bytes = tableData.getInputStream().use { readPkgPrefix(it, tableLength) }
                    try { f.readReply() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                    if (bytes.size < tableLength) return null
                    bytes
                } finally { try { tableData.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);} }
            }
            val table = java.nio.ByteBuffer.wrap(tableBytes).order(java.nio.ByteOrder.BIG_ENDIAN)
            for (index in 0 until entryCount.toInt()) {
                val pos = index * 0x20
                if ((table.getInt(pos).toLong() and 0xffffffffL) == 0x1200L) {
                    val iconOffset = table.getInt(pos + 16).toLong() and 0xffffffffL
                    val iconSize = table.getInt(pos + 20).toLong() and 0xffffffffL
                    if (iconSize in 1L..(8L * 1024L * 1024L)) return iconOffset to iconSize.toInt()
                    return null
                }
            }
            null
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
    }

    // Read the original PKG icon0.png by seeking to its entry-table offset.
    // This works even when icon0 is located beyond the first 512 KiB and does not require a CUSA title ID.
    private fun extractPkgIconFromUri(uri: Uri): Bitmap? {
        return try {
            val descriptor = contentResolver.openFileDescriptor(uri, "r") ?: return null
            descriptor.use { pfd ->
                val stream = FileInputStream(pfd.fileDescriptor)
                val channel = stream.channel
                try {
                    fun readAt(offset: Long, length: Int): ByteArray? {
                        if (offset < 0L || length <= 0 || offset + length.toLong() > channel.size()) return null
                        channel.position(offset)
                        val buffer = java.nio.ByteBuffer.allocate(length)
                        while (buffer.hasRemaining()) {
                            if (channel.read(buffer) < 0) return null
                        }
                        return buffer.array()
                    }
                    val headerBytes = readAt(0L, 0x64) ?: return null
                    if (headerBytes[0] != 0x7f.toByte() || headerBytes[1] != 0x43.toByte() ||
                        headerBytes[2] != 0x4e.toByte() || headerBytes[3] != 0x54.toByte()) return null
                    val header = java.nio.ByteBuffer.wrap(headerBytes).order(java.nio.ByteOrder.BIG_ENDIAN)
                    val entryCount = header.getInt(0x10).toLong() and 0xffffffffL
                    val tableOffset = header.getInt(0x18).toLong() and 0xffffffffL
                    if (entryCount <= 0L || entryCount > 4096L) return null
                    val tableLength = (entryCount * 0x20L).toInt()
                    val tableBytes = readAt(tableOffset, tableLength) ?: return null
                    val table = java.nio.ByteBuffer.wrap(tableBytes).order(java.nio.ByteOrder.BIG_ENDIAN)
                    var iconOffset = -1L
                    var iconSize = -1L
                    for (index in 0 until entryCount.toInt()) {
                        val pos = index * 0x20
                        val entryId = table.getInt(pos).toLong() and 0xffffffffL
                        if (entryId == 0x1200L) {
                            iconOffset = table.getInt(pos + 16).toLong() and 0xffffffffL
                            iconSize = table.getInt(pos + 20).toLong() and 0xffffffffL
                            break
                        }
                    }
                    if (iconOffset < 0L || iconSize <= 0L || iconSize > 8L * 1024L * 1024L) return null
                    val iconBytes = readAt(iconOffset, iconSize.toInt()) ?: return null
                    decodeCoverBitmap(iconBytes)
                } finally {
                    try { channel.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                }
            }
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); null }
    }

    private fun readPkgPrefix(input: InputStream, limit: Int = 512 * 1024): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        while (output.size() < limit) {
            val count = input.read(buffer, 0, minOf(buffer.size, limit - output.size()))
            if (count < 0) break
            if (count > 0) output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun loadLocalGameCover(uri: Uri, target: ImageView) {
        // Use a Title ID already present in the filename before opening/seeking a large PKG.
        val titleIdFromName = Regex("(?i)(CUSA[0-9]{5}|PPSA[0-9]{5})")
            .find(uri.toString())?.value?.uppercase(Locale.US)
        if (titleIdFromName != null) {
            loadGameCover(titleIdFromName, target, false)
            return
        }
        val key = "local:" + uri.toString()
        localPackageCoverCache[key]?.let { cached ->
            runOnUiThread { if (!isFinishing && !isDestroyed) target.setImageBitmap(cached) }
            return
        }
        val shouldStart = synchronized(remoteCoverLoading) {
            val targets = coverExtractionTargets.computeIfAbsent(key) {
                java.util.concurrent.ConcurrentHashMap.newKeySet<ImageView>()
            }
            targets.add(target)
            remoteCoverLoading.add(key)
        }
        if (!shouldStart) return
        gameCoverExecutor.execute {
            var titleId: String? = null
            var pkgIcon: Bitmap? = null
            try {
                pkgIcon = extractPkgIconFromUri(uri)
                if (pkgIcon == null) {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val prefix = readPkgPrefix(input)
                        titleId = titleIdFromPkgHeader(prefix)
                        pkgIcon = extractPkgIconFromPrefix(prefix)
                    }
                } else {
                    contentResolver.openInputStream(uri)?.use { input ->
                        titleId = titleIdFromPkgHeader(readPkgPrefix(input, 0x64))
                    }
                }
            } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            val waitingViews = synchronized(remoteCoverLoading) {
                remoteCoverLoading.remove(key)
                coverExtractionTargets.remove(key)?.toList() ?: listOf(target)
            }
            val embedded = pkgIcon
            if (embedded != null) {
                localPackageCoverCache[key] = embedded
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) waitingViews.forEach { it.setImageBitmap(embedded) }
                }
            } else if (titleId != null) {
                waitingViews.forEach { loadGameCover(titleId!!, it, false) }
            }
        }
    }

    private fun loadRemoteGameCover(remotePath: String, fileName: String, target: ImageView) {
        remotePackageCoverCache[remotePath]?.let { cached ->
            runOnUiThread { if (!isFinishing && !isDestroyed) target.setImageBitmap(cached) }
            return
        }
        val shouldStart = synchronized(remoteCoverLoading) {
            val targets = coverExtractionTargets.computeIfAbsent(remotePath) {
                java.util.concurrent.ConcurrentHashMap.newKeySet<ImageView>()
            }
            targets.add(target)
            remoteCoverLoading.add(remotePath)
        }
        if (!shouldStart) return
        gameCoverExecutor.execute {
            var titleId = Regex("(?i)(CUSA[0-9]{5}|PPSA[0-9]{5})").find(fileName)?.value?.uppercase(Locale.US)
            var pkgIcon: Bitmap? = null
            try {
                // A filename that already contains a Title ID can go straight to the
                // installed icon / Store lookup; avoid opening and probing the whole PKG first.
                if (titleId == null) synchronized(gameCoverFtpLock) {
                    ftp { f ->
                        val data = f.data()
                        try {
                            val reply = f.send("RETR " + remotePath)
                            if (reply.startsWith("1")) {
                                val prefix = data.getInputStream().use { readPkgPrefix(it) }
                                try { data.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                                try { f.readReply() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                                if (titleId == null) titleId = titleIdFromPkgHeader(prefix)
                                pkgIcon = extractPkgIconFromPrefix(prefix)
                                val iconLocation = pkgIconLocationFromRemote(f, remotePath, prefix)
                                if (pkgIcon == null && iconLocation != null &&
                                    iconLocation.first + iconLocation.second > prefix.size.toLong()) {
                                    val (iconOffset, iconSize) = iconLocation
                                    val iconData = f.data()
                                    try {
                                        val restartReply = f.send("REST " + iconOffset)
                                        if (restartReply.startsWith("3")) {
                                            val iconReply = f.send("RETR " + remotePath)
                                            if (iconReply.startsWith("1")) {
                                                val iconBytes = ByteArray(iconSize)
                                                iconData.getInputStream().use { input ->
                                                    var read = 0
                                                    while (read < iconBytes.size) {
                                                        val count = input.read(iconBytes, read, iconBytes.size - read)
                                                        if (count < 0) throw IllegalStateException("انتهى نقل صورة الغلاف قبل اكتمالها")
                                                        read += count
                                                    }
                                                }
                                                pkgIcon = decodeCoverBitmap(iconBytes)
                                                try { f.readReply() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                                            }
                                        }
                                    } finally { try { iconData.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);} }
                                }
                            }
                        } finally { try { data.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);} }
                    }
                }
            } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            val waitingViews = synchronized(remoteCoverLoading) {
                remoteCoverLoading.remove(remotePath)
                coverExtractionTargets.remove(remotePath)?.toList() ?: listOf(target)
            }
            val embedded = pkgIcon
            if (embedded != null) {
                remotePackageCoverCache[remotePath] = embedded
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) waitingViews.forEach { it.setImageBitmap(embedded) }
                }
            } else if (titleId != null) {
                // This is a remote PKG file, not an installed title. Skip the slow appmeta FTP probe.
                waitingViews.forEach { loadGameCover(titleId!!, it, false) }
            }
        }
    }

    private fun confirmCancelTask(id: String, name: String) {
        AlertDialog.Builder(this)
            .setTitle("إلغاء الملف من قائمة النقل")
            .setMessage("سيتم إلغاء «" + name + "» وإزالته من قائمة النقل فقط. لن يُحذف أي ملف من الهاتف أو جهاز PS4.")
            .setPositiveButton("إلغاء الملف") { _, _ -> cancelTask(id) }
            .setNegativeButton("رجوع", null).show()
    }

    private fun cancelTask(id: String) {
        var cancelled: TransferTask? = null
        synchronized(queueLock) {
            cancelled = transferQueue.firstOrNull { it.id == id }?.copy()
            cancelledTaskIds.add(id)
            if (activeTaskId == id) try { activeDataSocket?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            transferQueue.removeAll { it.id == id }
            persistQueueLocked()
            queueLock.notifyAll()
        }
        renderQueue()
        val task = cancelled
        if (task != null) {
            val percent = if (task.size > 0L) (task.sent * 100L / task.size).toInt().coerceIn(0, 100) else 0
            if (::progress.isInitialized) { progress.max = 1000; progress.progress = 0 }
            if (::speedText.isInitialized) speedText.text = ""
            lastCancelledSummary = "تم إلغاء " + task.name + " • آخر تقدم " + percent + "% • أُزيل من قائمة النقل فقط."
            setStatus(lastCancelledSummary!!)
        } else {
            lastCancelledSummary = "تم إلغاء الملف وإزالته من قائمة النقل فقط."
            setStatus(lastCancelledSummary!!)
        }
    }

    private fun cancelAllTransfers() {
        if (phoneCopyRunning) {
            phoneCopyCancelRequested = true
            phoneCopyPaused = false
            TransferRuntime.cancelRequested = true
            TransferRuntime.paused = false
            try { phoneCopyDataSocket?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
            setStatus("جارٍ إلغاء نقل الملف من الهاتف إلى PS4...")
            return
        }
        // Route cancellation through the active URL downloader so its HTTP stream is
        // disconnected immediately and its partial Download file is removed by its finally path.
        if (urlDownloadRunning) {
            cancelUrlDownload()
            return
        }
        val activeDirectServer = directInstallServer
        directInstallServer = null
        activeDirectServer?.close()
        TransferRuntime.paused = false
        queuePaused = false
        synchronized(queueLock) {
            activeTaskId?.let { cancelledTaskIds.add(it) }
            try { activeDataSocket?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            transferQueue.clear()
            queuePaused = false
            TransferRuntime.cancelRequested = true
            TransferRuntime.paused = false
            persistQueueLocked()
            queueLock.notifyAll()
        }
        if (::pauseButton.isInitialized) pauseButton.text = tr("إيقاف مؤقت")
        if (::progress.isInitialized) { progress.max = 1000; progress.progress = 0 }
        if (::speedText.isInitialized) speedText.text = ""
        if (::statusText.isInitialized) statusText.text = tr("الحالة: جاهز")
        renderQueue()
        stopTransferKeepAlive()
        setStatus("تم إلغاء العملية الحالية ومسح قائمة النقل. لم يتم حذف ملفات الهاتف أو PS4.")
    }

    private fun pauseQueue() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) pauseQueue() }
            return
        }
        if (phoneCopyRunning) {
            phoneCopyPaused = !phoneCopyPaused
            TransferRuntime.paused = phoneCopyPaused
            phoneCopyPauseButton?.text = tr(if (phoneCopyPaused) "استئناف النقل" else "إيقاف مؤقت")
            synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
            sendNotificationCommand(if (phoneCopyPaused) TransferKeepAliveService.ACTION_PAUSE else TransferKeepAliveService.ACTION_RESUME)
            setStatus(if (phoneCopyPaused) "تم إيقاف نقل الهاتف إلى PS4 مؤقتاً." else "تم استئناف نقل الهاتف إلى PS4.")
            return
        }
        val direct = directInstallServer
        if (direct == null && activeDirectQueueTaskId != null) {
            queuePaused = !queuePaused
            TransferRuntime.paused = queuePaused
            synchronized(queueLock) { queueLock.notifyAll() }
            if (::pauseButton.isInitialized) pauseButton.text = tr(if (queuePaused) "استئناف النقل" else "إيقاف مؤقت")
            sendNotificationCommand(if (queuePaused) TransferKeepAliveService.ACTION_PAUSE else TransferKeepAliveService.ACTION_RESUME)
            setStatus(if (queuePaused) "تم إيقاف تجهيز التثبيت المباشر مؤقتاً." else "تم استئناف تجهيز التثبيت المباشر.")
            return
        }
        if (direct != null) {
            val paused = !TransferRuntime.paused
            TransferRuntime.paused = paused
            direct.setPaused(paused)
            queuePaused = paused
            if (::pauseButton.isInitialized) pauseButton.text = tr(if (paused) "استئناف النقل" else "إيقاف مؤقت")
            sendNotificationCommand(if (paused) TransferKeepAliveService.ACTION_PAUSE else TransferKeepAliveService.ACTION_RESUME)
            setStatus(if (paused) "تم إيقاف التثبيت المباشر مؤقتاً." else "تم استئناف التثبيت المباشر.")
            return
        }
        if (!queueRunning) {
            setStatus("لا يوجد نقل جارٍ لإيقافه.")
            return
        }
        queuePaused = !queuePaused
        TransferRuntime.paused = queuePaused
        if (::pauseButton.isInitialized) pauseButton.text = tr(if (queuePaused) "استئناف النقل" else "إيقاف مؤقت")
        sendNotificationCommand(if (queuePaused) TransferKeepAliveService.ACTION_PAUSE else TransferKeepAliveService.ACTION_RESUME)
        setStatus(if (queuePaused) "تم إيقاف قائمة النقل مؤقتاً." else "تمت متابعة قائمة النقل.")
        synchronized(queueLock) { queueLock.notifyAll() }
    }

    private fun dispatchTransferService(intent: Intent): Boolean {
        var started = false
        val latch = java.util.concurrent.CountDownLatch(1)
        val launch = Runnable {
            try {
                val component = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
                if (component == null) throw IllegalStateException("service unavailable")
                started = true
            } catch (error: Exception) {
                ErrorLogManager.record(this@MainActivity, "transfer-service-dispatch", error, "action=${intent.action}")
                setStatus("تعذر تشغيل خدمة النقل. أعد فتح التطبيق ثم حاول مجدداً.")
            } finally { latch.countDown() }
        }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) launch.run()
        else {
            runOnUiThread(launch)
            try { if (!latch.await(5L, java.util.concurrent.TimeUnit.SECONDS)) return false }
            catch (interrupted: InterruptedException) { Thread.currentThread().interrupt(); return false }
        }
        return started
    }

    private fun sendNotificationCommand(action: String) {
        dispatchTransferService(Intent(this, TransferKeepAliveService::class.java).setAction(action))
    }

    private fun updateTransferNotification(name: String, percent: Int, detail: String) {
        val now = System.currentTimeMillis()
        if (now - lastNotificationUpdate < 900L && percent < 100) return
        lastNotificationUpdate = now
        TransferRuntime.currentName = name
        TransferRuntime.progressPercent = percent.coerceIn(0, 100)
        TransferRuntime.progressText = detail
        dispatchTransferService(Intent(this, TransferKeepAliveService::class.java)
            .setAction(TransferKeepAliveService.ACTION_UPDATE)
            .putExtra(TransferKeepAliveService.EXTRA_NAME, name)
            .putExtra(TransferKeepAliveService.EXTRA_PERCENT, percent)
            .putExtra(TransferKeepAliveService.EXTRA_TEXT, detail))
    }

    private fun retryFailedTasks() {
        synchronized(queueLock) {
            transferQueue.filter { it.state == "failed" || it.state == "cancelled" }.forEach {
                it.state = "queued"; it.sent = 0L; it.error = ""; it.attempts = 0
                cancelledTaskIds.remove(it.id)
            }
            persistQueueLocked()
        }
        renderQueue()
        setStatus("تمت إعادة الملفات الفاشلة إلى قائمة الانتظار. اضغط «بدء النقل» عندما تكون جاهزاً.")
    }

    private fun showQueueTools() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(8), dp(14), dp(12))
            background = rounded(Color.parseColor("#071329"), 18f)
        }
        content.addView(text("تابع كل عمليات النقل وحالتها من مكان واحد.", 12f, Color.parseColor("#9DB4D4"), false))
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; weightSum = 4f; setPadding(0, dp(8), 0, dp(10)) }
        content.addView(stats)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        content.addView(actions)
        content.addView(text("كل المهام", 15f, Color.WHITE, true).apply { setPadding(0, dp(12), 0, dp(6)) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        content.addView(list)
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(content, ViewGroup.LayoutParams(-1, -2)) }
        val dialog = AlertDialog.Builder(this).setTitle("إدارة التنزيلات").setView(scroll).setNegativeButton("إغلاق", null).create()
        val refresh: () -> Unit = {
            val snapshot = synchronized(queueLock) { transferQueue.map { it.copy() } }
            val done = snapshot.count { it.state == "done" }
            val failed = snapshot.count { it.state == "failed" || it.state == "cancelled" }
            val waiting = snapshot.count { it.state == "queued" || it.state == "paused" }
            val running = snapshot.count { it.state == "running" }
            stats.removeAllViews()
            val statItems = listOf(Triple("الإجمالي", snapshot.size, Color.WHITE), Triple("نشطة", waiting + running, Color.parseColor("#58A8FF")), Triple("مكتمل", done, Color.parseColor("#31C89A")), Triple("فاشل", failed, Color.parseColor("#E47B82")))
            statItems.forEach { (label, value, tint) ->
                val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = rounded(Color.parseColor("#102746"), 12f); layoutParams = LinearLayout.LayoutParams(0, dp(68), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }; setPadding(dp(2), dp(7), dp(2), dp(7)) }
                cell.addView(text(value.toString(), 19f, tint, true).apply { gravity = Gravity.CENTER })
                cell.addView(text(label, 9f, Color.parseColor("#AABBD4"), true).apply { gravity = Gravity.CENTER; maxLines = 1 })
                stats.addView(cell)
            }
            actions.removeAllViews()
            val primaryActions = row().apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
            val hasQueued = snapshot.any { it.state == "queued" }
            val hasFailed = snapshot.any { it.state == "failed" || it.state == "cancelled" }
            val canPause = queueRunning || directInstallServer != null || phoneCopyRunning
            primaryActions.addView(smallBtn(if (queuePaused || phoneCopyPaused || TransferRuntime.paused) "استئناف النقل" else if (canPause) "إيقاف مؤقت" else "بدء النقل") {
                if (canPause) { pauseQueue(); queueManagerRefresh?.invoke() } else if (hasQueued) upload() else setStatus("لا توجد مهام جاهزة للبدء.")
            })
            primaryActions.addView(smallBtn("إعادة محاولة الفاشل") { if (hasFailed) retryFailedTasks() else setStatus("لا توجد مهام فاشلة.") })
            actions.addView(primaryActions)
            val cleanupActions = row().apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
            cleanupActions.addView(smallBtn("حذف المكتمل") { if (done > 0) clearCompletedTasks() else setStatus("لا توجد مهام مكتملة.") })
            cleanupActions.addView(smallBtn("مسح غير النشط") { confirmClearQueue() })
            actions.addView(cleanupActions)
            actions.addView(row().apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; addView(smallBtn("إلغاء العملية الحالية") { cancelAllTransfers() }) })
            list.removeAllViews()
            if (snapshot.isEmpty()) {
                val empty = outlinedCard().apply { gravity = Gravity.CENTER; addView(text("قائمة التنزيلات فارغة", 14f, Color.WHITE, true).apply { gravity = Gravity.CENTER }); addView(text("أضف ملف PKG من شاشة النقل لتظهر مهامه هنا.", 11f, Color.parseColor("#9DB4D4"), false).apply { gravity = Gravity.CENTER }) }
                list.addView(empty)
            } else {
                snapshot.forEach { task ->
                    val stateLabel = when (task.state) { "running" -> if (queuePaused) "متوقف مؤقتاً" else "جارٍ النقل"; "queued" -> "في الانتظار"; "paused" -> "متوقف مؤقتاً"; "done" -> "اكتمل"; "failed" -> "فشل"; "cancelled" -> "أُلغي"; else -> task.state }
                    val stateColor = when (task.state) { "running" -> Color.parseColor("#58A8FF"); "done" -> Color.parseColor("#31C89A"); "failed", "cancelled" -> Color.parseColor("#E47B82"); else -> Color.parseColor("#D9A441") }
                    val taskCard = outlinedCard().apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#102746"), Color.parseColor("#091A32"))).apply { cornerRadius = dp(15).toFloat(); setStroke(dp(1), Color.parseColor("#284B78")) } }
                    val heading = row().apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
                    val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
                    info.addView(text(task.name, 13f, Color.WHITE, true).apply { maxLines = 2 })
                    info.addView(text(stateLabel, 11f, stateColor, true))
                    heading.addView(info)
                    heading.addView(text(fmt(task.size), 10f, Color.parseColor("#AABBD4"), false).apply { textDirection = View.TEXT_DIRECTION_LTR })
                    taskCard.addView(heading)
                    val percent = if (task.size > 0L) (task.sent * 100L / task.size).toInt().coerceIn(0, 100) else 0
                    taskCard.addView(text("${fmt(task.sent)} / ${fmt(task.size)}  •  $percent%", 11f, Color.parseColor("#B9CBE3"), false).apply { textDirection = View.TEXT_DIRECTION_FIRST_STRONG; setPadding(0, dp(7), 0, dp(2)) })
                    val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = percent; progressDrawable = android.graphics.drawable.LayerDrawable(arrayOf(rounded(Color.parseColor("#1C2D4A"), 10f), android.graphics.drawable.ClipDrawable(GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#1686E8"), Color.parseColor("#16D2F2"))), Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL))).apply { setId(0, android.R.id.background); setId(1, android.R.id.progress) }; layoutParams = LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(3); bottomMargin = dp(5) } }
                    taskCard.addView(bar)
                    if (task.error.isNotBlank()) taskCard.addView(text(task.error, 10f, Color.parseColor("#E47B82"), false))
                    if (task.state != "done") {
                        val taskActions = row().apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
                        if (task.name.endsWith(".pkg", true) && task.state != "running") taskActions.addView(smallBtn("تثبيت مباشر") { installQueuedPkgDirect(task.id) }.apply { background = rounded(Color.parseColor("#087CC4"), 9f); setTextColor(Color.WHITE) })
                        taskActions.addView(smallBtn("إزالة المهمة") { confirmCancelTask(task.id, task.name) })
                        taskCard.addView(taskActions)
                    }
                    list.addView(taskCard)
                }
            }
        }
        dialog.setOnDismissListener { queueManagerRefresh = null }
        dialog.show()
        dialog.window?.setLayout(minOf(dp(520), resources.displayMetrics.widthPixels - dp(20)), (resources.displayMetrics.heightPixels * 0.88f).toInt())
        queueManagerRefresh = refresh
        refresh()
    }
    private fun awaitQueueResume(task: TransferTask): Boolean {
        var waitedForResume = false
        synchronized(queueLock) {
            while ((queuePaused || TransferRuntime.paused) && !cancelledTaskIds.contains(task.id) && !TransferRuntime.cancelRequested) {
                waitedForResume = true
                queueLock.wait(500L)
            }
        }
        if (cancelledTaskIds.contains(task.id) || TransferRuntime.cancelRequested) throw InterruptedException("ألغيت المهمة")
        return waitedForResume
    }


    private fun startTransferKeepAlive(): Boolean =
        dispatchTransferService(Intent(this, TransferKeepAliveService::class.java).setAction(TransferKeepAliveService.ACTION_START))

    private fun stopTransferKeepAlive() {
        try {
            stopService(Intent(this, TransferKeepAliveService::class.java))
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);
        }
    }

    private fun upload() {
        if (directPkgPreparing) { setStatus("انتظر انتهاء تجهيز حزمة التثبيت المباشر أولاً."); return }
        if (phoneCopyRunning) {
            setStatus("انتظر انتهاء نقل ملف الهاتف إلى PS4 أولاً.")
            return
        }
        saveAll()
        val directUri = pendingDirectInstallUri
        if (directUri != null) {
            if (queueRunning || urlDownloadRunning || directInstallServer != null) {
                setStatus("انتظر انتهاء عملية النقل أو التثبيت الحالية أولاً.")
                return
            }
            val name = pendingDirectInstallName
            val size = pendingDirectInstallSize
            pendingDirectInstallUri = null
            pendingDirectInstallName = ""
            pendingDirectInstallSize = 0L
            setStatus("جارٍ بدء التثبيت المباشر بعد طلبك...")
            startDirectInstall(directUri, name, size)
            return
        }
        if (pendingUrlStart) {
            pendingUrlStart = false
            startUrlDownloadToDownloads(pendingUrlDownload, pendingUrlDownloadName)
            return
        }
        if (pendingLibraryDownloadId?.isNotBlank() == true) {
            val appId = pendingLibraryDownloadId.orEmpty()
            pendingLibraryDownloadId = ""
            val entry = loadPs4Apps().firstOrNull { it.id == appId }
            if (entry != null) downloadPs4AppToDownloads(entry, true)
            else setStatus("لم يعد التطبيق موجوداً في المكتبة. اختره مرة أخرى.")
            return
        }
        lastCancelledSummary = null
        progress.max = 100
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        synchronized(queueLock) {
            if (queueRunning) {
                queuePaused = false
                if (::pauseButton.isInitialized) runOnUiThread { pauseButton.text = tr("إيقاف مؤقت") }
                queueLock.notifyAll()
                renderQueue()
                return
            }
            if (transferQueue.none { it.state == "queued" }) {
                val hasFailed = transferQueue.any { it.state == "failed" || it.state == "cancelled" }
                setStatus(if (hasFailed) "توجد ملفات فاشلة. استخدم «إعادة محاولة الفاشل» لبدء نقلها مجدداً." else "لا توجد ملفات جاهزة للنقل.")
                return
            }
            queueRunning = true
            queuePaused = false
            if (::pauseButton.isInitialized) runOnUiThread { pauseButton.text = tr("إيقاف مؤقت") }
        }
        if (!startTransferKeepAlive()) {
            synchronized(queueLock) {
                queueRunning = false
                persistQueueLocked()
            }
            renderQueue()
            return
        }
        Thread {
            try {
                while (!TransferRuntime.cancelRequested) {
                    val task = synchronized(queueLock) {
                        transferQueue.firstOrNull { it.state == "queued" }
                    } ?: break
                    synchronized(queueLock) {
                        task.state = "running"
                        task.attempts++
                        activeTaskId = task.id
                        persistQueueLocked()
                    }
                    renderQueue()
                    runOnUiThread {
                        progress.progress = 0
                        speedText.text = task.name + "\n" + (if (appLanguage() == "en") "Preparing transfer..." else "جارٍ تجهيز النقل...")
                    }
                    var success = false
                    var lastError = ""
                    while (!success && task.attempts <= 3) {
                        try {
                            awaitQueueResume(task)
                            // Hashing is skipped in maximum-speed mode so CPU time stays available for FTP streaming.
                            val maxSpeedMode = getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("max_speed", true)
                            val digest = if (maxSpeedMode) null else MessageDigest.getInstance("SHA-256")
                            ftp { f ->
                                val base = destPath()
                                val remoteName = safeRemoteName(task.name)
                                val dest = (if (base == "/") "" else base) + "/" + remoteName
                                val ds = f.data()
                                activeDataSocket = ds
                                try {
                                    val response = f.send("STOR " + dest)
                                    if (!response.startsWith("1")) {
                                        throw Exception("رفض PS4 استقبال الملف: " + response)
                                    }
                                    val input = BufferedInputStream(
                                        contentResolver.openInputStream(task.uri)
                                            ?: throw Exception("تعذر قراءة الملف من الهاتف"),
                                        4 * 1024 * 1024
                                    )
                                    val out = BufferedOutputStream(ds.getOutputStream(), 1024 * 1024)
                                    val buffer = ByteArray(1024 * 1024)
                                    val capMbps = getSharedPreferences("ps4", MODE_PRIVATE).getInt("transfer_limit_mbps", 0)
                                    var sent = 0L
                                    var ioReadNanos = 0L; var ioWriteNanos = 0L; var ioReadCalls = 0L; var ioWriteCalls = 0L
                                    val ioStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                                    val startTime = android.os.SystemClock.elapsedRealtime()
                                    var lastUiUpdate = 0L
                                    var lastQueueCardUpdate = 0L
                                    var lastSpeedSampleTime = startTime
                                    var lastSpeedSampleBytes = 0L
                                    var displayedSpeed = 0.0
                                    liveTransferName = task.name
                                    liveTransferStartedAt = android.os.SystemClock.elapsedRealtime()
                                    runOnUiThread { activeTransferNameText?.text = task.name }
                                    liveTransferSent = 0L
                                    liveTransferTotal = task.size
                                    liveTransferSpeed = 0.0
                                    liveTransferLastDataAt = android.os.SystemClock.elapsedRealtime()
                                    liveSpeedHandler.removeCallbacks(liveSpeedTicker)
                                    liveSpeedHandler.postDelayed(liveSpeedTicker, 200L)
                                    var lowBatteryWarned = false
                                    var lastBatteryCheck = startTime
                                    try {
                                        while (true) {
                                            if (awaitQueueResume(task)) {
                                                lastSpeedSampleTime = android.os.SystemClock.elapsedRealtime()
                                                lastSpeedSampleBytes = sent
                                                displayedSpeed = 0.0
                                            }
                                            val readStarted = android.os.SystemClock.elapsedRealtimeNanos()
                                            val count = input.read(buffer)
                                            ioReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStarted; ioReadCalls++
                                            if (count < 0) break
                                            if (count == 0) continue
                                            if (capMbps > 0) {
                                                val expectedMs = (((sent + count).toDouble() / (capMbps * 1024.0 * 1024.0)) * 1000.0).toLong()
                                                val elapsedMs = android.os.SystemClock.elapsedRealtime() - startTime
                                                val waitMs = expectedMs - elapsedMs
                                                if (waitMs > 0L) try { Thread.sleep(waitMs.coerceAtMost(2000L)) } catch (caughtError: InterruptedException) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); Thread.currentThread().interrupt(); throw InterruptedException("تم إيقاف النقل.") }
                                            }
                                            val writeStarted = android.os.SystemClock.elapsedRealtimeNanos()
                                            out.write(buffer, 0, count)
                                            ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStarted; ioWriteCalls++
                                            digest?.update(buffer, 0, count)
                                            sent += count
                                            synchronized(queueLock) { task.sent = sent }
                                            val now = android.os.SystemClock.elapsedRealtime()
                                            liveTransferSent = sent
                                            liveTransferLastDataAt = now
                                            if (now - lastBatteryCheck >= 5000L) {
                                                lastBatteryCheck = now
                                                val battery = getSystemService(BATTERY_SERVICE) as BatteryManager
                                                val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                                                val batteryThreshold = getSharedPreferences("ps4", MODE_PRIVATE).getInt("battery_threshold", 15)
                                                if (getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("battery_alert", true) && level in 1..batteryThreshold && !lowBatteryWarned) {
                                                    lowBatteryWarned = true
                                                    setStatus("تنبيه: بطارية الهاتف منخفضة (" + level + "%).")
                                                }
                                            }
                                            if (now - lastSpeedSampleTime >= 200L || sent == task.size) {
                                                val intervalSeconds = (now - lastSpeedSampleTime).coerceAtLeast(1L) / 1000.0
                                                val intervalBytes = sent - lastSpeedSampleBytes
                                                val measured = intervalBytes / intervalSeconds
                                                // Prefer the newest real sample so a stale value cannot remain on screen.
                                                displayedSpeed = if (displayedSpeed <= 0.0) measured else
                                                    (displayedSpeed * 0.15) + (measured * 0.85)
                                                lastSpeedSampleTime = now
                                                lastSpeedSampleBytes = sent
                                                liveTransferSpeed = displayedSpeed
                                            }
                                            val averageSpeed = sent / ((now - startTime).coerceAtLeast(1L) / 1000.0)
                                            liveTransferAverageSpeed = averageSpeed
                                            val percent = (sent * 100 / task.size).toInt().coerceIn(0, 100)
                                            if (now - lastUiUpdate >= 150L || sent == task.size) {
                                                lastUiUpdate = now
                                                // Do not flush the FTP output buffer for every UI refresh.
                                                // Frequent flushes force small writes and can throttle high-speed transfers.
                                                runOnUiThread {
                                                    progress.progress = percent
                                                    activeProgressBar?.progress = percent
                                                    speedText.text = task.name + "\n" +
                                                        fmt(sent) + " / " + fmt(task.size) + "  •  " + percent + "%\n" +
                                                        String.format(Locale.US, "%.2f MB/s", displayedSpeed / 1048576.0) +
                                                        "  •  " + (if (appLanguage() == "en") "Avg. " else "متوسط ") + String.format(Locale.US, "%.2f MB/s", averageSpeed / 1048576.0) +
                                                        "\n" + (if (appLanguage() == "en") "Time left: " else "الوقت المتبقي: ") +
                                                        (if (displayedSpeed > 1.0) formatEta(kotlin.math.ceil((task.size - sent).coerceAtLeast(0L) / displayedSpeed).toLong()) else if (appLanguage() == "en") "Calculating..." else "جارٍ حساب الوقت...")
                                                    // Keep the live speed label lightweight; queue cards are refreshed separately.
                                                }
                                                updateTransferNotification(task.name, percent, fmt(sent) + " / " + fmt(task.size) + " • " + String.format(Locale.US, "%.2f MB/s", displayedSpeed / 1048576.0))
                                            }
                                            if (now - lastQueueCardUpdate >= 1000L) {
                                                lastQueueCardUpdate = now
                                                runOnUiThread {
                                                    for (i in 0 until queueBox.childCount) {
                                                        val cardView = queueBox.getChildAt(i) as? LinearLayout ?: continue
                                                        val nameView = cardView.getChildAt(0) as? LinearLayout ?: continue
                                                        val label = nameView.getChildAt(0) as? TextView
                                                        if (label?.text?.toString() == task.name) {
                                                            (cardView.getChildAt(1) as? TextView)?.text =
                                                                fmt(sent) + " / " + fmt(task.size) + "  •  " + percent + "%"
                                                            break
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (sent != task.size) {
                                            throw Exception("حجم الملف المقروء لا يطابق حجمه المسجل؛ أُوقف النقل لتجنب إرسال ملف ناقص.")
                                        }
                                        val flushStarted = android.os.SystemClock.elapsedRealtimeNanos(); out.flush()
                                        ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStarted
                                        ErrorLogManager.record(this@MainActivity, "phone-queue-to-ps4-io-metrics", null, "bytes=$sent; read_ms=${ioReadNanos / 1_000_000}; write_ms=${ioWriteNanos / 1_000_000}; read_calls=$ioReadCalls; write_calls=$ioWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - ioStartedNanos) / 1_000_000}; cap_mb_s=$capMbps; buffer_bytes=1048576; output_buffer_bytes=1048576")
                                    } finally {
                                        try { input.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                                        try { out.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                                    }
                                } finally {
                                    try { ds.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                                    activeDataSocket = null
                                }
                                val done = f.readReply()
                                if (!done.startsWith("2")) throw Exception("فشل إنهاء النقل: " + done)
                                task.sha256 = digest?.digest()?.joinToString("") { "%02x".format(it) } ?: ""
                                val sizeReply = f.send("SIZE " + dest)
                                if (sizeReply.startsWith("213")) {
                                    val remoteSize = sizeReply.substringAfter("213").trim().toLongOrNull()
                                    if (remoteSize != null && remoteSize != task.size) {
                                        throw Exception("حجم الملف على PS4 لا يطابق الحجم الأصلي.")
                                    }
                                }
                            }
                            success = true
                        } catch (e: InterruptedException) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                            lastError = e.message ?: "ألغيت المهمة"
                            break
                        } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                            lastError = explainFtpError(e.message ?: "خطأ غير معروف")
                            if (cancelledTaskIds.contains(task.id)) break
                            if (getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("auto_retry", true) && task.attempts < getSharedPreferences("ps4", MODE_PRIVATE).getInt("retry_limit", 3)) {
                                setStatus("تعذرت المهمة، ستتم إعادة المحاولة: " + task.name)
                                Thread.sleep(1200L)
                                task.sent = 0L
                                task.attempts++
                                continue
                            } else {
                                break
                            }
                        }
                    }
                    synchronized(queueLock) {
                        task.state = when {
                            cancelledTaskIds.contains(task.id) || TransferRuntime.cancelRequested -> "cancelled"
                            success -> "done"
                            else -> "failed"
                        }
                        task.error = if (success) "" else lastError
                        activeTaskId = null
                        persistQueueLocked()
                    }
                    if (success) {
                        recordTransfer("رفع", task.name)
                        incrementTransferStats(task.size, true)
                    } else if (task.state == "failed") incrementTransferStats(0L, false)
                    if (success) {
                        runOnUiThread { if (activeTaskId == null) { progress.progress = 100; speedText.text = task.name + " • اكتمل النقل" } }
                    }
                    renderQueue()
                    if (!success && task.state == "failed") setStatus("فشل نقل " + task.name + ": " + lastError)
                }
                val failed = synchronized(queueLock) { transferQueue.count { it.state == "failed" } }
                val cancelledSummary = lastCancelledSummary
                setStatus(cancelledSummary ?: if (TransferRuntime.cancelRequested) "تم إلغاء النقل من الإشعار." else if (failed == 0) "اكتمل نقل الملفات الموجودة في القائمة." else "انتهى النقل مع " + failed + " ملفات فاشلة.")
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setStatus("توقف مركز النقل: " + explainFtpError(e.message ?: "خطأ غير معروف"))
            } finally {
                synchronized(queueLock) {
                    if (TransferRuntime.cancelRequested) transferQueue.clear()
                    queueRunning = false
                    queuePaused = false
                    if (::pauseButton.isInitialized) runOnUiThread { pauseButton.text = tr("إيقاف مؤقت") }
                    activeTaskId = null
                    persistQueueLocked()
                }
                renderQueue()
                stopTransferKeepAlive()
            }
        }.start()
    }

    private fun explainFtpError(message: String): String {
        val lower = message.lowercase(Locale.US)
        return when {
            lower.contains("timed out") -> "انتهت مهلة الاتصال. تحقق من الشبكة وخادم FTP."
            lower.contains("refused") -> "رفض PS4 الاتصال. تأكد من تشغيل خادم FTP والمنفذ."
            lower.contains("no route") || lower.contains("unreachable") -> "الهاتف لا يستطيع الوصول إلى PS4 عبر الشبكة."
            lower.contains("permission") -> "لا توجد صلاحية لقراءة الملف أو الكتابة في الوجهة."
            lower.contains("stor") -> "رفض خادم PS4 حفظ الملف في المسار المحدد."
            else -> message.take(180)
        }
    }

    private fun incrementTransferStats(bytes: Long, success: Boolean) {
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val total = prefs.getLong("stats_bytes", 0L) + if (success) bytes else 0L
        val count = prefs.getInt(if (success) "stats_success" else "stats_failed", 0) + 1
        prefs.edit().putLong("stats_bytes", total)
            .putInt(if (success) "stats_success" else "stats_failed", count).apply()
        runOnUiThread {
            val english = appLanguage() == "en"
            if (::statsBytesText.isInitialized) statsBytesText.text =
                (if (english) "Data transferred: " else "البيانات المنقولة: ") + fmt(total)
            if (::statsCountText.isInitialized) {
                statsCountText.text = (if (english) "Successful: " else "عمليات ناجحة: ") +
                    prefs.getInt("stats_success", 0) + (if (english) " • Failed: " else " • فاشلة: ") +
                    prefs.getInt("stats_failed", 0)
            }
        }
    }

    private fun goUp() {
        if (showingPhoneFiles) {
            if (phoneTreeUri == null) {
                val root = Environment.getExternalStorageDirectory().absolutePath
                val parent = File(phoneCurrentPath).parentFile
                phoneCurrentPath = if (parent == null || !parent.absolutePath.startsWith(root) || parent.absolutePath == phoneCurrentPath) root else parent.absolutePath
                showPhoneFiles()
                return
            }
            if (phoneFolderStack.isEmpty()) { setStatus("أنت في المجلد الرئيسي للهاتف."); return }
            val parent = phoneFolderStack.removeAt(phoneFolderStack.lastIndex)
            phoneCurrentDocId = parent.first
            showPhoneFiles()
            return
        }
        val p = currentPath.trimEnd('/')
        val idx = p.lastIndexOf('/')
        currentPath = if (idx <= 0) "/" else p.substring(0, idx)
        pathText.text = "📁 " + (if (currentPath == "/") "المجلد الرئيسي (/)" else currentPath)
        showFiles()
    }


    private fun showFileManagerTools() {
        val choices = mutableListOf<Pair<String, String>>()
        choices.add("المجلد الرئيسي" to "الانتقال إلى بداية مساحة التخزين الحالية.")
        choices.add("تحديث الملفات" to "إعادة قراءة محتويات المجلد.")
        choices.add("بحث" to "البحث داخل المجلد الحالي.")
        choices.add("ترتيب" to "ترتيب الملفات بالاسم أو الحجم أو التاريخ.")
        choices.add((if (getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("show_hidden_files", false)) "إخفاء الملفات المخفية" else "إظهار الملفات المخفية") to "إظهار أو إخفاء الملفات والمجلدات التي تبدأ أسماؤها بنقطة.")
        if (showingPhoneFiles) choices.add("صلاحية ملفات الهاتف" to "إدارة صلاحية الوصول إلى مساحة التخزين الداخلية.")
        if ((showingPhoneFiles && pendingPhoneCopyUri != null) || (!showingPhoneFiles && pendingRemoteCopyPath != null)) {
            choices.add("لصق الملف المنسوخ" to "لصق الملف في المجلد الحالي.")
        }
        showModernChoiceDialog("أدوات مدير الملفات", "عمليات الملفات نفسها تظهر عند الضغط المطوّل على الملف.", choices) { which ->
            when (choices[which].first) {
                "المجلد الرئيسي" -> {
                    if (showingPhoneFiles) {
                        if (phoneTreeUri != null) {
                            phoneCurrentDocId = DocumentsContract.getTreeDocumentId(phoneTreeUri!!)
                            phoneFolderStack.clear()
                        } else phoneCurrentPath = Environment.getExternalStorageDirectory().absolutePath
                        showPhoneFiles()
                    } else {
                        currentPath = "/"
                        pathText.text = "📁 " + (if (currentPath == "/") "المجلد الرئيسي (/)" else currentPath)
                        showFiles()
                    }
                }
                "تحديث الملفات" -> if (showingPhoneFiles) showPhoneFiles() else { remoteDirectoryCache.remove(currentPath); showFiles() }
                "بحث" -> showFileSearchDialog()
                "إظهار الملفات المخفية", "إخفاء الملفات المخفية" -> { val p = getSharedPreferences("ps4", MODE_PRIVATE); val next = !p.getBoolean("show_hidden_files", false); p.edit().putBoolean("show_hidden_files", next).apply(); if (showingPhoneFiles) showPhoneFiles() else { remoteDirectoryCache.remove(currentPath); showFiles() } }
                "ترتيب" -> chooseFileSort()
                "صلاحية ملفات الهاتف" -> requestPhoneStorageAccess()
                "لصق الملف المنسوخ" -> if (showingPhoneFiles) pastePhoneCopy() else pasteRemoteCopy()
            }
        }
    }

    private fun chooseFileSort() {
        val english = appLanguage() == "en"
        val labels = if (english) arrayOf("Name A-Z", "Name Z-A", "Largest to smallest", "Smallest to largest", "Newest to oldest", "Oldest to newest")
            else arrayOf("الاسم من أ إلى ي", "الاسم من ي إلى أ", "الحجم من الأكبر إلى الأصغر", "الحجم من الأصغر إلى الأكبر", "الأحدث إلى الأقدم", "الأقدم إلى الأحدث")
        val modes = arrayOf("name_asc", "name_desc", "size_desc", "size_asc", "date_desc", "date_asc")
        AlertDialog.Builder(this).setTitle(if (english) "Sort files" else "ترتيب الملفات")
            .setSingleChoiceItems(labels, modes.indexOf(sortMode).coerceAtLeast(0)) { dialog, which ->
                sortMode = modes[which]
                dialog.dismiss()
                if (showingPhoneFiles) showPhoneFiles() else showFiles()
            }.setNegativeButton(tr("إلغاء"), null).show()
    }

    private fun showFiles() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) showFiles() }
            return
        }
        if (showingPhoneFiles) {
            showPhoneFiles()
            return
        }
        val renderGeneration = ++remoteFilesRenderGeneration
        fileGridMode = getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("file_grid_mode", false)
        phoneStorageRing?.visibility = View.GONE
        phoneStorageSummary?.text = "مساحة PS4 غير متاحة عبر FTP؛ تُعرض ملفات PS4 فقط."
        runOnUiThread {
            phoneFolderSelectButton?.visibility = View.GONE
            pasteButton?.visibility = View.GONE
            updateFloatingPasteButton()
            filesBox.removeAllViews()
            filesBox.addView(text("جارٍ تحميل ملفات جهاز PS4...", 14f, gray, false).apply { setPadding(8, 18, 8, 18) })
        }
        saveAll()
        if (getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("remember_path", false))
            getSharedPreferences("ps4", MODE_PRIVATE).edit().putString("last_path", currentPath).apply()
        setStatus("جارٍ جلب قائمة الملفات...")
        val requestedPath = currentPath
        Thread {
            try {
                val cachedListing = remoteDirectoryCache[requestedPath]?.takeIf {
                    System.currentTimeMillis() - it.first < 5000L
                }?.second
                val listing = cachedListing ?: run {
                    var fetchedListing = ""
                    ftp { f ->
                        val data = f.data()
                        val response = f.send("LIST " + requestedPath)
                        if (!response.startsWith("1")) { data.close(); throw Exception(response) }
                        fetchedListing = data.use { it.getInputStream().bufferedReader().readText() }
                        f.readReply()
                    }
                    remoteDirectoryCache[requestedPath] = System.currentTimeMillis() to fetchedListing
                    fetchedListing
                }
                    val entries = mutableListOf<Triple<String, Boolean, Long>>()
                    val modifiedByName = mutableMapOf<String, Long>()
                    val showHidden = getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("show_hidden_files", false)
                    for (rawLine in listing.lines()) {
                        val line = rawLine.trim()
                        if (line.isBlank()) continue
                        val parts = line.split(Regex("\\s+"), 9)
                        if (parts.size < 9) continue
                        val name = parts[8]
                        if (name == "." || name == ".." || (!showHidden && name.startsWith("."))) continue
                        val isDirectory = parts[0].startsWith("d", ignoreCase = true)
                        val entrySize = if (isDirectory) 0L else parts[4].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                        entries.add(Triple(name, isDirectory, entrySize))
                        try {
                            val token = parts[7]
                            val hasTime = token.contains(":")
                            val year = if (hasTime) java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString() else token
                            val dateText = parts[5] + " " + parts[6] + " " + year + (if (hasTime) " " + token else "")
                            val formatter = java.text.SimpleDateFormat(if (hasTime) "MMM d yyyy HH:mm" else "MMM d yyyy", Locale.US)
                            var stamp = formatter.parse(dateText)?.time ?: 0L
                            if (hasTime && stamp > System.currentTimeMillis() + 86400000L) {
                                val cal = java.util.Calendar.getInstance()
                                cal.timeInMillis = stamp
                                cal.add(java.util.Calendar.YEAR, -1)
                                stamp = cal.timeInMillis
                            }
                            // Some PS4 FTP servers return malformed/future LIST years.
                            modifiedByName[name] = if (stamp > System.currentTimeMillis() + 86400000L) 0L else stamp
                        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); modifiedByName[name] = 0L }
                    }
                    val filtered = entries.filter { entry ->
                        entry.first.contains(searchTerm, ignoreCase = true) && when (phoneFilesFilter) {
                            "folders" -> entry.second
                            "pkg" -> !entry.second && entry.first.endsWith(".pkg", true)
                            "other" -> !entry.second && !entry.first.endsWith(".pkg", true)
                            else -> true
                        }
                    }
                    val sorted = filtered.sortedWith(Comparator { a, b ->
                        if (a.second != b.second) return@Comparator if (a.second) -1 else 1
                        when (sortMode) {
                            "name_desc" -> b.first.compareTo(a.first, ignoreCase = true)
                            "size_desc" -> b.third.compareTo(a.third)
                            "size_asc" -> a.third.compareTo(b.third)
                            "date_desc" -> (modifiedByName[b.first] ?: 0L).compareTo(modifiedByName[a.first] ?: 0L)
                            "date_asc" -> (modifiedByName[a.first] ?: 0L).compareTo(modifiedByName[b.first] ?: 0L)
                            else -> a.first.compareTo(b.first, ignoreCase = true)
                        }
                    })
                    runOnUiThread {
                        if (showingPhoneFiles || currentPath != requestedPath || renderGeneration != remoteFilesRenderGeneration) return@runOnUiThread
                        filesBox.removeAllViews()
                        val folderCount = sorted.count { it.second }
                        val pkgEntries = sorted.filter { !it.second && it.first.endsWith(".pkg", true) }
                        val pkgBytes = pkgEntries.sumOf { it.third.coerceAtLeast(0L) }
                        val summary = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutDirection = View.LAYOUT_DIRECTION_RTL
                            gravity = Gravity.CENTER_VERTICAL
                            background = rounded(Color.parseColor("#0D203A"), 13f)
                            setPadding(dp(11), dp(10), dp(11), dp(10))
                            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                        }
                        fun statCell(label: String, value: String): LinearLayout = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                            addView(text(value, 14f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
                            addView(text(label, 9f, Color.parseColor("#8EACD0"), false).apply { gravity = Gravity.CENTER; maxLines = 1 })
                        }
                        summary.addView(statCell("المجلدات", folderCount.toString()))
                        summary.addView(statCell("ملفات PKG", pkgEntries.size.toString()))
                        summary.addView(statCell("حجم PKG", fmt(pkgBytes)))
                        filesBox.addView(summary)
                        var gridRow: LinearLayout? = null
                        var gridCount = 0
                        var renderedCount = 0
                        if (sorted.isEmpty()) filesBox.addView(text(if (searchTerm.isBlank()) "المجلد فارغ" else "لا توجد نتائج للبحث", 14f, gray, false))
                        lateinit var renderBatch: Runnable
                        renderBatch = Runnable {
                            if (renderGeneration != remoteFilesRenderGeneration || showingPhoneFiles || currentPath != requestedPath) return@Runnable
                            val batchEnd = minOf(renderedCount + 40, sorted.size)
                            for (entry in sorted.subList(renderedCount, batchEnd)) {
                            val name = entry.first
                            val isDir = entry.second
                            val size = entry.third
                            val icon = when {
                                isDir -> "folder"
                                name.endsWith(".pkg", true) -> "pkg"
                                name.endsWith(".prx", true) -> "prx"
                                name.endsWith(".png", true) || name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) || name.endsWith(".webp", true) -> "image"
                                name.endsWith(".mp4", true) || name.endsWith(".mkv", true) -> "movie"
                                name.endsWith(".zip", true) || name.endsWith(".7z", true) -> "archive"
                                name.endsWith(".txt", true) || name.endsWith(".json", true) -> "description"
                                else -> "insert_drive_file"
                            }
                            val stamp = modifiedByName[name] ?: 0L
                            val dateLabel = if (stamp > 0L) java.text.SimpleDateFormat("yyyy/MM/dd", Locale.US).format(java.util.Date(stamp)) else "التاريخ غير متاح"
                            val detail = if (isDir) "مجلد • اضغط لفتحه" else fmt(size) + " • " + dateLabel
                            val file = fileCard(icon, name, detail, fileGridMode)
                            file.setOnClickListener {
                                if (isDir) {
                                    selectedRemoteFileName = null
                                    currentPath = requestedPath.trimEnd('/') + "/" + name
                                    pathText.text = "📁 " + (if (currentPath == "/") "المجلد الرئيسي (/)" else currentPath)
                                    showFiles()
                                } else {
                                    selectedPhoneEntry = null
                                    selectedRemoteFileName = name
                                    showDarkDialog(AlertDialog.Builder(this@MainActivity)
                                        .setTitle(name)
                                        .setMessage(tr("الحجم: ") + fmt(size) + "\n" + tr("المسار: ") + currentPath)
                                        .setPositiveButton("إغلاق", null))
                                }
                            }
                            file.setOnLongClickListener {
                                selectedRemoteFileName = name
                                if (isDir) {
                                    showDarkDialog(AlertDialog.Builder(this@MainActivity).setTitle(name)
                                        .setItems(arrayOf("فتح المجلد", "حذف المجلد")) { _, which ->
                                            if (which == 0) {
                                                currentPath = requestedPath.trimEnd('/') + "/" + name
                                                pathText.text = "📁 " + (if (currentPath == "/") "المجلد الرئيسي (/)" else currentPath)
                                                showFiles()
                                            } else requestDeleteRemote(name)
                                        }.setNegativeButton("إلغاء", null))
                                } else {
                                    showRemoteFileActions(name, size)
                                }
                                true
                            }
                            val displayItem: View = if (!isDir && name.endsWith(".pkg", true)) {
                                LinearLayout(this@MainActivity).apply {
                                    orientation = LinearLayout.VERTICAL
                                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                                    addView(file, LinearLayout.LayoutParams(-1, -2))
                                    val actions = row().apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
                                    actions.addView(smallBtn("تثبيت مباشر") { downloadRemotePkgForDirectInstall(name, size) }.apply {
                                        background = rounded(Color.parseColor("#087CC4"), 9f)
                                        setTextColor(Color.WHITE)
                                        textSize = 9f
                                        includeFontPadding = false
                                        minHeight = dp(46)
                                        minimumHeight = dp(46)
                                        layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(5)) }
                                    })
                                    actions.addView(smallBtn("تنزيل للهاتف") { startDownload(name) }.apply {
                                        background = rounded(Color.parseColor("#1558A8"), 9f)
                                        setTextColor(Color.WHITE)
                                        textSize = 9f
                                        includeFontPadding = false
                                        minHeight = dp(46)
                                        minimumHeight = dp(46)
                                        layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(5)) }
                                    })
                                    addView(actions)
                                }
                            } else file
                            if (fileGridMode) {
                                if (gridRow == null || gridCount >= 2) {
                                    gridRow = row().apply {
                                        gravity = Gravity.TOP
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                                    }
                                    filesBox.addView(gridRow)
                                    gridCount = 0
                                }
                                val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                                params.setMargins(5, 5, 5, 5)
                                displayItem.layoutParams = params
                                gridRow?.addView(displayItem)
                                gridCount++
                            } else {
                                displayItem.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) }
                                filesBox.addView(displayItem)
                            }
                            }
                            renderedCount = batchEnd
                            if (renderedCount < sorted.size) filesBox.postDelayed(renderBatch, 16L)
                        }
                        renderBatch.run()
                    }
                setStatus("تم جلب " + sorted.size + " عنصر")
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus("فشل جلب القائمة: " + e.message) }
        }.start()
    }

    private fun pickPhoneFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
        }
        startActivityForResult(intent, 105)
    }

    private fun phoneParentUri(): Uri {
        val tree = phoneTreeUri ?: throw Exception("اختر مجلداً من الهاتف أولاً.")
        val id = phoneCurrentDocId ?: DocumentsContract.getTreeDocumentId(tree)
        return DocumentsContract.buildDocumentUriUsingTree(tree, id)
    }

    private fun makePhoneFolder(name: String) {
        val safeName = try { safeRemoteName(name) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus(e.message ?: "اسم غير صالح"); return }
        Thread {
            try {
                if (phoneTreeUri == null) {
                    if (!File(phoneCurrentPath, safeName).mkdir()) throw Exception("تعذر إنشاء المجلد؛ قد يكون موجوداً بالفعل.")
                } else {
                    DocumentsContract.createDocument(contentResolver, phoneParentUri(), DocumentsContract.Document.MIME_TYPE_DIR, safeName)
                        ?: throw Exception("تعذر إنشاء المجلد في موقع التخزين المختار.")
                }
                setStatus("تم إنشاء المجلد: " + safeName)
                showPhoneFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus("فشل إنشاء المجلد: " + (e.message ?: "تحقق من صلاحية التخزين.")) }
        }.start()
    }

    private fun showInitialPhoneAccessPrompt() {
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        if (prefs.getBoolean("phone_access_intro_shown", false) || hasPhoneStorageAccess()) return
        prefs.edit().putBoolean("phone_access_intro_shown", true).apply()
        AlertDialog.Builder(this)
            .setTitle("السماح بالوصول إلى ملفات الهاتف")
            .setMessage("يحتاج التطبيق إلى صلاحية ملفات الهاتف حتى يعرض المجلدات وملفات PKG والأغلفة داخل مدير الملفات. ستظهر لك شاشة أندرويد الرسمية لتفعيل الصلاحية.")
            .setPositiveButton("متابعة") { _, _ -> requestPhoneStorageAccess() }
            .setNegativeButton("لاحقاً", null)
            .setCancelable(true)
            .show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 501) {
            window.decorView.postDelayed({ showInitialPhoneAccessPrompt() }, 500L)
        } else if (requestCode == 506) {
            setStatus(if (hasPhoneStorageAccess()) "تم منح صلاحية ملفات الهاتف." else "لم يتم منح صلاحية ملفات الهاتف. يمكنك المحاولة من الإعدادات.")
            if (hasPhoneStorageAccess() && ::filesBox.isInitialized && showingPhoneFiles) showPhoneFiles()
        }
    }

    private fun requestPhoneStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            if (Environment.isExternalStorageManager()) return
            try { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + packageName))) }
            catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); try { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus("تعذر فتح إعداد صلاحية الملفات: " + (e.message ?: "")) } }
        } else if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 506)
        }
    }

    private fun hasPhoneStorageAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else Build.VERSION.SDK_INT < 23 || checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun showPhoneFiles() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) showPhoneFiles() }
            return
        }
        val root = Environment.getExternalStorageDirectory().canonicalFile
        fileGridMode = getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("file_grid_mode", false)
        try {
            val stat = android.os.StatFs(Environment.getDataDirectory().absolutePath)
            val total = stat.totalBytes.coerceAtLeast(0L); val free = stat.availableBytes.coerceAtLeast(0L)
            phoneStorageSummary?.text = "المستخدم: " + fmt((total - free).coerceAtLeast(0L)) + "  •  المتاح: " + fmt(free)
            phoneStorageRing?.invalidate()
        } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); phoneStorageSummary?.text = "مساحة الهاتف غير متاحة" }
        if (!hasPhoneStorageAccess()) {
            runOnUiThread {
                filesBox.removeAllViews()
                filesBox.addView(text("صلاحية ملفات الهاتف غير مفعّلة. يمكنك منحها من قسم الصلاحيات في الإعدادات أعلى التطبيق، ثم العودة إلى هنا.", 14f, gray, false).apply { setPadding(6, 16, 6, 16) })
            }
            setStatus("يلزم تفعيل صلاحية إدارة جميع الملفات لعرض مساحة الهاتف.")
            return
        }
        var current = try { File(phoneCurrentPath).canonicalFile } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError); root }
        val insidePhoneRoot = current == root || current.path.startsWith(root.path + File.separator)
        if (!insidePhoneRoot || !current.exists() || !current.isDirectory) current = root
        phoneCurrentPath = current.absolutePath
        getSharedPreferences("ps4", MODE_PRIVATE).edit().putString("phone_current_path", phoneCurrentPath).apply()
        runOnUiThread {
            phoneFolderSelectButton?.visibility = View.GONE
            pasteButton?.visibility = if (pendingPhoneCopyUri != null || pendingRemoteCopyPath != null) View.VISIBLE else View.GONE
            pathText.text = current.relativeToOrSelf(root).path.let { if (it == ".") "الهاتف / الرئيسية" else "الهاتف / " + it }
            filesBox.removeAllViews()
            filesBox.addView(text("جارٍ قراءة محتويات المجلد...", 14f, gray, false).apply { setPadding(8, 18, 8, 18) })
        }
        setStatus("جارٍ قراءة ملفات الهاتف...")
        Thread {
            try {
                val showHidden = getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("show_hidden_files", false)
                val entries = current.listFiles()?.filter { showHidden || !it.name.startsWith(".") }?.map { file ->
                    val mime = if (file.isDirectory) DocumentsContract.Document.MIME_TYPE_DIR else android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase(Locale.ROOT)) ?: "application/octet-stream"
                    PhoneFileEntry(file.name, file.absolutePath, Uri.fromFile(file), file.isDirectory, if (file.isFile) file.length() else 0L, file.lastModified(), mime)
                } ?: throw Exception("تعذر قراءة المجلد. تحقق من صلاحية التخزين.")
                val filtered = entries.filter { entry ->
                    entry.name.contains(searchTerm, ignoreCase = true) && when (phoneFilesFilter) {
                        "folders" -> entry.isDirectory
                        "pkg" -> !entry.isDirectory && entry.name.endsWith(".pkg", true)
                        "other" -> !entry.isDirectory && !entry.name.endsWith(".pkg", true)
                        else -> true
                    }
                }
                val sorted = filtered.sortedWith(Comparator { x, y ->
                    if (x.isDirectory != y.isDirectory) return@Comparator if (x.isDirectory) -1 else 1
                    when (sortMode) {
                        "name_desc" -> y.name.compareTo(x.name, true)
                        "size_desc" -> y.size.compareTo(x.size)
                        "size_asc" -> x.size.compareTo(y.size)
                        "date_desc" -> y.modified.compareTo(x.modified)
                        "date_asc" -> x.modified.compareTo(y.modified)
                        else -> x.name.compareTo(y.name, true)
                    }
                })
                runOnUiThread {
                    if (!showingPhoneFiles || phoneCurrentPath != current.absolutePath) return@runOnUiThread
                    filesBox.removeAllViews()
                    val folderCount = sorted.count { it.isDirectory }
                    val pkgEntries = sorted.filter { !it.isDirectory && it.name.endsWith(".pkg", true) }
                    val pkgBytes = pkgEntries.sumOf { it.size.coerceAtLeast(0L) }
                    val summary = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                        gravity = Gravity.CENTER_VERTICAL
                        background = rounded(Color.parseColor("#0D203A"), 13f)
                        setPadding(dp(11), dp(10), dp(11), dp(10))
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                    }
                    fun statCell(label: String, value: String): LinearLayout = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        addView(text(value, 14f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
                        addView(text(label, 9f, Color.parseColor("#8EACD0"), false).apply { gravity = Gravity.CENTER; maxLines = 1 })
                    }
                    summary.addView(statCell("المجلدات", folderCount.toString()))
                    summary.addView(statCell("ملفات PKG", pkgEntries.size.toString()))
                    summary.addView(statCell("حجم PKG", fmt(pkgBytes)))
                    filesBox.addView(summary)
                    var displayed = 0
                    var gridRow: LinearLayout? = null
                    var gridCount = 0
                    lateinit var renderNextBatch: () -> Unit
                    renderNextBatch = {
                        val batchEnd = minOf(displayed + 80, sorted.size)
                        for (entry in sorted.subList(displayed, batchEnd)) {
                            val item = LinearLayout(this).apply {
                                orientation = if (fileGridMode) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
                                gravity = if (fileGridMode) Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL
                                layoutDirection = View.LAYOUT_DIRECTION_RTL
                                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                                    intArrayOf(Color.parseColor("#172B48"), Color.parseColor("#0D1B31"))).apply {
                                    cornerRadius = dp(15).toFloat()
                                    setStroke(dp(1), if (selectedPhoneEntry?.documentId == entry.documentId)
                                        Color.parseColor("#3B91F0") else Color.parseColor("#263D5D"))
                                }
                                setPadding(dp(10), dp(10), dp(10), dp(10))
                                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
                            }
                            val icon = ImageView(this).apply {
                                val fileIconName = when {
                                    entry.isDirectory -> "folder"
                                    entry.name.endsWith(".pkg", true) -> "pkg"
                                    entry.name.endsWith(".prx", true) -> "prx"
                                    entry.name.endsWith(".zip", true) || entry.name.endsWith(".7z", true) -> "archive"
                                    entry.name.endsWith(".png", true) || entry.name.endsWith(".jpg", true) || entry.name.endsWith(".jpeg", true) -> "image"
                                    else -> "insert_drive_file"
                                }
                                setImageDrawable(materialIconDrawable(fileIconName, if (entry.isDirectory) Color.parseColor("#4B9BFF") else Color.parseColor("#8EA9D2"), 25))
                                layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply {
                                    if (fileGridMode) bottomMargin = dp(8) else marginStart = dp(10)
                                }
                            }
                            item.addView(icon)
                            val details = LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = if (fileGridMode) Gravity.CENTER_HORIZONTAL else Gravity.END
                                layoutParams = if (fileGridMode) LinearLayout.LayoutParams(-1, -2)
                                    else LinearLayout.LayoutParams(0, -2, 1f)
                            }
                            details.addView(text(entry.name, 13f, Color.WHITE, true).apply {
                                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                                textDirection = View.TEXT_DIRECTION_FIRST_STRONG_LTR
                                gravity = if (fileGridMode) Gravity.CENTER else Gravity.END
                                setPadding(dp(2), 0, dp(2), dp(3))
                            })
                            val dateLabel = if (entry.modified > 0L) java.text.SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.US).format(java.util.Date(entry.modified)) else "التاريخ غير متاح"
                            details.addView(text((if (entry.isDirectory) "مجلد" else fmt(entry.size)) + "  •  " + dateLabel, 10f, gray, false).apply { maxLines = 1 })
                            item.addView(details)
                            if (!entry.isDirectory && entry.name.endsWith(".pkg", true)) {
                                val directButton = smallBtn("⬇ تثبيت مباشر") {
                                    selectedPhoneEntry = entry
                                    if (entry.size > 0L) startDirectInstall(entry.uri, entry.name, entry.size)
                                    else setStatus("تعذر تحديد حجم ملف PKG للتثبيت المباشر.")
                                }.apply {
                                    textSize = 10f
                                    setTextColor(Color.WHITE)
                                    background = rounded(Color.parseColor("#087CC4"), 9f)
                                    minHeight = dp(40); minimumHeight = dp(40)
                                    layoutParams = LinearLayout.LayoutParams(-1, dp(36)).apply { topMargin = dp(3) }
                                }
                                details.addView(directButton)
                                details.addView(smallBtn("نقل إلى PS4") {
                                    enqueueFiles(listOf(entry.uri), true)
                                }.apply {
                                    textSize = 9f
                                    setTextColor(Color.WHITE)
                                    background = rounded(Color.parseColor("#1558A8"), 9f)
                                    minHeight = dp(34); minimumHeight = dp(34)
                                }, LinearLayout.LayoutParams(-1, dp(34)).apply { topMargin = dp(3) })
                            }
                            val more = android.widget.ImageButton(this).apply {
                                setImageDrawable(materialIconDrawable("more-vert", gray, 20))
                                background = rounded(Color.TRANSPARENT, 8f)
                                contentDescription = "خيارات " + entry.name
                                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { gravity = Gravity.END }
                                setOnClickListener { selectedPhoneEntry = entry; showPhoneFileActions(entry) }
                            }
                            item.addView(more)
                            item.setOnClickListener {
                                selectedRemoteFileName = null
                                selectedPhoneEntry = entry
                                if (entry.isDirectory) { phoneCurrentPath = entry.documentId; showPhoneFiles() } else showPhoneFileActions(entry)
                            }
                            item.setOnLongClickListener { selectedPhoneEntry = entry; showPhoneFileActions(entry); true }
                            if (fileGridMode) {
                                if (gridRow == null || gridCount >= 2) {
                                    gridRow = row().apply {
                                        gravity = Gravity.TOP
                                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                                    }
                                    filesBox.addView(gridRow)
                                    gridCount = 0
                                }
                                item.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                                    setMargins(dp(3), dp(3), dp(3), dp(3))
                                }
                                gridRow?.addView(item)
                                gridCount++
                            } else {
                                item.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                                    bottomMargin = dp(5)
                                }
                                filesBox.addView(item)
                            }
                        }
                        displayed = batchEnd
                        if (sorted.isEmpty()) filesBox.addView(text(if (searchTerm.isBlank()) "لا توجد عناصر في هذا التصنيف" else "لا توجد نتائج للبحث", 13f, gray, false).apply { setPadding(dp(8), dp(18), dp(8), dp(18)) })
                        if (displayed < sorted.size) {
                            lateinit var moreButtonRef: Button
                            moreButtonRef = smallBtn("عرض المزيد (" + (sorted.size - displayed) + ")") { filesBox.removeView(moreButtonRef); renderNextBatch() }
                            moreButtonRef.layoutParams = LinearLayout.LayoutParams(-1, dp(42)).apply { setMargins(0, dp(6), 0, dp(8)) }
                            filesBox.addView(moreButtonRef)
                        }
                    }
                    renderNextBatch()
                }
                setStatus("تم جلب " + sorted.size + " عنصر من الهاتف.")
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus("فشل قراءة ملفات الهاتف: " + (e.message ?: "تعذر الوصول إلى المجلد.")) }
        }.start()
    }

    private fun updatePhoneFilterTabs() {
        val tabs = phoneFilterTabs ?: return
        for (i in 0 until tabs.childCount) {
            val view = tabs.getChildAt(i) as? TextView ?: continue
            val key = when (view.text.toString()) { "المجلدات" -> "folders"; "PKG" -> "pkg"; "الأخرى" -> "other"; else -> "all" }
            view.setTextColor(if (phoneFilesFilter == key) Color.WHITE else gray)
            view.background = if (phoneFilesFilter == key) rounded(Color.parseColor("#1558D8"), 9f) else null
        }
    }

    private fun openPhoneFile(entry: PhoneFileEntry) {
        try {
            val uri = if (entry.uri.scheme == "file") FileProvider.getUriForFile(this, "$packageName.fileprovider", File(entry.documentId)) else entry.uri
            val mime = if (entry.mimeType.isBlank()) "*/*" else entry.mimeType
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, "فتح باستخدام"))
        } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            showPhoneFileInformation(entry)
            setStatus("لا يوجد تطبيق مناسب لفتح هذا النوع من الملفات. " + (e.message ?: ""))
        }
    }

    private fun showPhoneFileActions(entry: PhoneFileEntry) {
        val english = appLanguage() == "en"
        val date = if (entry.modified > 0L) java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(java.util.Date(entry.modified)) else ""
        val subtitle = (if (english) "Size: " else "الحجم: ") + (if (entry.isDirectory) "—" else fmt(entry.size)) +
            (if (date.isBlank()) "" else "\n" + (if (english) "Modified: " else "التاريخ: ") + date)
        val choices = if (entry.isDirectory) {
            listOf(
                (if (english) "Open folder" else "فتح المجلد") to "الدخول إلى هذا المجلد.",
                (if (english) "Rename" else "إعادة تسمية") to "تغيير اسم المجلد.",
                (if (english) "Delete" else "حذف") to "حذف المجلد من الهاتف.",
                (if (english) "Information" else "معلومات") to "عرض تفاصيل المجلد."
            )
        } else {
            val isPkg = entry.name.endsWith(".pkg", true)
            if (isPkg) listOf(
                (if (english) "Direct install" else "تثبيت مباشر") to "إرسال ملف PKG من الهاتف إلى Remote Package Installer على PS4.",
                (if (english) "Move to PS4" else "نقل إلى PS4") to "إضافة الملف إلى قائمة الرفع ثم نقله إلى جهاز PS4.",
                (if (english) "Copy to clipboard" else "نسخ") to "انسخ الملف ثم الصقه في تبويب الهاتف أو PS4.",
                (if (english) "Download" else "تنزيل") to "حفظ نسخة في مجلد التنزيلات.",
                (if (english) "Rename" else "إعادة تسمية") to "تغيير اسم الملف.",
                (if (english) "Delete" else "حذف") to "حذف الملف من الهاتف.",
                (if (english) "Information" else "معلومات") to "عرض تفاصيل الملف."
            ) else listOf(
                (if (english) "Move to PS4" else "نقل إلى PS4") to "إضافة الملف إلى قائمة الرفع ثم نقله إلى جهاز PS4.",
                (if (english) "Copy to clipboard" else "نسخ") to "انسخ الملف ثم الصقه في تبويب الهاتف أو PS4.",
                (if (english) "Download" else "تنزيل") to "حفظ نسخة في مجلد التنزيلات.",
                (if (english) "Rename" else "إعادة تسمية") to "تغيير اسم الملف.",
                (if (english) "Delete" else "حذف") to "حذف الملف من الهاتف.",
                (if (english) "Information" else "معلومات") to "عرض تفاصيل الملف."
            )
        }
        val isPkgFile = !entry.isDirectory && entry.name.endsWith(".pkg", true)
        showModernChoiceDialog(entry.name, subtitle, choices) { which ->
            if (entry.isDirectory) {
                when (which) {
                    0 -> {
                        phoneCurrentPath = entry.documentId
                        showPhoneFiles()
                    }
                    1 -> askName("الاسم الجديد") { renamePhoneFile(entry, it) }
                    2 -> requestDeletePhoneFile(entry)
                    3 -> showPhoneFileInformation(entry)
                }
            } else if (isPkgFile && which == 0) {
                if (entry.size <= 0L) {
                    setStatus("تعذر تحديد حجم ملف PKG للتثبيت المباشر.")
                } else {
                    setStatus("جارٍ تجهيز ملف PKG للتثبيت المباشر...")
                    startDirectInstall(entry.uri, entry.name, entry.size)
                }
            } else {
                val actionIndex = which - if (isPkgFile) 1 else 0
                when (actionIndex) {
                    0 -> {
                        try { contentResolver.takePersistableUriPermission(entry.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                        enqueueFiles(listOf(entry.uri))
                        showPage(0)
                        setStatus("تمت إضافة الملف إلى قائمة النقل. اضغط «بدء النقل» لبدء إرساله إلى PS4.")
                    }
                    1 -> {
                        pendingPhoneCopyUri = entry.uri
                        pendingPhoneCopyName = entry.name
                        runOnUiThread { pasteButton?.visibility = View.VISIBLE; updateFloatingPasteButton() }
                        setStatus("تم نسخ الملف من الهاتف. افتح تبويب PS4 واضغط زر اللصق الأسود العائم لنقله.")
                    }
                    2 -> downloadPhoneFile(entry)
                    3 -> askName("الاسم الجديد") { renamePhoneFile(entry, it) }
                    4 -> requestDeletePhoneFile(entry)
                    5 -> showPhoneFileInformation(entry)
                }
            }
        }
    }

    private fun downloadPhoneFile(entry: PhoneFileEntry) {
        if (entry.uri.scheme != "file") { setStatus("مصدر الملف لا يدعم النسخ المباشر إلى التنزيلات."); return }
        Thread {
            var copiedBytes = 0L
            var ioReadNanos = 0L
            var ioWriteNanos = 0L
            var ioReadCalls = 0L
            var ioWriteCalls = 0L
            val ioStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
            try {
                val source = File(entry.documentId)
                val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!folder.exists() && !folder.mkdirs()) throw Exception("تعذر إنشاء مجلد التنزيلات.")
                var target = File(folder, source.name)
                var index = 1
                while (target.exists()) {
                    target = File(folder, source.nameWithoutExtension + " (" + index++ + ")." + source.extension)
                }
                source.inputStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(256 * 1024)
                        while (true) {
                            val readStarted = android.os.SystemClock.elapsedRealtimeNanos()
                            val count = input.read(buffer)
                            ioReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStarted; ioReadCalls++
                            if (count < 0) break
                            if (count == 0) continue
                            val writeStarted = android.os.SystemClock.elapsedRealtimeNanos()
                            output.write(buffer, 0, count)
                            ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStarted; ioWriteCalls++
                            copiedBytes += count
                        }
                        val flushStarted = android.os.SystemClock.elapsedRealtimeNanos(); output.flush()
                        ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStarted
                    }
                }
                setStatus("تم حفظ نسخة في التنزيلات: " + target.name)
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus("تعذر تنزيل الملف: " + (e.message ?: "خطأ غير معروف")) }
            finally {
                ErrorLogManager.record(this@MainActivity, "phone-file-copy-io-metrics", null,
                    "bytes=$copiedBytes; read_ms=${ioReadNanos / 1_000_000}; write_ms=${ioWriteNanos / 1_000_000}; read_calls=$ioReadCalls; write_calls=$ioWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - ioStartedNanos) / 1_000_000}")
            }
        }.start()
    }

    private fun showPhoneFileInformation(entry: PhoneFileEntry) {
        val date = if (entry.modified > 0L) java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(java.util.Date(entry.modified)) else "غير متاح"
        showDarkDialog(AlertDialog.Builder(this)
            .setTitle("معلومات الملف")
            .setMessage("الاسم: " + entry.name + "\nالنوع: " + (if (entry.isDirectory) "مجلد" else entry.mimeType) +
                "\nالحجم: " + (if (entry.isDirectory) "—" else fmt(entry.size)) + "\nآخر تعديل: " + date)
            .setPositiveButton("إغلاق", null))
    }

    private fun pastePhoneCopy() {
        val source = pendingPhoneCopyUri
        val name = pendingPhoneCopyName
        if (source == null || name.isNullOrBlank()) { setStatus("لا يوجد ملف منسوخ داخل الهاتف."); return }
        Thread {
            var targetFile: File? = null
            var targetUri: Uri? = null
            try {
                val targetName = (if (appLanguage() == "en") "Copy of " else "نسخة من ") + name
                val input = if (source.scheme == "file") FileInputStream(File(source.path!!)) else contentResolver.openInputStream(source)
                    ?: throw Exception("تعذر قراءة الملف الأصلي.")
                var copied = 0L
                input.use { src ->
                    val output: OutputStream
                    if (phoneTreeUri == null) {
                        targetFile = File(phoneCurrentPath, targetName)
                        if (targetFile!!.exists()) throw Exception("يوجد ملف بالاسم نفسه في هذا المجلد.")
                        output = FileOutputStream(targetFile!!)
                        targetUri = Uri.fromFile(targetFile!!)
                    } else {
                        val mime = contentResolver.getType(source) ?: "application/octet-stream"
                        targetUri = DocumentsContract.createDocument(contentResolver, phoneParentUri(), mime, targetName)
                            ?: throw Exception("تعذر إنشاء النسخة في المجلد الحالي.")
                        output = contentResolver.openOutputStream(targetUri!!, "wt") ?: throw Exception("تعذر الكتابة إلى النسخة الجديدة.")
                    }
                    output.use { dst ->
                        val buffer = ByteArray(1024 * 1024)
                        while (true) { val count = src.read(buffer); if (count < 0) break; dst.write(buffer, 0, count); copied += count }
                        dst.flush()
                    }
                }
                pendingPhoneCopyUri = null; pendingPhoneCopyName = null
                runOnUiThread { pasteButton?.visibility = if (pendingRemoteCopyPath != null) View.VISIBLE else View.GONE; updateFloatingPasteButton() }
                recordTransfer("نسخ داخل الهاتف", name)
                setStatus("تم نسخ الملف داخل الهاتف • " + fmt(copied))
                showPhoneFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                try { if (targetFile != null) targetFile!!.delete() else if (targetUri != null) DocumentsContract.deleteDocument(contentResolver, targetUri!!) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                setStatus("فشل نسخ الملف داخل الهاتف: " + (e.message ?: "خطأ غير معروف"))
            }
        }.start()
    }

    private fun renamePhoneFile(entry: PhoneFileEntry, newName: String) {
        if (newName.isBlank() || newName.contains("/") || newName.contains("\\")) {
            setStatus("اسم الملف غير صالح.")
            return
        }
        Thread {
            try {
                if (entry.uri.scheme == "file") {
                    val old = File(entry.documentId)
                    if (!old.renameTo(File(old.parentFile, newName))) throw Exception("تعذرت إعادة تسمية الملف.")
                } else DocumentsContract.renameDocument(contentResolver, entry.uri, newName)
                    ?: throw Exception("مزود الملفات لم يقبل إعادة التسمية.")
                setStatus("تمت إعادة تسمية الملف.")
                showPhoneFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setStatus("فشلت إعادة التسمية: " + (e.message ?: "خطأ غير معروف"))
            }
        }.start()
    }

    private fun requestDeletePhoneFile(entry: PhoneFileEntry) {
        if (!getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("confirm_delete", true)) {
            deletePhoneFile(entry)
            return
        }
        AlertDialog.Builder(this).setTitle("تأكيد الحذف")
            .setMessage("هل تريد حذف «" + entry.name + "» من الهاتف؟")
            .setPositiveButton("حذف") { _, _ -> deletePhoneFile(entry) }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun deletePhoneFile(entry: PhoneFileEntry) {
        Thread {
            try {
                val deleted = if (entry.uri.scheme == "file") { val target = File(entry.documentId); if (target.isDirectory) target.deleteRecursively() else target.delete() } else DocumentsContract.deleteDocument(contentResolver, entry.uri)
                if (!deleted) throw Exception("تعذر حذف العنصر.")
                setStatus("تم حذف " + entry.name + " من الهاتف.")
                showPhoneFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setStatus("فشل حذف العنصر: " + (e.message ?: "تحقق من صلاحية المجلد."))
            }
        }.start()
    }

    private fun calculatePhoneMd5(entry: PhoneFileEntry) {
        Thread {
            try {
                val digest = MessageDigest.getInstance("MD5")
                val input = contentResolver.openInputStream(entry.uri) ?: throw Exception("تعذر قراءة الملف.")
                input.use { stream ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                }
                val md5 = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
                setStatus("MD5 • " + entry.name + " • " + md5)
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setStatus("تعذر حساب MD5: " + (e.message ?: "خطأ غير معروف"))
            }
        }.start()
    }

    private fun transferPhoneCopyToPs4() {
        val source = pendingPhoneCopyUri
        val originalName = pendingPhoneCopyName
        if (source == null || originalName.isNullOrBlank()) { setStatus("انسخ ملفاً من الهاتف أولاً."); return }
        if (queueRunning || urlDownloadRunning || phoneCopyRunning || directInstallServer != null || phoneCopyDataSocket != null) {
            setStatus("انتظر انتهاء عملية النقل الحالية أولاً."); return
        }
        val targetName = try { safeRemoteName(originalName) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            setStatus(e.message ?: "اسم الملف غير صالح."); return
        }
        val targetPath = currentPath.trimEnd('/') + "/" + targetName
        val totalSize = fileSize(source)
        if (totalSize <= 0L) { setStatus("تعذر قراءة حجم الملف المنسوخ من الهاتف."); return }
        phoneCopyCancelRequested = false
        TransferRuntime.cancelRequested = false
        TransferRuntime.paused = false
        if (!startTransferKeepAlive()) return
        phoneCopyRunning = true

        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 12, 20, 14) }
        val header = row().apply { gravity = Gravity.CENTER_VERTICAL }
        val title = text("نقل ملف من الهاتف إلى PS4", 16f, Color.WHITE, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        header.addView(title)
        val close = text("×", 30f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(44, 44)
            setOnClickListener {
                phoneCopyDialog?.dismiss()
                phoneCopyDialog = null
                showPage(0)
            }
        }
        header.addView(close)
        panel.addView(header)
        val detail = text(originalName + "\n" + fmt(0L) + " / " + fmt(totalSize) + " • 0%", 13f, gray, false)
        panel.addView(detail)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 0
            layoutParams = LinearLayout.LayoutParams(-1, 12).apply { setMargins(0, 14, 0, 10) }
        }
        panel.addView(bar)
        val speed = text("0.00 MB/s • جارٍ الاتصال...", 12f, Color.WHITE, true)
        panel.addView(speed)
        var pauseButton: Button? = null
        val pause = smallBtn("إيقاف مؤقت") {
            phoneCopyPaused = !phoneCopyPaused
            TransferRuntime.paused = phoneCopyPaused
            pauseButton?.text = tr(if (phoneCopyPaused) "استئناف النقل" else "إيقاف مؤقت")
            synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
            sendNotificationCommand(if (phoneCopyPaused) TransferKeepAliveService.ACTION_PAUSE else TransferKeepAliveService.ACTION_RESUME)
            setStatus(if (phoneCopyPaused) "تم إيقاف النقل من الهاتف إلى PS4 مؤقتاً." else "تم استئناف النقل من الهاتف إلى PS4.")
        }
        pauseButton = pause
        pause.layoutParams = LinearLayout.LayoutParams(-1, 48).apply { setMargins(0, 14, 0, 0) }
        panel.addView(pause)
        phoneCopyPauseButton = pause
        val cancel = smallBtn("إلغاء النقل") {
            phoneCopyCancelRequested = true
            phoneCopyPaused = false
            TransferRuntime.cancelRequested = true
            try { phoneCopyDataSocket?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
            synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
            setStatus("جارٍ إلغاء نقل الملف من الهاتف إلى PS4...")
        }
        cancel.layoutParams = LinearLayout.LayoutParams(-1, 48).apply { setMargins(0, 8, 0, 0) }
        panel.addView(cancel)
        val dialog = AlertDialog.Builder(this).setView(panel).setCancelable(false).create()
        phoneCopyDialog = dialog
        dialog.show()
        dialog.window?.setBackgroundDrawable(rounded(cardColor, 20f))
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
        setStatus("جارٍ نقل " + originalName + " إلى مجلد PS4 الحالي...")

        Thread {
            var copied = 0L
            var readNanos = 0L
            var writeNanos = 0L
            var readCalls = 0L
            var writeCalls = 0L
            var failed = false
            var cancelled = false
            var remoteWriteStarted = false
            try {
                ftp { f ->
                    val existing = f.send("SIZE " + targetPath)
                    if (existing.startsWith("213")) throw Exception("يوجد ملف بالاسم نفسه في مجلد PS4 الحالي.")
                    val dataSocket = f.data()
                    phoneCopyDataSocket = dataSocket
                    try {
                        val response = f.send("STOR " + targetPath)
                        if (!response.startsWith("1")) throw Exception("رفض PS4 استقبال الملف: " + response)
                        remoteWriteStarted = true
                        val input = BufferedInputStream(contentResolver.openInputStream(source)
                            ?: throw Exception("تعذر قراءة الملف من الهاتف."), 4 * 1024 * 1024)
                        val output = BufferedOutputStream(dataSocket.getOutputStream(), 128 * 1024)
                        val buffer = ByteArray(128 * 1024)
                        val started = android.os.SystemClock.elapsedRealtime()
                        var lastUi = started
                        var lastSample = started
                        var lastSampleBytes = 0L
                        var speedBytes = 0.0
                        var wasPaused = false
                        input.use { src ->
                            output.use { dst ->
                                while (true) {
                                    if (phoneCopyCancelRequested || TransferRuntime.cancelRequested) throw InterruptedException("ألغيت عملية النقل.")
                                    while (phoneCopyPaused || TransferRuntime.paused) {
                                        if (phoneCopyCancelRequested || TransferRuntime.cancelRequested) throw InterruptedException("ألغيت عملية النقل.")
                                        wasPaused = true
                                        synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.wait(300L) }
                                    }
                                    if (wasPaused) {
                                        lastSample = android.os.SystemClock.elapsedRealtime()
                                        lastSampleBytes = copied
                                        speedBytes = 0.0
                                        wasPaused = false
                                    }
                                    val readStart = android.os.SystemClock.elapsedRealtimeNanos()
                                    val count = src.read(buffer)
                                    readNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStart
                                    readCalls++
                                    if (count < 0) break
                                    if (count == 0) continue
                                    val writeStart = android.os.SystemClock.elapsedRealtimeNanos()
                                    dst.write(buffer, 0, count)
                                    writeNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStart
                                    writeCalls++
                                    copied += count
                                    val now = android.os.SystemClock.elapsedRealtime()
                                    if (now - lastSample >= 300L || copied >= totalSize) {
                                        val measured = (copied - lastSampleBytes) / ((now - lastSample).coerceAtLeast(1L) / 1000.0)
                                        speedBytes = if (speedBytes <= 0.0) measured else speedBytes * 0.55 + measured * 0.45
                                        lastSample = now
                                        lastSampleBytes = copied
                                    }
                                    if (now - lastUi >= 250L || copied >= totalSize) {
                                        lastUi = now
                                        val percent = (copied * 100L / totalSize).toInt().coerceIn(0, 100)
                                        val speedMb = speedBytes / 1048576.0
                                        val elapsedSeconds = ((now - started).coerceAtLeast(1L) / 1000.0)
                                        val averageMb = copied / elapsedSeconds / 1048576.0
                                        val eta = if (speedBytes > 1.0) formatEta(kotlin.math.ceil((totalSize - copied).coerceAtLeast(0L) / speedBytes).toLong()) else "جارٍ حساب الوقت..."
                                        runOnUiThread {
                                            val message = fmt(copied) + " / " + fmt(totalSize) + " • " + percent + "%"
                                            detail.text = originalName + "\n" + message
                                            bar.progress = (copied * 1000L / totalSize).toInt().coerceIn(0, 1000)
                                            speed.text = String.format(Locale.US, "الحالية %.2f MB/s • المتوسط %.2f MB/s", speedMb, averageMb) + " • " + tr("الوقت المتبقي: ") + eta
                                            if (::progress.isInitialized) { progress.max = 1000; progress.progress = bar.progress }
                                            if (::speedText.isInitialized) speedText.text = originalName + "\n" + message + "\n" + speed.text
                                        }
                                        updateTransferNotification(originalName, percent, fmt(copied) + " / " + fmt(totalSize) + " • " + String.format(Locale.US, "%.2f MB/s", speedMb))
                                    }
                                }
                                if (copied != totalSize) {
                                    throw Exception("حجم الملف المقروء لا يطابق حجمه الأصلي؛ أُوقف النقل لمنع حفظ نسخة ناقصة.")
                                }
                                val flushStart = android.os.SystemClock.elapsedRealtimeNanos()
                                dst.flush()
                                writeNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStart
                            }
                        }
                        ErrorLogManager.record(this@MainActivity, "phone-to-ps4-transfer-metrics", null,
                            "bytes=$copied; read_ms=${readNanos / 1_000_000}; write_ms=${writeNanos / 1_000_000}; read_calls=$readCalls; write_calls=$writeCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - started) / 1_000_000}; read_mib_s=${if (readNanos > 0) copied / (readNanos / 1_000_000_000.0) / 1048576.0 else 0.0}; write_mib_s=${if (writeNanos > 0) copied / (writeNanos / 1_000_000_000.0) / 1048576.0 else 0.0}")
                        dataSocket.close()
                        val finalReply = f.readReply()
                        if (!finalReply.startsWith("2")) throw Exception("لم يؤكد PS4 اكتمال استقبال الملف: " + finalReply)
                        val remoteSizeReply = f.send("SIZE " + targetPath)
                        if (remoteSizeReply.startsWith("213")) {
                            val remoteSize = remoteSizeReply.substringAfter("213").trim().toLongOrNull()
                            if (remoteSize != null && remoteSize != totalSize) throw Exception("حجم الملف على PS4 لا يطابق حجم الملف الأصلي.")
                        }
                        remoteWriteStarted = false
                    } finally {
                        phoneCopyDataSocket = null
                        try { dataSocket.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                    }
                }
                pendingPhoneCopyUri = null
                pendingPhoneCopyName = null
                runOnUiThread { updateFloatingPasteButton() }
                recordTransfer("نقل من الهاتف إلى PS4", originalName)
                remoteDirectoryCache.remove(currentPath)
                updateTransferNotification(originalName, 100, "Transfer complete • " + fmt(copied))
                runOnUiThread {
                    pasteButton?.visibility = if (pendingRemoteCopyPath != null) View.VISIBLE else View.GONE
                    progress.max = 1000
                    progress.progress = 1000
                    speedText.text = originalName + " • اكتمل النقل بنجاح"
                    detail.text = originalName + "\n" + fmt(copied) + " / " + fmt(totalSize) + " • 100%"
                    bar.progress = 1000
                    speed.text = "اكتمل النقل بنجاح"
                    cancel.visibility = View.GONE
                    pause.visibility = View.GONE
                    setStatus("اكتمل نقل " + originalName + " إلى PS4 بنجاح.")
                    Handler(Looper.getMainLooper()).postDelayed({
                        if (phoneCopyDialog === dialog) {
                            dialog.dismiss()
                            phoneCopyDialog = null
                        }
                        if (!showingPhoneFiles) showFiles()
                    }, 1600L)
                }
            } catch (e: InterruptedException) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                ErrorLogManager.record(this@MainActivity, "phone-to-ps4-transfer-cancelled", e, "bytes=$copied; read_ms=${readNanos / 1_000_000}; write_ms=${writeNanos / 1_000_000}")
                cancelled = true
                try { ftp { it.send("DELE " + targetPath) } } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                remoteWriteStarted = false
                setStatus("تم إلغاء نقل الملف من الهاتف إلى PS4.")
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                ErrorLogManager.record(this@MainActivity, "phone-to-ps4-transfer", e, "bytes=$copied; read_ms=${readNanos / 1_000_000}; write_ms=${writeNanos / 1_000_000}")
                if (phoneCopyCancelRequested || TransferRuntime.cancelRequested) {
                    cancelled = true
                    try { ftp { it.send("DELE " + targetPath) } } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                    remoteWriteStarted = false
                    setStatus("تم إلغاء نقل الملف من الهاتف إلى PS4.")
                } else {
                    failed = true
                    if (remoteWriteStarted) {
                        try { ftp { it.send("DELE " + targetPath) } } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                        remoteWriteStarted = false
                    }
                    setStatus("فشل نقل الملف إلى PS4: " + (e.message ?: "خطأ غير معروف"))
                }
            } finally {
                phoneCopyDataSocket = null
                phoneCopyRunning = false
                phoneCopyPaused = false
                TransferRuntime.paused = false
                TransferRuntime.cancelRequested = false
                synchronized(phoneCopyPauseLock) { phoneCopyPauseLock.notifyAll() }
                phoneCopyPauseButton = null
                stopTransferKeepAlive()
                runOnUiThread {
                    if (cancelled || failed) {
                        cancel.visibility = View.GONE
                        pause.visibility = View.GONE
                        speed.text = if (cancelled) "تم إلغاء النقل" else "فشل النقل"
                        if (phoneCopyDialog === dialog) {
                            Handler(Looper.getMainLooper()).postDelayed({
                                if (phoneCopyDialog === dialog) {
                                    dialog.dismiss()
                                    phoneCopyDialog = null
                                }
                            }, 1300L)
                        }
                    }
                }
            }
        }.start()
    }

    private fun pasteRemoteCopy() {
        val source = pendingRemoteCopyPath
        val sourceName = pendingRemoteCopyName
        if (source.isNullOrBlank() || sourceName.isNullOrBlank()) {
            setStatus("لا يوجد ملف منسوخ. اختر ملفاً ثم اضغط نسخ داخل PS4.")
            return
        }
        val nameInput = EditText(this).apply { setText(sourceName); setSelection(text.length) }
        AlertDialog.Builder(this).setTitle("اسم النسخة في المجلد الحالي").setView(nameInput)
            .setPositiveButton("لصق") { _, _ ->
                val targetName = try { safeRemoteName(nameInput.text.toString()) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                    setStatus(e.message ?: "اسم غير صالح"); return@setPositiveButton
                }
                val target = currentPath.trimEnd('/') + "/" + targetName
                if (target == source) { setStatus("اختر مجلداً آخر أو غيّر اسم النسخة."); return@setPositiveButton }
                copyRemoteFile(source, target, targetName)
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun copyRemoteFile(sourcePath: String, targetPath: String, targetName: String) {
        setStatus("جارٍ نسخ الملف داخل جهاز PS4...")
        Thread {
            val sourceFtp = Ftp(ps4Ip(), ftpPort())
            val targetFtp = Ftp(ps4Ip(), ftpPort())
            var sourceData: Socket? = null
            var targetData: Socket? = null
            var targetCreated = false
            try {
                sourceFtp.connect()
                targetFtp.connect()
                val sourceSizeReply = sourceFtp.send("SIZE " + sourcePath)
                val totalSize = if (sourceSizeReply.startsWith("213")) sourceSizeReply.substringAfter("213").trim().toLongOrNull() ?: -1L else -1L
                val exists = targetFtp.send("SIZE " + targetPath)
                if (exists.startsWith("213")) throw Exception("يوجد ملف بالاسم نفسه في المجلد الهدف. غيّر اسم النسخة.")
                sourceData = sourceFtp.data()
                targetData = targetFtp.data()
                val readReply = sourceFtp.send("RETR " + sourcePath)
                if (!readReply.startsWith("1")) throw Exception(readReply)
                val writeReply = targetFtp.send("STOR " + targetPath)
                if (!writeReply.startsWith("1")) throw Exception(writeReply)
                targetCreated = true
                val input = BufferedInputStream(sourceData.getInputStream(), 4 * 1024 * 1024)
                val output = BufferedOutputStream(targetData.getOutputStream(), 128 * 1024)
                val buffer = ByteArray(128 * 1024)
                var copied = 0L
                var ioReadNanos = 0L; var ioWriteNanos = 0L; var ioReadCalls = 0L; var ioWriteCalls = 0L
                val ioStartedNanos = android.os.SystemClock.elapsedRealtimeNanos()
                val started = android.os.SystemClock.elapsedRealtime()
                var lastUpdate = started
                var lastSample = started
                var lastSampleBytes = 0L
                var speedBytesPerSecond = 0.0
                while (true) {
                    val readStarted = android.os.SystemClock.elapsedRealtimeNanos()
                    val count = input.read(buffer)
                    ioReadNanos += android.os.SystemClock.elapsedRealtimeNanos() - readStarted; ioReadCalls++
                    if (count < 0) break
                    if (count == 0) continue
                    val writeStarted = android.os.SystemClock.elapsedRealtimeNanos()
                    output.write(buffer, 0, count)
                    ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - writeStarted; ioWriteCalls++
                    copied += count
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastSample >= 200L || (totalSize > 0L && copied >= totalSize)) {
                        val elapsedSeconds = (now - lastSample).coerceAtLeast(1L) / 1000.0
                        val measured = (copied - lastSampleBytes) / elapsedSeconds
                        speedBytesPerSecond = if (speedBytesPerSecond <= 0.0) measured
                            else speedBytesPerSecond * 0.25 + measured * 0.75
                        lastSample = now
                        lastSampleBytes = copied
                    }
                    if (now - lastUpdate >= 250L || (totalSize > 0L && copied >= totalSize)) {
                        val speed = speedBytesPerSecond / 1048576.0
                        val eta = if (totalSize > copied && speedBytesPerSecond > 1.0)
                            formatEta(kotlin.math.ceil((totalSize - copied) / speedBytesPerSecond).toLong())
                            else tr("جارٍ حساب الوقت...")
                        runOnUiThread {
                            progress.max = 1000
                            progress.progress = if (totalSize > 0L) ((copied.toDouble() / totalSize) * 1000.0).toInt().coerceIn(0, 1000) else 0
                            speedText.text = "نسخ داخل PS4: " + targetName + "\n" + fmt(copied) +
                                (if (totalSize > 0L) " / " + fmt(totalSize) else "") + " • " +
                                "\u2066" + String.format(Locale.US, "%.2f MB/s", speed) + "\u2069" + "\n" + tr("الوقت المتبقي: ") + "\u2066" + eta + "\u2069"
                        }
                        lastUpdate = now
                    }
                }
                if (totalSize > 0L && copied != totalSize) {
                    throw Exception("حجم البيانات المنسوخة لا يطابق حجم الملف الأصلي؛ أُوقف النسخ لمنع حفظ ملف ناقص.")
                }
                val flushStarted = android.os.SystemClock.elapsedRealtimeNanos(); output.flush()
                ioWriteNanos += android.os.SystemClock.elapsedRealtimeNanos() - flushStarted
                ErrorLogManager.record(this@MainActivity, "ps4-remote-copy-io-metrics", null, "bytes=$copied; read_ms=${ioReadNanos / 1_000_000}; write_ms=${ioWriteNanos / 1_000_000}; read_calls=$ioReadCalls; write_calls=$ioWriteCalls; total_ms=${(android.os.SystemClock.elapsedRealtimeNanos() - ioStartedNanos) / 1_000_000}")
                output.close()
                input.close()
                targetData.close(); targetData = null
                sourceData.close(); sourceData = null
                val sourceDone = sourceFtp.readReply()
                val targetDone = targetFtp.readReply()
                if (!sourceDone.startsWith("2")) throw Exception(sourceDone)
                if (!targetDone.startsWith("2")) throw Exception(targetDone)
                if (totalSize > 0L) {
                    val copiedSizeReply = targetFtp.send("SIZE " + targetPath)
                    if (copiedSizeReply.startsWith("213")) {
                        val copiedSize = copiedSizeReply.substringAfter("213").trim().toLongOrNull()
                        if (copiedSize != null && copiedSize != totalSize)
                            throw Exception("حجم النسخة على PS4 لا يطابق حجم الملف الأصلي.")
                    }
                }
                targetCreated = false
                recordTransfer("نسخ داخل PS4", sourcePath + " → " + targetPath)
                setStatus("تم نسخ الملف داخل PS4 بنجاح. لم يُحفظ على الهاتف.")
                if (pendingRemoteCopyPath == sourcePath) {
                    pendingRemoteCopyPath = null
                    pendingRemoteCopyName = null
                }
                showFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                try { sourceData?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                try { targetData?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                if (targetCreated) {
                    try {
                        val cleanup = Ftp(ps4Ip(), ftpPort())
                        cleanup.connect()
                        cleanup.send("DELE " + targetPath)
                        cleanup.readReply()
                        cleanup.close()
                    } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                }
                setStatus("فشل نسخ الملف داخل PS4: " + (e.message ?: "خطأ غير معروف") +
                    if (targetCreated) " • حُذفت النسخة غير المكتملة إن أمكن." else "")
            }
            finally {
                try { sourceData?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                try { targetData?.close() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
                sourceFtp.close()
                targetFtp.close()
            }
        }.start()
    }

    private fun requestDeleteRemote(name: String) {
        if (!getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("confirm_delete", true)) {
            deleteRemote(name)
            return
        }
        AlertDialog.Builder(this).setTitle("تأكيد الحذف")
            .setMessage("هل تريد حذف «" + name + "» من جهاز PS4؟")
            .setPositiveButton("حذف") { _, _ -> deleteRemote(name) }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun startDownload(name: String) {
        pendingDownloadName = try { safeRemoteName(name) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
            setStatus(e.message ?: "اسم الملف غير صالح")
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        intent.putExtra(Intent.EXTRA_TITLE, name)
        startActivityForResult(intent, 101)
    }

    private fun renameRemote(oldName: String, newName: String) {
        val safeName = try { safeRemoteName(newName) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus(e.message ?: "اسم غير صالح"); return }
        val safeOldName = try { safeRemoteName(oldName) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus(e.message ?: "اسم غير صالح"); return }
        Thread {
            try {
                ftp { f ->
                    val oldPath = currentPath.trimEnd('/') + "/" + safeOldName
                    val newPath = currentPath.trimEnd('/') + "/" + safeName
                    val from = f.send("RNFR " + oldPath)
                    if (!from.startsWith("3")) throw Exception("تعذر تحديد الملف: " + from)
                    val to = f.send("RNTO " + newPath)
                    if (!to.startsWith("2")) throw Exception("فشلت إعادة التسمية: " + to)
                    recordTransfer("إعادة تسمية", oldName + " ← " + safeName)
                    setStatus("تمت إعادة التسمية بنجاح")
                }
                remoteDirectoryCache.remove(currentPath)
                showFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus("فشلت إعادة التسمية: " + e.message) }
        }.start()
    }

    private fun recordTransfer(action:String,name:String){
        val prefs=getSharedPreferences("ps4",MODE_PRIVATE)
        if(!prefs.getBoolean("history_enabled",true))return
        val history=prefs.getStringSet("transfer_history",emptySet())?.toMutableSet()?:mutableSetOf()
        history.add(System.currentTimeMillis().toString()+" | "+action+" | "+name)
        prefs.edit().putStringSet("transfer_history",history).apply()
        runOnUiThread{renderHomeHistory()}
    }

    private fun renderHomeHistory(){
        if (Looper.myLooper() != Looper.getMainLooper()) {
            discoveryHandler.post { if (!isFinishing && !isDestroyed) renderHomeHistory() }
            return
        }
        val box=homeHistoryBox?:return
        box.removeAllViews()
        val items=getSharedPreferences("ps4",MODE_PRIVATE).getStringSet("transfer_history",emptySet())?.toList()
            ?.sortedByDescending{it.substringBefore(" | ").toLongOrNull()?:0L}?.take(3).orEmpty()
        if(items.isEmpty()){
            box.addView(text("لا توجد عمليات نقل سابقة",11f,Color.parseColor("#8FA8CB"),false).apply{gravity=Gravity.CENTER;setPadding(0,dp(14),0,dp(8))})
            return
        }
        items.forEach{item->
            val parts=item.split(" | ",limit=3);val name=parts.getOrNull(2).orEmpty();val action=parts.getOrNull(1).orEmpty()
            val line=row().apply{gravity=Gravity.CENTER_VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_RTL;background=rounded(Color.parseColor("#0A1B34"),11f);setPadding(dp(9),dp(8),dp(9),dp(8));layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6)}}
            line.addView(ImageView(this).apply{setImageDrawable(materialIconDrawable(if(action.contains("رفع")||action.contains("نقل"))"check" else "file",Color.parseColor("#6EAFFF"),20));layoutParams=LinearLayout.LayoutParams(dp(24),dp(24)).apply{marginStart=dp(8)}})
            line.addView(text(name,11f,Color.WHITE,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END;layoutParams=LinearLayout.LayoutParams(0,-2,1f)})
            line.addView(text(action,9f,Color.parseColor("#8FA8CB"),false));box.addView(line)
        }
    }

    private var historyDialog: AlertDialog? = null

    private fun showHistory() {
        historyDialog?.dismiss()
        val history = getSharedPreferences("ps4", MODE_PRIVATE).getStringSet("transfer_history", emptySet())?.toList()?.sortedDescending() ?: emptyList()
        val english = appLanguage() == "en"
        val labels = if (english) listOf("All", "Upload", "Download", "Rename") else listOf("الكل", "رفع", "تنزيل", "إعادة تسمية")
        val icons = listOf("list", "upload", "download", "edit")
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(4)) }
        labels.forEachIndexed { index, label ->
            val option = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                background = rounded(surfaceAlt, 12f)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(7) }
            }
            option.addView(ImageView(this).apply {
                setImageDrawable(materialIconDrawable(icons[index], Color.parseColor("#58A8FF"), 21))
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(12) }
            })
            option.addView(text(label, 14f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
            option.addView(ImageView(this).apply { setImageDrawable(materialIconDrawable("chevron-left", gray, 18)); layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)) })
            option.setOnClickListener {
                historyDialog?.dismiss()
                val filtered = when (index) {
                    1 -> history.filter { it.contains("| رفع |") }
                    2 -> history.filter { it.contains("| تنزيل |") }
                    3 -> history.filter { it.contains("| إعادة تسمية |") }
                    else -> history
                }
                val detail = AlertDialog.Builder(this).setTitle(label)
                    .setMessage(if (filtered.isEmpty()) "لا توجد عمليات ضمن هذا التصنيف" else filtered.joinToString("\n"))
                    .setPositiveButton("إغلاق", null)
                    .setNeutralButton("مسح السجل") { _, _ ->
                        AlertDialog.Builder(this).setMessage("هل تريد مسح سجل العمليات بالكامل؟")
                            .setPositiveButton("مسح") { _, _ -> getSharedPreferences("ps4", MODE_PRIVATE).edit().remove("transfer_history").apply(); renderHomeHistory(); setStatus("تم مسح سجل النقل") }
                            .setNegativeButton("إلغاء", null).show()
                    }.create()
                detail.setOnDismissListener { if (historyDialog === detail) historyDialog = null }
                detail.show()
                historyDialog = detail
            }
            content.addView(option)
        }
        val dialog = AlertDialog.Builder(this).setTitle("سجل عمليات النقل").setView(content)
            .setNegativeButton("إغلاق", null).create()
        dialog.setOnDismissListener { if (historyDialog === dialog) historyDialog = null }
        dialog.show()
        dialog.window?.setLayout(minOf(dp(360), resources.displayMetrics.widthPixels - dp(40)), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        historyDialog = dialog
    }

    private fun clearCompletedTasks() {
        synchronized(queueLock) {
            transferQueue.removeAll { it.state == "done" }
            persistQueueLocked()
        }
        renderQueue()
        setStatus("تم حذف المهام المكتملة من القائمة.")
    }

    private fun confirmClearQueue() {
        if (!getSharedPreferences("ps4", MODE_PRIVATE).getBoolean("confirm_clear_queue", true)) {
            synchronized(queueLock) {
                transferQueue.removeAll { it.state != "running" }
                persistQueueLocked()
            }
            renderQueue()
            setStatus("تم تنظيف قائمة النقل.")
            return
        }
        AlertDialog.Builder(this).setTitle("مسح قائمة النقل")
            .setMessage("سيتم حذف المهام غير النشطة من القائمة. المهمة الجاري نقلها لن تُحذف.")
            .setPositiveButton("متابعة") { _, _ ->
                synchronized(queueLock) {
                    transferQueue.removeAll { it.state != "running" }
                    persistQueueLocked()
                }
                renderQueue()
                setStatus("تم تنظيف قائمة النقل.")
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun autoDetectFtpPort() {
        val host = try { ps4Ip() } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setConnectionStatus(e.message ?: "عنوان IP غير صالح", false); return }
        saveAll()
        setConnectionStatus("جارٍ فحص منافذ FTP الشائعة على " + host + "...")
        Thread {
            val candidates = listOf(2121, 21, 2122, 2123, 5000, 1337)
            val found = candidates.firstOrNull { hasFtpService(host, it) }
            if (found != null) {
                runOnUiThread {
                    portInput.setText(found.toString())
                    saveAll()
                    setConnectionStatus("تم العثور على خدمة FTP على المنفذ " + found, true)
                }
            } else {
                setConnectionStatus("لم يُعثر على FTP في المنافذ الشائعة. أدخل المنفذ يدوياً وتأكد من تشغيل الخادم.", false)
            }
        }.start()
    }

    private fun measureFtpResponse() {
        saveAll()
        setConnectionStatus("جارٍ قياس زمن استجابة خادم FTP...")
        Thread {
            try {
                val started = System.nanoTime()
                ftp { f ->
                    val reply = f.send("PWD")
                    if (!reply.startsWith("2")) throw Exception(reply)
                }
                val elapsedMs = (System.nanoTime() - started) / 1_000_000.0
                setConnectionStatus("الخادم يستجيب • زمن الاتصال وأمر PWD: " +
                    String.format(Locale.US, "%.0f ms", elapsedMs), true)
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setConnectionStatus("فشل قياس الاستجابة: " + (e.message ?: "خطأ اتصال"), false)
            }
        }.start()
    }

    private fun makeFolder(name: String) {
        val safeName = try { safeRemoteName(name) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus(e.message ?: "اسم غير صالح"); return }
        Thread {
            try {
                ftp { f ->
                    val dest = currentPath.trimEnd('/') + "/" + safeName
                    val r = f.send("MKD " + dest)
                    setStatus(if (r.startsWith("2")) "تم إنشاء المجلد: " + name else "فشل: " + r)
                }
                remoteDirectoryCache.remove(currentPath)
                showFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setStatus("فشل إنشاء المجلد: " + e.message)
            }
        }.start()
    }

    private fun deleteRemote(name: String) {
        val safeName = try { safeRemoteName(name) } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e); setStatus(e.message ?: "اسم غير صالح"); return }
        Thread {
            try {
                ftp { f ->
                    val dest = currentPath.trimEnd('/') + "/" + safeName
                    var r = f.send("DELE " + dest)
                    if (!r.startsWith("2")) r = f.send("RMD " + dest)
                    setStatus(if (r.startsWith("2")) "تم الحذف: " + name else "فشل الحذف: " + r)
                }
                remoteDirectoryCache.remove(currentPath)
                showFiles()
            } catch (e: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", e);
                setStatus("فشل الحذف: " + e.message)
            }
        }.start()
    }
    override fun onResume() {
        super.onResume()
        AppUpdateManager.installPending(this)
        // File listings refresh only through the explicit «تحديث الملفات» action.
        // Preserve the application list and scroll position when returning from another activity.
        discoveryHandler.removeCallbacks(periodicDiscovery)
    }

    override fun onPause() {
        discoveryHandler.removeCallbacks(periodicDiscovery)
        super.onPause()
    }

    override fun onDestroy() {
        discoveryHandler.removeCallbacks(periodicDiscovery)
        liveSpeedHandler.removeCallbacks(liveSpeedTicker)
        appSizeRefreshHandler.removeCallbacks(appSizeRefreshRunnable)
        try { unregisterReceiver(transferCommandReceiver) } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        // Release image and metadata workers when the screen is destroyed.
        try { ps4CoverExecutor.shutdownNow() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        try { appSizeExecutor.shutdownNow() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        try { gameCoverExecutor.shutdownNow() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        if (!queueRunning && !phoneCopyRunning && directInstallServer == null) {
            try { stopTransferKeepAlive() } catch (caughtError: Exception) { ErrorLogManager.record(this@MainActivity, "handled-catch", caughtError);}
        }
        super.onDestroy()
    }

}
