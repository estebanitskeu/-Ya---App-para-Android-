package com.example.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import com.example.data.ActivityLog
import com.example.widget.TaskAppWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra("EXTRA_TASK_ID", -1L)
        if (taskId == -1L) return

        val action = intent.action ?: return
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Dismiss the target notification
        notificationManager.cancel(taskId.toInt())

        val workScope = CoroutineScope(Dispatchers.IO)
        workScope.launch {
            val db = AppDatabase.getDatabase(context)
            val dao = db.taskDao
            val task = dao.getTaskById(taskId) ?: return@launch

            if (action == "ACTION_COMPLETE") {
                val updatedTask = task.copy(
                    status = "COMPLETED",
                    completedAt = System.currentTimeMillis()
                )
                dao.updateTask(updatedTask)

                val diffMillis = System.currentTimeMillis() - task.createdAt
                val diffMinutes = diffMillis / (1000 * 60)
                val durationText = if (diffMinutes < 60) {
                    "$diffMinutes min"
                } else {
                    "${diffMinutes / 60} h ${diffMinutes % 60} m"
                }

                dao.insertLog(ActivityLog(
                    timestamp = System.currentTimeMillis(),
                    taskTitle = task.title,
                    action = "COMPLETED",
                    details = "Completado desde la notificación. Demoró: $durationText."
                ))

                // Cancel scheduled alarms
                ReminderScheduler.cancelReminder(context, task)

                // Update Widgets
                TaskAppWidgetProvider.updateAllWidgets(context)

            } else if (action == "ACTION_POSTPONE") {
                val offsetMinutes = intent.getLongExtra("EXTRA_OFFSET_MINUTES", 15L)
                val updatedPostpones = task.postponedCount + 1
                val updatedDueDate = System.currentTimeMillis() + (offsetMinutes * 60 * 1000)
                
                val updatedTask = task.copy(
                    postponedCount = updatedPostpones,
                    dueDate = updatedDueDate
                )
                dao.updateTask(updatedTask)

                dao.insertLog(ActivityLog(
                    timestamp = System.currentTimeMillis(),
                    taskTitle = task.title,
                    action = "POSTPONED",
                    details = "Pospuesta $offsetMinutes min desde la notificación (Total pospuestas: $updatedPostpones veces)."
                ))

                // Re-schedule alarm matching the new delay date
                ReminderScheduler.scheduleNextReminder(context, updatedTask)

                // Update Widgets
                TaskAppWidgetProvider.updateAllWidgets(context)
            }
        }
    }
}
