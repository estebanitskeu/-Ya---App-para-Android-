package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "activity_logs")
data class ActivityLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val taskTitle: String,
    val action: String, // "CREATED", "COMPLETED", "POSTPONED", "IGNORED", "DELETED"
    val details: String
)
