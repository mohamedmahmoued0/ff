package com.example.yoloaim

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

class OverlayView(context: Context) : View(context) {

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF3030.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    @Volatile
    private var detections: List<YoloDetector.Detection> = emptyList()

    fun setDetections(items: List<YoloDetector.Detection>) {
        detections = items
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        detections.forEach { detection ->
            canvas.drawRect(
                detection.left,
                detection.top,
                detection.right,
                detection.bottom,
                boxPaint
            )
            // The detector also provides the upper-center head-region point.
            canvas.drawCircle(detection.headX, detection.headY, 5f, boxPaint)
        }
    }
}
