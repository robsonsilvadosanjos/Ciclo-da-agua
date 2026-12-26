package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderLogDao {
    @Query("SELECT * FROM reminder_logs ORDER BY triggeredAtMillis DESC")
    fun observeAll(): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_logs ORDER BY triggeredAtMillis DESC")
    suspend fun getAllOnce(): List<ReminderLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ReminderLogEntity): Long

    @Query("UPDATE reminder_logs SET completed = :completed WHERE id = :id")
    suspend fun updateCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM reminder_logs")
    suspend fun deleteAll()
}
