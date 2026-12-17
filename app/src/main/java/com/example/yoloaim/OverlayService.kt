package com.example.yoloaim

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import java.util.concurrent.atomic.AtomicBoolean

class OverlayService : Service() {

    companion object {
        const val ACTION_START = "com.example.yoloaim.START_CAPTURE"
        const val ACTION_STOP = "com.example.yoloaim.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val ACTION_STATUS = "com.example.yoloaim.STATUS_CHANGED"
        const val EXTRA_IS_RUNNING = "is_running"
        const val STATUS_PREFS = "yoloaim_status"
        const val PREF_IS_RUNNING = "is_running"
        private const val CHANNEL_ID = "yoloaim_capture"
        private const val NOTIFICATION_ID = 71
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var overlayView: OverlayView? = null
    private var windowManager: WindowManager? = null
    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null
    private val running = AtomicBoolean(false)
    private val starting = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)
    private val detector by lazy { YoloDetector(this) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopCapture()
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val resultData = getResultData(intent)
                if (resultData == null || resultCode == 0) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                // Ignore duplicate START intents while capture is already active/starting.
                if (running.get() || !starting.compareAndSet(false, true)) {
                    return START_NOT_STICKY
                }
                try {
                    startForeground(NOTIFICATION_ID, buildNotification())
                    startCapture(resultCode, resultData)
                } catch (_: Exception) {
                    stopCapture()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun getResultData(intent: Intent): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun startCapture(resultCode: Int, resultData: Intent) {
        try {
            if (stopping.get() || running.get()) return
            if (Build.VERSION.SDK_INT >= 23 &&
                !android.provider.Settings.canDrawOverlays(this)
            ) {
                stopCapture()
                return
            }

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            val display = (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)

            val width = metrics.widthPixels.coerceAtLeast(1)
            val height = metrics.heightPixels.coerceAtLeast(1)
            val density = metrics.densityDpi

            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            overlayView = OverlayView(this)
            val overlayParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
            windowManager?.addView(overlayView, overlayParams)

            workerThread = HandlerThread("YoloAimCapture").also { it.start() }
            workerHandler = Handler(workerThread!!.looper)

            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader?.setOnImageAvailableListener({ reader ->
                if (!running.get()) {
                    try { reader.acquireLatestImage()?.close() } catch (_: Exception) {}
                    return@setOnImageAvailableListener
                }

                val image = try {
                    reader.acquireLatestImage()
                } catch (_: Exception) {
                    null
                } ?: return@setOnImageAvailableListener

                try {
                    // Detection remains safely disabled until the native NCNN runtime is added.
                    val detections = detector.detect(image)
                    overlayView?.post { overlayView?.setDetections(detections) }
                } catch (_: Exception) {
                    overlayView?.post { overlayView?.setDetections(emptyList()) }
                } finally {
                    image.close()
                }
            }, workerHandler)

            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            val activeProjection = projection
            if (activeProjection == null) {
                stopCapture()
                return
            }

            activeProjection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopCapture()
                }
            }, workerHandler)

            virtualDisplay = activeProjection.createVirtualDisplay(
                "YoloAimDisplay",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                workerHandler
            )

            running.set(virtualDisplay != null)
            publishRunningStatus(running.get())
            if (!running.get()) stopCapture()
        } catch (_: SecurityException) {
            stopCapture()
        } catch (_: Exception) {
            stopCapture()
        } finally {
            starting.set(false)
        }
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "YoloAim screen capture",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setContentTitle("YoloAim")
            .setContentText("التقاط الشاشة يعمل")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }

    private fun publishRunningStatus(active: Boolean) {
        getSharedPreferences(STATUS_PREFS, MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_IS_RUNNING, active)
            .apply()
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_IS_RUNNING, active))
    }

    private fun stopCapture() {
        // MediaProjection.onStop(), ACTION_STOP and onDestroy can all arrive.
        // Make cleanup idempotent so they cannot recursively tear down resources.
        if (!stopping.compareAndSet(false, true)) return

        running.set(false)
        publishRunningStatus(false)
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { imageReader?.setOnImageAvailableListener(null, null) } catch (_: Exception) {}
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null

        val oldProjection = projection
        projection = null
        try { oldProjection?.stop() } catch (_: Exception) {}

        try {
            overlayView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {}
        overlayView = null
        try { workerThread?.quitSafely() } catch (_: Exception) {}
        workerThread = null
        workerHandler = null

        // Use the boolean overload for compatibility with older Android versions.
        try { stopForeground(true) } catch (_: Exception) {}
        stopSelf()
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }
}
