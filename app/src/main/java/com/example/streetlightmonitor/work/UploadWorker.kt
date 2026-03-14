package com.example.streetlightmonitor.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.streetlightmonitor.data.EventRepository
import com.example.streetlightmonitor.network.ApiClient
import com.example.streetlightmonitor.network.EventUploadDto

class UploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = EventRepository(applicationContext)
        val unsent = repo.getUnsent()

        if (unsent.isEmpty()) {
            Log.d(TAG, "Нет неотправленных событий")
            return Result.success()
        }

        val payload = unsent.map {
            EventUploadDto(
                createdAtMs = it.createdAtMs,
                lat = it.latitude,
                lon = it.longitude,
                probability = it.probability,
                frameId = it.frameId
            )
        }

        return try {
            Log.d(TAG, "Отправляю событий: ${payload.size}")
            val resp = ApiClient.api.uploadEvents(payload)
            Log.d(TAG, "Сервер сохранил: ${resp.stored}")

            // ✅ помечаем отправленными
            repo.markSent(unsent.map { it.id })

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка отправки: ${e.message}", e)
            // ✅ WorkManager сам повторит позже
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "UploadWorker"
    }
}