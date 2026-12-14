package com.example.dailystrength.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("reminder_enabled", false)
        if (!enabled) return Result.success()

        val channelId = "daily_strength_reminders"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Workout reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        if (allowed) {
            val notification = NotificationCompat.Builder(applicationContext, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Daily Strength 💪")
                .setContentText("Время проверить свой план и выполнить тренировку.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(applicationContext).notify(1001, notification)
        }

        scheduleNext(applicationContext)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK = "daily_strength_reminder"

        fun schedule(context: Context, hour: Int, minute: Int) {
            val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean("reminder_enabled", true)
                .putInt("reminder_hour", hour)
                .putInt("reminder_minute", minute)
                .apply()
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK)
            enqueue(context, hour, minute)
        }

        fun disable(context: Context) {
            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .edit().putBoolean("reminder_enabled", false).apply()
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK)
        }

        private fun scheduleNext(context: Context) {
            val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("reminder_enabled", false)) return
            enqueue(
                context,
                prefs.getInt("reminder_hour", 18),
                prefs.getInt("reminder_minute", 0)
            )
        }

        private fun enqueue(context: Context, hour: Int, minute: Int) {
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(LocalTime.of(hour, minute))
            if (!next.isAfter(now)) next = next.plusDays(1)
            val delay = Duration.between(now, next).toMillis()
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK, ExistingWorkPolicy.REPLACE, request
            )
        }
    }
}
