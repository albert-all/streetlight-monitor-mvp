package com.example.streetlightmonitor.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {

    @Insert
    suspend fun insert(event: EventEntity)

    @Query("SELECT COUNT(*) FROM events")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM events WHERE sent = 0")
    fun observeUnsentCount(): Flow<Int>

    @Query("SELECT * FROM events WHERE sent = 0 ORDER BY createdAtMs ASC")
    suspend fun getUnsent(): List<EventEntity>

    @Query("UPDATE events SET sent = 1 WHERE id IN (:ids)")
    suspend fun markSent(ids: List<Long>)

    @Query("DELETE FROM events")
    suspend fun clearAll()
}