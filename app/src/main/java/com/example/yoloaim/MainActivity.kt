package com.example.yoloaim

import android.app.Activity
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val screenCaptureRequest = 4102
    private var captureRequestInProgress = false
    private lateinit var statusText: TextView

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == OverlayService.ACTION_STATUS) {
                val active = intent.getBooleanExtra(OverlayService.EXTRA_IS_RUNNING, false)
                showStatus(active)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
        }

        val title = TextView(this).apply {
            text = "YoloAim"
            textSize = 26f
            setPadding(0, 0, 0, 24)
        }
        layout.addView(title)

        statusText = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            setPadding(20, 18, 20, 18)
        }
        layout.addView(statusText, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 24 })
        showStatus(readRunningStatus())

        val overlayButton = Button(this).apply {
            text = "تفعيل Floating Windows"
            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    toast("صلاحية النوافذ العائمة مفعّلة بالفعل")
                } else {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
            }
        }
        layout.addView(overlayButton)

        val captureButton = Button(this).apply {
            text = "بدء التقاط الشاشة"
            setOnClickListener { requestScreenCapture() }
        }
        layout.addView(captureButton)

        val stopButton = Button(this).apply {
            text = "إيقاف الخدمة"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                showStatus(false)
                toast("تم طلب إيقاف الخدمة")
            }
        }
        layout.addView(stopButton)

        setContentView(layout)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(OverlayService.ACTION_STATUS)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(statusReceiver, filter)
        }
        showStatus(readRunningStatus())
    }

    override fun onResume() {
        super.onResume()
        // Refresh after returning from Android's overlay-permission settings screen.
        if (::statusText.isInitialized) showStatus(readRunningStatus())
    }

    override fun onStop() {
        try { unregisterReceiver(statusReceiver) } catch (_: Exception) {}
        super.onStop()
    }

    private fun readRunningStatus(): Boolean =
        getSharedPreferences(OverlayService.STATUS_PREFS, MODE_PRIVATE)
            .getBoolean(OverlayService.PREF_IS_RUNNING, false)

    private fun showStatus(active: Boolean) {
        if (!::statusText.isInitialized) return
        statusText.text = if (active) "● التطبيق يعمل" else "● التطبيق غير شغال"
        val color = if (active) Color.rgb(35, 155, 75) else Color.rgb(190, 45, 45)
        statusText.background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = 18f
        }
    }

    private fun requestScreenCapture() {
        // Avoid launching multiple MediaProjection consent dialogs from rapid taps.
        if (captureRequestInProgress) {
            toast("طلب التقاط الشاشة قيد التنفيذ بالفعل")
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            toast("فعّل صلاحية النوافذ العائمة أولاً")
            return
        }
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureRequestInProgress = true
        try {
            startActivityForResult(manager.createScreenCaptureIntent(), screenCaptureRequest)
        } catch (e: Exception) {
            captureRequestInProgress = false
            toast("تعذر فتح إذن التقاط الشاشة: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    @Deprecated("Deprecated by Android; retained for compatibility with minSdk 26.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != screenCaptureRequest) return
        captureRequestInProgress = false

        if (resultCode != RESULT_OK || data == null) {
            toast("لم يتم منح إذن التقاط الشاشة")
            return
        }

        val serviceIntent = Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_START
            putExtra(OverlayService.EXTRA_RESULT_CODE, resultCode)
            putExtra(OverlayService.EXTRA_RESULT_DATA, data)
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            toast("بدأت خدمة التقاط الشاشة")
        } catch (e: Exception) {
            toast("تعذر بدء الخدمة: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
