package com.example.data

import kotlinx.coroutines.flow.Flow

class TaskRepository(private val taskDao: TaskDao) {
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()
    val allLogs: Flow<List<ActivityLog>> = taskDao.getAllLogs()

    suspend fun getTaskById(id: Long): Task? = taskDao.getTaskById(id)

    suspend fun insertTask(task: Task): Long {
        val id = taskDao.insertTask(task)
        taskDao.insertLog(ActivityLog(
            timestamp = System.currentTimeMillis(),
            taskTitle = task.title,
            action = "CREATED",
            details = "Tarea creada con prioridad ${task.priority} e insistencia ${task.insistence}."
        ))
        return id
    }

    suspend fun updateTask(task: Task, previousStatus: String? = null) {
        taskDao.updateTask(task)
        if (previousStatus != null && previousStatus != task.status) {
            val action = if (task.status == "COMPLETED") "COMPLETED" else "REOPENED"
            val details = if (action == "COMPLETED") {
                val completionTimeText = formatTimeDiff(System.currentTimeMillis() - task.createdAt)
                "Tarea completada. Tomó: $completionTimeText"
            } else {
                "Tarea reabierta a PENDIENTE."
            }
            taskDao.insertLog(ActivityLog(
                timestamp = System.currentTimeMillis(),
                taskTitle = task.title,
                action = action,
                details = details
            ))
        }
    }

    private fun formatTimeDiff(diffMillis: Long): String {
        val diffMinutes = diffMillis / (1000 * 60)
        return if (diffMinutes < 60) {
            "$diffMinutes min"
        } else {
            val diffHours = diffMinutes / 60
            val remainingMinutes = diffMinutes % 60
            "$diffHours h $remainingMinutes m"
        }
    }

    suspend fun postponeTask(task: Task, offsetMinutes: Long) {
        val updatedPostpones = task.postponedCount + 1
        val updatedDueDate = System.currentTimeMillis() + (offsetMinutes * 60 * 1000)
        val updatedTask = task.copy(
            postponedCount = updatedPostpones,
            dueDate = updatedDueDate
        )
        taskDao.updateTask(updatedTask)
        taskDao.insertLog(ActivityLog(
            timestamp = System.currentTimeMillis(),
            taskTitle = task.title,
            action = "POSTPONED",
            details = "Tarea pospuesta $offsetMinutes min (Pospuesta $updatedPostpones veces)."
        ))
    }

    suspend fun incrementIgnored(task: Task) {
        val updatedTask = task.copy(ignoredCount = task.ignoredCount + 1)
        taskDao.updateTask(updatedTask)
        taskDao.insertLog(ActivityLog(
            timestamp = System.currentTimeMillis(),
            taskTitle = task.title,
            action = "IGNORED_REMINDER",
            details = "Recordatorio ignorado. Insistencia: ${task.insistence}."
        ))
    }

    suspend fun deleteTask(task: Task) {
        taskDao.deleteTask(task)
        taskDao.insertLog(ActivityLog(
            timestamp = System.currentTimeMillis(),
            taskTitle = task.title,
            action = "DELETED",
            details = "Tarea eliminada de forma permanente."
        ))
    }

    suspend fun clearAllData() {
        taskDao.clearAllTasks()
        taskDao.clearAllLogs()
    }

    suspend fun clearStatsOnly() {
        taskDao.clearAllLogs()
        // Reset counters for existing tasks to make it accurate
        val tasks = taskDao.getAllTasksSync()
        for (task in tasks) {
            taskDao.updateTask(task.copy(ignoredCount = 0, postponedCount = 0))
        }
    }

    fun getAllTasksSync(): List<Task> = taskDao.getAllTasksSync()
    fun getAllLogsSync(): List<ActivityLog> = taskDao.getAllLogsSync()
}
