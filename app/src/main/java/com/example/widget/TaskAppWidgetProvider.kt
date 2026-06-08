package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.AppDatabase
import com.example.data.ActivityLog
import com.example.receiver.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // Query tasks from database and update views
        val scope = CoroutineScope(Dispatchers.IO)
        scope.launch {
            val db = AppDatabase.getDatabase(context)
            val dao = db.taskDao
            val tasks = dao.getAllTasksSync()

            val pending = tasks.filter { it.status == "PENDING" }.sortedBy {
                when (it.priority) {
                    "HIGH" -> 0
                    "MEDIUM" -> 1
                    else -> 2
                }
            }
            val completedCount = tasks.count { it.status == "COMPLETED" }
            val totalCount = tasks.size
            val progressPercent = if (totalCount > 0) (completedCount * 100) / totalCount else 0

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_task)

                // Update progress text
                views.setTextViewText(R.id.widget_progress_text, "Progreso: $progressPercent%")

                if (pending.isEmpty()) {
                    // Row 1 showing "No tasks"
                    views.setTextViewText(R.id.widget_task1_title, "¡Sin pendientes!")
                    views.setViewVisibility(R.id.widget_task1_complete, View.GONE)
                    views.setViewVisibility(R.id.widget_task2_layout, View.GONE)
                } else {
                    // Display task 1
                    val task1 = pending[0]
                    views.setTextViewText(R.id.widget_task1_title, task1.title)
                    views.setViewVisibility(R.id.widget_task1_complete, View.VISIBLE)

                    // Intent for Task 1 Complete
                    val intent1 = Intent(context, TaskAppWidgetProvider::class.java).apply {
                        action = "ACTION_WIDGET_COMPLETE"
                        putExtra("EXTRA_TASK_ID", task1.id)
                    }
                    val pendingIntent1 = PendingIntent.getBroadcast(
                        context,
                        task1.id.toInt() * 100 + 1,
                        intent1,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_task1_complete, pendingIntent1)

                    if (pending.size > 1) {
                        // Display task 2
                        val task2 = pending[1]
                        views.setViewVisibility(R.id.widget_task2_layout, View.VISIBLE)
                        views.setTextViewText(R.id.widget_task2_title, task2.title)
                        views.setViewVisibility(R.id.widget_task2_complete, View.VISIBLE)

                        // Intent for Task 2 Complete
                        val intent2 = Intent(context, TaskAppWidgetProvider::class.java).apply {
                            action = "ACTION_WIDGET_COMPLETE"
                            putExtra("EXTRA_TASK_ID", task2.id)
                        }
                        val pendingIntent2 = PendingIntent.getBroadcast(
                            context,
                            task2.id.toInt() * 100 + 2,
                            intent2,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_task2_complete, pendingIntent2)
                    } else {
                        views.setViewVisibility(R.id.widget_task2_layout, View.GONE)
                    }
                }

                // Update Widget itself
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "ACTION_WIDGET_COMPLETE") {
            val taskId = intent.getLongExtra("EXTRA_TASK_ID", -1L)
            if (taskId == -1L) return

            val scope = CoroutineScope(Dispatchers.IO)
            scope.launch {
                val db = AppDatabase.getDatabase(context)
                val dao = db.taskDao
                val task = dao.getTaskById(taskId)
                if (task != null && task.status != "COMPLETED") {
                    val updatedTask = task.copy(
                        status = "COMPLETED",
                        completedAt = System.currentTimeMillis()
                    )
                    dao.updateTask(updatedTask)

                    // Cancel its alarm
                    ReminderScheduler.cancelReminder(context, task)

                    // Write activity log log
                    dao.insertLog(ActivityLog(
                        timestamp = System.currentTimeMillis(),
                        taskTitle = task.title,
                        action = "COMPLETED",
                        details = "Completado desde el Widget de Pantalla de Inicio."
                    ))

                    // Re-update all widgets to show next tasks and correct progress!
                    updateAllWidgets(context)
                }
            }
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val intent = Intent(context, TaskAppWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            }
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, TaskAppWidgetProvider::class.java))
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            context.sendBroadcast(intent)
        }
    }
}
