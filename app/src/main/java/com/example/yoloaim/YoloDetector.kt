package com.example.yoloaim

import android.content.Context
import android.media.Image

/**
 * Safe placeholder detector.
 *
 * Put compatible yolov8n.param and yolov8n.bin files in app/src/main/assets/
 * and add a locally-built NCNN Android JNI bridge under jniLibs before enabling
 * inference. This project intentionally has no JitPack NCNN dependency.
 *
 * NCNN model exports are not ABI-independent: the native .so must be built for
 * the Android ABIs you ship (for example arm64-v8a and armeabi-v7a).
 */
class YoloDetector(private val context: Context) {

    data class Detection(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val headX: Float,
        val headY: Float
    )

    init {
        // Missing assets/native library must never prevent app startup.
        try {
            context.assets.open("yolov8n.param").use { /* availability check only */ }
            context.assets.open("yolov8n.bin").use { /* availability check only */ }
        } catch (_: Exception) {
            // Model files are optional in this starter project.
        }
    }

    fun detect(image: Image): List<Detection> {
        // TODO(NCNN): convert Image planes to the model input tensor, run inference,
        // decode YOLOv8 outputs, apply NMS, and map boxes to screen coordinates.
        // Return empty when model/native runtime is absent or inference fails.
        return emptyList()
    }

    companion object {
        /**
         * Returns the upper-center point (a simple head-region anchor) of a box.
         * Replace the vertical fraction with a pose/head detector for better accuracy.
         */
        fun headAnchor(left: Float, top: Float, right: Float, bottom: Float): Pair<Float, Float> {
            val x = (left + right) / 2f
            val y = top + (bottom - top) * 0.12f
            return x to y
        }
    }
}
