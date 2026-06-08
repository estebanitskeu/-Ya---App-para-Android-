package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val createdAt: Long,
    val dueDate: Long? = null,
    val priority: String = "MEDIUM", // "LOW", "MEDIUM", "HIGH"
    val status: String = "PENDING", // "PENDING", "COMPLETED"
    val insistence: String = "NORMAL", // "SUAVE", "NORMAL", "INTENSO", "NUCLEAR"
    val ignoredCount: Int = 0,
    val postponedCount: Int = 0,
    val completedAt: Long? = null
)
