package com.example.streetlightmonitor

import androidx.camera.core.ImageProxy
import kotlin.math.sqrt
import kotlin.math.abs

data class ImageFeatures(
    val mean: Double,
    val max: Double,
    val contrast: Double,
    val sharpness: Double
)

object FeatureExtractor {

    fun extractFrom(image: ImageProxy): ImageFeatures? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer

        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        if (pixelStride <= 0) return null
        val n = width * height
        if (n <= 0) return null

        var sum = 0.0
        var sumSq = 0.0
        var maxV = 0

        var sharpSum = 0.0
        var sharpCount = 0

        fun yAt(x: Int, y: Int): Int {
            val idx = y * rowStride + x * pixelStride
            return buffer.get(idx).toInt() and 0xFF
        }

        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = yAt(x, y)
                sum += v
                sumSq += v.toDouble() * v.toDouble()
                if (v > maxV) maxV = v

                if (x < width - 1) {
                    val vr = yAt(x + 1, y)
                    sharpSum += abs(v - vr).toDouble()
                    sharpCount++
                }
            }
        }

        val mean = sum / n
        val variance = (sumSq / n) - (mean * mean)
        val std = sqrt(if (variance < 0) 0.0 else variance)

        val meanN = (mean / 255.0).coerceIn(0.0, 1.0)
        val maxN = (maxV / 255.0).coerceIn(0.0, 1.0)
        val contrastN = (std / 255.0).coerceIn(0.0, 1.0)
        val sharpN = if (sharpCount > 0) ((sharpSum / sharpCount) / 255.0).coerceIn(0.0, 1.0) else 0.0

        return ImageFeatures(meanN, maxN, contrastN, sharpN)
    }
}