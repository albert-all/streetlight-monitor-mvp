package com.example.streetlightmonitor

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

class CameraFrameAnalyzer(
    private val classifier: LogisticRegressionClassifier = LogisticRegressionClassifier(),
    private val minIntervalMs: Long = 1000L,
    private val onResult: (frameId: Long, features: ImageFeatures, probability: Double) -> Unit
) : ImageAnalysis.Analyzer {

    private var lastAnalyzeAtMs: Long = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastAnalyzeAtMs < minIntervalMs) return
            lastAnalyzeAtMs = now

            val features = FeatureExtractor.extractFrom(image) ?: return
            val p = classifier.predictProbability(features)

            val frameId = image.imageInfo.timestamp
            onResult(frameId, features, p)
        } finally {
            image.close()
        }
    }
}