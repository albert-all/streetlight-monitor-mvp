package com.example.streetlightmonitor

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class LocationTracker(context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission") // разрешение проверяем ДО вызова startRoute()
    fun locationUpdates(): Flow<Location> = callbackFlow {

        // ✅ 1) Сразу пробуем отдать последнюю известную локацию (обычно появляется мгновенно)
        client.lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null) trySend(loc)
            }

        // ✅ 2) Затем подписываемся на обновления
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val last = result.lastLocation ?: return
                trySend(last)
            }
        }

        client.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper())

        awaitClose {
            client.removeLocationUpdates(callback)
        }
    }
}