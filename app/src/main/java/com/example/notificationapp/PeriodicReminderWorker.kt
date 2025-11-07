package com.example.notificationapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.*

class PeriodicReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!checkBatteryConstraints()) {
            return Result.retry()
        }

        showNotification()
        return Result.success()
    }

    private fun checkBatteryConstraints(): Boolean {
        val chargeOnly = inputData.getBoolean(KEY_CHARGE_ONLY, false)
        if (chargeOnly) {
            val isCharging = isDeviceCharging()
            if (!isCharging) return false
        }

        val fullBatteryOnly = inputData.getBoolean(KEY_FULL_BATTERY_ONLY, false)
        if (fullBatteryOnly) {
            val batteryPercent = getBatteryLevel()
            if (batteryPercent < 100) return false
        }

        return true
    }

    private fun isDeviceCharging(): Boolean {
        return try {
            val batteryIntent = applicationContext.registerReceiver(null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
        } catch (e: Exception) {
            false
        }
    }

    private fun getBatteryLevel(): Int {
        return try {
            val batteryIntent = applicationContext.registerReceiver(null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level == -1 || scale == -1) 100 else (level * 100 / scale.toFloat()).toInt()
        } catch (e: Exception) {
            100
        }
    }

    private fun showNotification() {
        createNotificationChannel()

        val nextRunTime = calculateNextRunTime()
        val nextRunFormatted = SimpleDateFormat("HH:mm", Locale.getDefault()).format(nextRunTime)

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Периодическое напоминание")
            .setContentText("Следующий запуск в $nextRunFormatted")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun calculateNextRunTime(): Date {
        val intervalMinutes = inputData.getLong(KEY_INTERVAL_MINUTES, 15)
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.MINUTE, intervalMinutes.toInt())
        return calendar.time
    }

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Периодические напоминания",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Канал для периодических напоминаний"
            }

            val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val KEY_INTERVAL_MINUTES = "interval_minutes"
        const val KEY_CHARGE_ONLY = "charge_only"
        const val KEY_FULL_BATTERY_ONLY = "full_battery_only"
        const val CHANNEL_ID = "periodic_reminder_channel"
        const val NOTIFICATION_ID = 2
        const val WORK_TAG = "periodic"
    }
}