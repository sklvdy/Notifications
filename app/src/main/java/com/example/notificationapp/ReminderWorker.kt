package com.example.notificationapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ReminderWorker (
    context: Context,
    params: WorkerParameters
): CoroutineWorker(context, params){

    override suspend fun doWork(): Result {
        val notificationText = inputData.getString(KEY_REMINDER_TEXT) ?: "Напоминание))"

        showNotification(notificationText)

        return Result.success()
    }

    private fun showNotification(text: String){
        createNotificationChannel()

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Напоминание")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Напоминания",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Канал для напоминаний"
            }

            val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    companion object{
        const val KEY_REMINDER_TEXT = "reminder_text"
        const val CHANNEL_ID = "reminder_channel"
        const val NOTIFICATION_ID = 1
    }

}