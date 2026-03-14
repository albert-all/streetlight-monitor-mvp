package com.example.streetlightmonitor

import kotlin.math.exp

class LogisticRegressionClassifier(
    private val w: Weights = Weights.default()
) {
    data class Weights(
        val bias: Double,
        val wMean: Double,
        val wMax: Double,
        val wContrast: Double,
        val wSharp: Double
    ) {
        companion object {
            // ✅ Заглушка для MVP. Потом заменим на обученные веса.
            fun default() = Weights(
                bias = 3.0,
                wMean = -8.0,
                wMax = -4.0,
                wContrast = -1.5,
                wSharp = -1.0
            )
        }
    }

    fun predictProbability(features: ImageFeatures): Double {
        val z =
            w.bias +
                    w.wMean * features.mean +
                    w.wMax * features.max +
                    w.wContrast * features.contrast +
                    w.wSharp * features.sharpness

        return sigmoid(z)
    }

    private fun sigmoid(x: Double): Double = 1.0 / (1.0 + exp(-x))
}