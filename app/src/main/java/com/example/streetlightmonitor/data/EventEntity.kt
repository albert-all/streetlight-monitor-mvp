package com.example.streetlightmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val createdAtMs: Long,
    val latitude: Double,
    val longitude: Double,
    val probability: Double,
    val frameId: Long,

    val sent: Boolean = false
)