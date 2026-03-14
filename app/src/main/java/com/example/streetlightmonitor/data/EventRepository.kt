package com.example.streetlightmonitor.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class EventRepository(context: Context) {

    private val dao = AppDatabase.get(context).eventDao()

    fun observeCount(): Flow<Int> = dao.observeCount()
    fun observeUnsentCount(): Flow<Int> = dao.observeUnsentCount()

    suspend fun addEvent(event: EventEntity) = dao.insert(event)
    suspend fun getUnsent(): List<EventEntity> = dao.getUnsent()
    suspend fun markSent(ids: List<Long>) = dao.markSent(ids)
    suspend fun clearAll() = dao.clearAll()
}