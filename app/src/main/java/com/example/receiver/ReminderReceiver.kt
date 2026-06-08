package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import android.os.VibrationEffect
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.ActivityLog
import com.example.data.SettingsRepository
import com.example.widget.TaskAppWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra("EXTRA_TASK_ID", -1L)
        if (taskId == -1L) return

        val workScope = CoroutineScope(Dispatchers.IO)
        workScope.launch {
            val db = AppDatabase.getDatabase(context)
            val dao = db.taskDao
            val task = dao.getTaskById(taskId) ?: return@launch

            if (task.status == "COMPLETED") {
                ReminderScheduler.cancelReminder(context, task)
                return@launch
            }

            // Increment ignored count
            val updatedTask = task.copy(ignoredCount = task.ignoredCount + 1)
            dao.updateTask(updatedTask)
            
            // Post log
            dao.insertLog(ActivityLog(
                timestamp = System.currentTimeMillis(),
                taskTitle = task.title,
                action = "IGNORED_REMINDER",
                details = "Recordatorio disparado. Insistencia: ${task.insistence}. Total ignorados: ${updatedTask.ignoredCount}."
            ))

            // Update Widgets
            TaskAppWidgetProvider.updateAllWidgets(context)

            // Re-schedule next recurring exact alarm!
            ReminderScheduler.scheduleNextReminder(context, updatedTask)

            // Read settings
            val settings = SettingsRepository(context)
            val notificationsEnabled = settings.notificationsEnabled.value
            val soundEnabled = settings.soundEnabled.value
            val vibrationEnabled = settings.vibrationEnabled.value

            if (!notificationsEnabled) return@launch

            val channelId = "ya_reminders_channel"
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channelExists = notificationManager.getNotificationChannel(channelId) != null
                if (!channelExists) {
                    val mChannel = NotificationChannel(
                        channelId,
                        "Recordatorios ¿Ya?",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Notificaciones insistentes de ¿Ya?"
                        enableVibration(true)
                    }
                    notificationManager.createNotificationChannel(mChannel)
                }
            }

            // Ring default sound
            if (soundEnabled) {
                try {
                    val alertType = if (task.insistence == "NUCLEAR" || task.insistence == "INTENSO") {
                        RingtoneManager.TYPE_ALARM
                    } else {
                        RingtoneManager.TYPE_NOTIFICATION
                    }
                    val alertUri = RingtoneManager.getDefaultUri(alertType) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val r = RingtoneManager.getRingtone(context, alertUri)
                    r.play()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            // Vibrate
            if (vibrationEnabled) {
                try {
                    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                        vibratorManager.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                    }

                    val duration = when (task.insistence) {
                        "NUCLEAR" -> 1600L
                        "INTENSO" -> 900L
                        "NORMAL" -> 500L
                        else -> 200L
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(duration)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            // Action intents
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                taskId.toInt() * 10,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val completeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = "ACTION_COMPLETE"
                putExtra("EXTRA_TASK_ID", taskId)
            }
            val completePendingIntent = PendingIntent.getBroadcast(
                context,
                taskId.toInt() * 10 + 1,
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val postponeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = "ACTION_POSTPONE"
                putExtra("EXTRA_TASK_ID", taskId)
                putExtra("EXTRA_OFFSET_MINUTES", 15L)
            }
            val postponePendingIntent = PendingIntent.getBroadcast(
                context,
                taskId.toInt() * 10 + 2,
                postponeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val colorHex = when (task.insistence) {
                "NUCLEAR" -> 0xFFD9534F.toInt()
                "INTENSO" -> 0xFFE07A5F.toInt()
                else -> 0xFFF4A261.toInt()
            }

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("¡¿YA?! - " + task.title)
                .setContentText(task.description.ifEmpty { "Combate la procrastinación. ¡Termina esto ya!" })
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setColor(colorHex)
                .setContentIntent(openPendingIntent)
                .setAutoCancel(true)
                .addAction(android.R.drawable.checkbox_on_background, "COMPLETADO", completePendingIntent)
                .addAction(android.R.drawable.ic_menu_recent_history, "Posponer 15 Min", postponePendingIntent)

            if (task.insistence == "NUCLEAR") {
                builder.setOngoing(true) // Pinned until action clicked
            }

            notificationManager.notify(taskId.toInt(), builder.build())
        }
    }
}
