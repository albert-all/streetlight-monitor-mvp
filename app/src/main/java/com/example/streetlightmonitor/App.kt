package com.example.streetlightmonitor

import android.app.Application
import org.maplibre.android.MapLibre

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // ✅ обязательно до первого показа карты
        MapLibre.getInstance(this)
    }
}