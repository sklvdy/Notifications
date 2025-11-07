package com.example.notificationapp
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Data
import com.example.notificationapp.ReminderWorker
import com.google.android.material.textfield.TextInputEditText
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var reminderTextEditText: TextInputEditText
    private lateinit var delayEditText: TextInputEditText
    private lateinit var scheduleButton: Button
    private lateinit var cancelButton: Button
    private var currentWorkId: java.util.UUID? = null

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
        requestNotificationPermission()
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
    private fun initViews() {
        reminderTextEditText = findViewById(R.id.reminderTextEditText)
        delayEditText = findViewById(R.id.delayEditText)
        scheduleButton = findViewById(R.id.scheduleButton)
        cancelButton = findViewById(R.id.cancelButton)
    }

    private fun setupClickListeners() {
        scheduleButton.setOnClickListener {
            scheduleReminder()
        }

        cancelButton.setOnClickListener {
            cancelReminder()
        }
    }

    private fun scheduleReminder() {
        val reminderText = reminderTextEditText.text.toString().trim()
        val delayText = delayEditText.text.toString().trim()

        if (reminderText.isEmpty()) {
            showToast("Введите текст напоминания")
            return
        }
        if (delayText.isEmpty()) {
            showToast("Введите задержку в минутах")
            return
        }
        val delayMinutes = delayText.toLongOrNull()
        if (delayMinutes == null || delayMinutes <= 0) {
            showToast("Введите корректную задержку (больше 0)")
            return
        }

        val inputData = Data.Builder()
            .putString(ReminderWorker.KEY_REMINDER_TEXT, reminderText)
            .build()

        val reminderRequest = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(inputData)
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()

        currentWorkId = reminderRequest.id //если мы вдруг захотим отменить

        WorkManager.getInstance(this).enqueue(reminderRequest)

        showToast("Напоминание запланировано на $delayMinutes минут")
        clearInputs()
    }

    private fun cancelReminder() {
        currentWorkId?.let { workId ->
            WorkManager.getInstance(this).cancelWorkById(workId)
            showToast("Напоминание отменено")
            currentWorkId = null
        } ?: showToast("Нет активных напоминаний для отмены")
    }

    private fun clearInputs() {
        reminderTextEditText.text?.clear()
        delayEditText.text?.clear()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}