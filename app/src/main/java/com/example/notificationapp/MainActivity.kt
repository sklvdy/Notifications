package com.example.notificationapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.Data
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var intervalEditText: TextInputEditText
    private lateinit var chargeOnlyCheckBox: CheckBox
    private lateinit var fullBatteryCheckBox: CheckBox
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var statusTextView: TextView

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showToast("Разрешение на уведомления получено!")
        } else {
            showToast("Без разрешения уведомления не будут работать")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        initViews()
        setupClickListeners()
        observeWorkStatus()
        requestNotificationPermission()
        resetWorkStatus()
    }

    private fun initViews() {
        intervalEditText = findViewById(R.id.intervalEditText)
        chargeOnlyCheckBox = findViewById(R.id.chargeOnlyCheckBox)
        fullBatteryCheckBox = findViewById(R.id.fullBatteryCheckBox)
        startButton = findViewById(R.id.startButton)
        stopButton = findViewById(R.id.stopButton)
        statusTextView = findViewById(R.id.statusTextView)
    }

    private fun setupClickListeners() {
        startButton.setOnClickListener {
            startPeriodicReminder()
        }

        stopButton.setOnClickListener {
            stopPeriodicReminder()
        }
    }

    private fun startPeriodicReminder() {
        val intervalText = intervalEditText.text.toString().trim()

        if (intervalText.isEmpty()) {
            showToast("Введите интервал")
            return
        }

        val intervalMinutes = intervalText.toLongOrNull()
        if (intervalMinutes == null || intervalMinutes < 15) {
            showToast("Интервал должен быть ≥15 минут")
            return
        }

        val chargeOnly = chargeOnlyCheckBox.isChecked
        val fullBatteryOnly = fullBatteryCheckBox.isChecked

        val constraints = androidx.work.Constraints.Builder()
            .setRequiresCharging(chargeOnly)
            .setRequiresBatteryNotLow(fullBatteryOnly)
            .build()

        val inputData = Data.Builder()
            .putLong(PeriodicReminderWorker.KEY_INTERVAL_MINUTES, intervalMinutes)
            .putBoolean(PeriodicReminderWorker.KEY_CHARGE_ONLY, chargeOnly)
            .putBoolean(PeriodicReminderWorker.KEY_FULL_BATTERY_ONLY, fullBatteryOnly)
            .build()

        val periodicRequest = PeriodicWorkRequestBuilder<PeriodicReminderWorker>(
            intervalMinutes, TimeUnit.MINUTES
        )
            .setInputData(inputData)
            .setConstraints(constraints)
            .addTag(PeriodicReminderWorker.WORK_TAG)
            .build()

        WorkManager.getInstance(this).enqueue(periodicRequest)
        showToast("Периодическое напоминание запущено")
    }

    private fun stopPeriodicReminder() {
        WorkManager.getInstance(this)
            .cancelAllWorkByTag(PeriodicReminderWorker.WORK_TAG)

        statusTextView.text = "Статус: не запущено"

        WorkManager.getInstance(this)
            .getWorkInfosByTag(PeriodicReminderWorker.WORK_TAG)
            .addListener({
                try {
                    val workInfos = WorkManager.getInstance(this@MainActivity)
                        .getWorkInfosByTag(PeriodicReminderWorker.WORK_TAG).get()

                    val hadActiveWork = workInfos.any {
                        it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
                    }

                    showToast(if (hadActiveWork) "Периодическое напоминание остановлено" else "Нет активных напоминаний")
                } catch (e: Exception) {
                    showToast("Напоминание остановлено")
                }
            }, ContextCompat.getMainExecutor(this))
    }

    private fun observeWorkStatus() {
        lifecycleScope.launch {
            WorkManager.getInstance(this@MainActivity)
                .getWorkInfosByTagFlow(PeriodicReminderWorker.WORK_TAG)
                .collect { workInfos ->
                    val hasActiveWork = workInfos.any {
                        it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
                    }

                    statusTextView.text = if (hasActiveWork) {
                        "Статус: активно"
                    } else {
                        "Статус: не запущено"
                    }
                }
        }
    }

    private fun resetWorkStatus() {
        WorkManager.getInstance(this)
            .getWorkInfosByTag(PeriodicReminderWorker.WORK_TAG)
            .addListener({
                try {
                    val workInfos = WorkManager.getInstance(this)
                        .getWorkInfosByTag(PeriodicReminderWorker.WORK_TAG).get()

                    if (workInfos.isEmpty() || workInfos.all {
                            it.state == WorkInfo.State.CANCELLED || it.state == WorkInfo.State.FAILED
                        }) {
                        statusTextView.text = "Статус: не запущено"
                    }
                } catch (e: Exception) {
                }
            }, ContextCompat.getMainExecutor(this))
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                }
                else -> {
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}