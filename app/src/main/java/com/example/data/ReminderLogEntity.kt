package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminder_logs")
data class ReminderLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val slotId: String,
    val title: String,
    val message: String,
    val triggeredAtMillis: Long,
    val source: String,
    val completed: Boolean = false,
)
