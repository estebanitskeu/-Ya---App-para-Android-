package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object BackupHelper {
    fun exportToDataString(tasks: List<Task>, logs: List<ActivityLog>): String {
        val root = JSONObject()
        
        val tasksArray = JSONArray()
        for (task in tasks) {
            val jsonTask = JSONObject().apply {
                put("title", task.title)
                put("description", task.description)
                put("createdAt", task.createdAt)
                put("dueDate", task.dueDate ?: JSONObject.NULL)
                put("priority", task.priority)
                put("status", task.status)
                put("insistence", task.insistence)
                put("ignoredCount", task.ignoredCount)
                put("postponedCount", task.postponedCount)
                put("completedAt", task.completedAt ?: JSONObject.NULL)
            }
            tasksArray.put(jsonTask)
        }
        root.put("tasks", tasksArray)

        val logsArray = JSONArray()
        for (log in logs) {
            val jsonLog = JSONObject().apply {
                put("timestamp", log.timestamp)
                put("taskTitle", log.taskTitle)
                put("action", log.action)
                put("details", log.details)
            }
            logsArray.put(jsonLog)
        }
        root.put("logs", logsArray)

        return root.toString(2)
    }

    fun importFromDataString(jsonString: String): Pair<List<Task>, List<ActivityLog>>? {
        return try {
            val root = JSONObject(jsonString)
            
            val tasksList = mutableListOf<Task>()
            if (root.has("tasks")) {
                val tasksArray = root.getJSONArray("tasks")
                for (i in 0 until tasksArray.length()) {
                    val item = tasksArray.getJSONObject(i)
                    val dueDateValue = if (item.isNull("dueDate")) null else item.getLong("dueDate")
                    val completedAtValue = if (item.isNull("completedAt")) null else item.getLong("completedAt")
                    
                    val task = Task(
                        title = item.getString("title"),
                        description = item.optString("description", ""),
                        createdAt = item.getLong("createdAt"),
                        dueDate = dueDateValue,
                        priority = item.optString("priority", "MEDIUM"),
                        status = item.optString("status", "PENDING"),
                        insistence = item.optString("insistence", "NORMAL"),
                        ignoredCount = item.optInt("ignoredCount", 0),
                        postponedCount = item.optInt("postponedCount", 0),
                        completedAt = completedAtValue
                    )
                    tasksList.add(task)
                }
            }

            val logsList = mutableListOf<ActivityLog>()
            if (root.has("logs")) {
                val logsArray = root.getJSONArray("logs")
                for (i in 0 until logsArray.length()) {
                    val item = logsArray.getJSONObject(i)
                    val log = ActivityLog(
                        timestamp = item.getLong("timestamp"),
                        taskTitle = item.getString("taskTitle"),
                        action = item.getString("action"),
                        details = item.optString("details", "")
                    )
                    logsList.add(log)
                }
            }

            Pair(tasksList, logsList)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
