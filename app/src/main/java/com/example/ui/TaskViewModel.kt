package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.receiver.ReminderScheduler
import com.example.widget.TaskAppWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class TaskViewModel(
    private val app: Application,
    private val taskRepository: TaskRepository,
    private val settingsRepository: SettingsRepository
) : AndroidViewModel(app) {

    // Inputs for searching/filtering
    val searchQuery = MutableStateFlow("")
    val filterPriority = MutableStateFlow<String?>(null) // null, "LOW", "MEDIUM", "HIGH"
    val filterStatus = MutableStateFlow<String?>("PENDING") // null, "PENDING", "COMPLETED"
    val sortBy = MutableStateFlow("DATE_DESC") // "DATE_DESC", "DATE_ASC", "DUE_DATE", "PRIORITY", "INSISTENCE"

    // Raw streams from DB
    val allTasks: StateFlow<List<Task>> = taskRepository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLogs: StateFlow<List<ActivityLog>> = taskRepository.allLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Combines raw tasks with searching, filtering, and sorting parameters reactively
    val filteredTasks: StateFlow<List<Task>> = combine(
        allTasks,
        searchQuery,
        filterPriority,
        filterStatus,
        sortBy
    ) { tasks, query, priority, status, sort ->
        var list = tasks

        // Search text filter
        if (query.isNotEmpty()) {
            list = list.filter {
                it.title.contains(query, ignoreCase = true) ||
                        it.description.contains(query, ignoreCase = true)
            }
        }

        // Priority filter
        if (priority != null) {
            list = list.filter { it.priority == priority }
        }

        // Status filter
        if (status != null) {
            list = list.filter { it.status == status }
        }

        // Sort items
        when (sort) {
            "DATE_DESC" -> list.sortedByDescending { it.createdAt }
            "DATE_ASC" -> list.sortedBy { it.createdAt }
            "DUE_DATE" -> list.sortedWith(compareBy({ it.dueDate ?: Long.MAX_VALUE }, { -it.createdAt }))
            "PRIORITY" -> list.sortedBy {
                when (it.priority) {
                    "HIGH" -> 0
                    "MEDIUM" -> 1
                    else -> 2
                }
            }
            "INSISTENCE" -> list.sortedBy {
                when (it.insistence) {
                    "NUCLEAR" -> 0
                    "INTENSO" -> 1
                    "NORMAL" -> 2
                    else -> 3
                }
            }
            else -> list.sortedByDescending { it.createdAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Read settings
    val themeDark = settingsRepository.themeDark
    val notificationsEnabled = settingsRepository.notificationsEnabled
    val vibrationEnabled = settingsRepository.vibrationEnabled
    val soundEnabled = settingsRepository.soundEnabled
    val frequencyPreset = settingsRepository.frequencyPreset

    // Task operations
    fun createTask(
        title: String,
        description: String,
        priority: String,
        insistence: String,
        dueDate: Long?
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val task = Task(
                title = title.substringBefore("\n").trim(),
                description = description.trim(),
                createdAt = System.currentTimeMillis(),
                dueDate = dueDate,
                priority = priority,
                status = "PENDING",
                insistence = insistence
            )
            val id = taskRepository.insertTask(task)
            val savedTask = taskRepository.getTaskById(id)
            if (savedTask != null) {
                ReminderScheduler.scheduleNextReminder(app, savedTask)
            }
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            taskRepository.updateTask(task)
            ReminderScheduler.cancelReminder(app, task)
            if (task.status == "PENDING") {
                ReminderScheduler.scheduleNextReminder(app, task)
            }
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            taskRepository.deleteTask(task)
            ReminderScheduler.cancelReminder(app, task)
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
    }

    fun toggleTaskComplete(task: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            val newStatus = if (task.status == "COMPLETED") "PENDING" else "COMPLETED"
            val updated = task.copy(
                status = newStatus,
                completedAt = if (newStatus == "COMPLETED") System.currentTimeMillis() else null
            )
            taskRepository.updateTask(updated, previousStatus = task.status)
            
            if (newStatus == "COMPLETED") {
                ReminderScheduler.cancelReminder(app, task)
            } else {
                ReminderScheduler.scheduleNextReminder(app, updated)
            }
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
    }

    fun postponeTask(task: Task, offsetMinutes: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            taskRepository.postponeTask(task, offsetMinutes)
            // Retrieve updated task to schedule with new due date
            val updated = taskRepository.getTaskById(task.id) ?: return@launch
            ReminderScheduler.scheduleNextReminder(app, updated)
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
    }

    // Config controls
    fun setThemeDark(value: Boolean) = settingsRepository.setThemeDark(value)
    fun setNotificationsEnabled(value: Boolean) = settingsRepository.setNotificationsEnabled(value)
    fun setVibrationEnabled(value: Boolean) = settingsRepository.setVibrationEnabled(value)
    fun setSoundEnabled(value: Boolean) = settingsRepository.setSoundEnabled(value)
    fun setFrequencyPreset(value: String) = settingsRepository.setFrequencyPreset(value)

    fun clearAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            allTasks.value.forEach { ReminderScheduler.cancelReminder(app, it) }
            taskRepository.clearAllData()
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
    }

    fun clearStatsOnly() {
        viewModelScope.launch(Dispatchers.IO) {
            taskRepository.clearStatsOnly()
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
    }

    // Share & restore logic
    fun exportBackup(): String {
        val tasks = taskRepository.getAllTasksSync()
        val logs = taskRepository.getAllLogsSync()
        val backupStr = BackupHelper.exportToDataString(tasks, logs)
        
        // Copy to clipboard
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("¿Ya? Copia Seguridad", backupStr)
        clipboard.setPrimaryClip(clip)

        // Trigger Share intent
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Copia de Seguridad - ¿Ya?")
            putExtra(Intent.EXTRA_TEXT, backupStr)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        app.startActivity(Intent.createChooser(intent, "Compartir Copia de Seguridad").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        })

        return backupStr
    }

    fun importBackup(jsonString: String): Boolean {
        val imported = BackupHelper.importFromDataString(jsonString) ?: return false
        viewModelScope.launch(Dispatchers.IO) {
            // Cancel current alarms
            allTasks.value.forEach { ReminderScheduler.cancelReminder(app, it) }
            taskRepository.clearAllData()
            
            // Insert imported tasks and schedule reminders if pending
            val tasks = imported.first
            val logs = imported.second
            val db = AppDatabase.getDatabase(app)
            
            for (t in tasks) {
                val newId = db.taskDao.insertTask(t)
                if (t.status == "PENDING") {
                    val saved = db.taskDao.getTaskById(newId)
                    if (saved != null) {
                        ReminderScheduler.scheduleNextReminder(app, saved)
                    }
                }
            }

            for (log in logs) {
                db.taskDao.insertLog(log)
            }

            // Update Widgets
            TaskAppWidgetProvider.updateAllWidgets(app)
        }
        return true
    }

    // Dynamic stats computations (expose state fields or invoke helper functions sync)
    fun computeStats(tasks: List<Task>, logs: List<ActivityLog>): TaskStats {
        val completed = tasks.count { it.status == "COMPLETED" }
        val pending = tasks.count { it.status == "PENDING" }

        val completedTasks = tasks.filter { it.status == "COMPLETED" && it.completedAt != null }
        val avgCompletionMillis = if (completedTasks.isNotEmpty()) {
            completedTasks.map { it.completedAt!! - it.createdAt }.average().toLong()
        } else {
            0L
        }

        val totalIgnored = tasks.sumOf { it.ignoredCount }
        val totalPostponed = tasks.sumOf { it.postponedCount }

        val highlyIgnoredTask = tasks.filter { it.ignoredCount > 0 }.maxByOrNull { it.ignoredCount }?.title ?: "Ninguna"

        // Streak computation
        val streak = calculateProductivityStreak(completedTasks)

        // Activity over time
        val dailyCompletion = calculateCompletionsByDay(completedTasks, 7)
        val weeklyCompletion = calculateCompletionsByWeek(completedTasks, 4)
        val monthlyCompletion = calculateCompletionsByMonth(completedTasks, 6)

        return TaskStats(
            completedCount = completed,
            pendingCount = pending,
            averageCompletionMillis = avgCompletionMillis,
            totalIgnored = totalIgnored,
            totalPostponed = totalPostponed,
            highlyIgnoredTask = highlyIgnoredTask,
            productivityStreak = streak,
            dailyCompletionCounts = dailyCompletion,
            weeklyCompletionCounts = weeklyCompletion,
            monthlyCompletionCounts = monthlyCompletion
        )
    }

    private fun calculateProductivityStreak(completedTasks: List<Task>): Int {
        if (completedTasks.isEmpty()) return 0
        
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val completedDatesSet = completedTasks.map {
            sdf.format(Date(it.completedAt ?: 0L))
        }.toSet()

        val cal = Calendar.getInstance()
        var streak = 0
        
        // Count backwards starting from today
        while (true) {
            val dateStr = sdf.format(cal.time)
            if (completedDatesSet.contains(dateStr)) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                // If it's today and empty, check if we had yesterday. Otherwise break immediately.
                if (streak == 0) {
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                    val yesterdayStr = sdf.format(cal.time)
                    if (completedDatesSet.contains(yesterdayStr)) {
                        streak = 0
                        continue
                    }
                }
                break
            }
        }
        return streak
    }

    private fun calculateCompletionsByDay(completedTasks: List<Task>, daysCount: Int): List<Pair<String, Int>> {
        val sdf = SimpleDateFormat("EE", Locale.getDefault()) // Day name short abbreviation (Mo, Tu, ...)
        val fullFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        val countsMap = completedTasks.groupBy {
            fullFormat.format(Date(it.completedAt ?: 0L))
        }.mapValues { it.value.size }

        val result = mutableListOf<Pair<String, Int>>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(daysCount - 1))

        for (i in 0 until daysCount) {
            val fullKey = fullFormat.format(cal.time)
            val dispLabel = sdf.format(cal.time)
            val valCount = countsMap[fullKey] ?: 0
            result.add(Pair(dispLabel, valCount))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }

    private fun calculateCompletionsByWeek(completedTasks: List<Task>, weeksCount: Int): List<Pair<String, Int>> {
        val sdf = SimpleDateFormat("'Sem' w", Locale.getDefault()) // e.g., "Sem 24"
        val countsMap = completedTasks.groupBy {
            val c = Calendar.getInstance()
            c.timeInMillis = it.completedAt ?: 0L
            sdf.format(c.time)
        }.mapValues { it.value.size }

        val result = mutableListOf<Pair<String, Int>>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.WEEK_OF_YEAR, -(weeksCount - 1))

        for (i in 0 until weeksCount) {
            val weekKey = sdf.format(cal.time)
            val valCount = countsMap[weekKey] ?: 0
            result.add(Pair(weekKey, valCount))
            cal.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return result
    }

    private fun calculateCompletionsByMonth(completedTasks: List<Task>, monthsCount: Int): List<Pair<String, Int>> {
        val sdf = SimpleDateFormat("MMM", Locale.getDefault()) // e.g., "Jan", "Feb"
        val fullFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())

        val countsMap = completedTasks.groupBy {
            fullFormat.format(Date(it.completedAt ?: 0L))
        }.mapValues { it.value.size }

        val result = mutableListOf<Pair<String, Int>>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -(monthsCount - 1))

        for (i in 0 until monthsCount) {
            val key = fullFormat.format(cal.time)
            val label = sdf.format(cal.time)
            val valCount = countsMap[key] ?: 0
            result.add(Pair(label, valCount))
            cal.add(Calendar.MONTH, 1)
        }
        return result
    }
}

data class TaskStats(
    val completedCount: Int,
    val pendingCount: Int,
    val averageCompletionMillis: Long,
    val totalIgnored: Int,
    val totalPostponed: Int,
    val highlyIgnoredTask: String,
    val productivityStreak: Int,
    val dailyCompletionCounts: List<Pair<String, Int>>,
    val weeklyCompletionCounts: List<Pair<String, Int>>,
    val monthlyCompletionCounts: List<Pair<String, Int>>
)

// Provider Factory to properly instantiate the TaskViewModel with Context-based dependencies
class ViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TaskViewModel::class.java)) {
            val db = AppDatabase.getDatabase(context.applicationContext)
            val repo = TaskRepository(db.taskDao)
            val settings = SettingsRepository(context.applicationContext)
            @Suppress("UNCHECKED_CAST")
            return TaskViewModel(context.applicationContext as Application, repo, settings) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
