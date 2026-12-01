package com.sada.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class RecorderService : Service() {

    private lateinit var audioRecorder: CallAudioRecorder
    private var currentPhoneNumber: String = ""
    private var currentContactName: String = ""

    override fun onCreate() {
        super.onCreate()
        audioRecorder = CallAudioRecorder(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopActiveRecordingAndService()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val phone = intent?.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()
                val name = intent?.getStringExtra(EXTRA_CONTACT_NAME).orEmpty()
                startActiveRecording(phone, name)
            }
        }
        return START_STICKY
    }

    private fun startActiveRecording(phoneNumber: String, contactName: String) {
        val settings = SadaStore.loadSettings(this)
        val notification = buildRecordingNotification(
            titleText = if (contactName.isNotBlank()) "جاري تسجيل مكالمة: $contactName" else "جاري تسجيل مكالمة صدى",
            contentText = phoneNumber.ifBlank { "الخدمة تعمل في الخلفية" }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!audioRecorder.isRecording) {
            currentPhoneNumber = phoneNumber
            currentContactName = contactName
            val startedFile = audioRecorder.startRecording(phoneNumber, settings.audioQuality)
            if (startedFile == null) {
                stopSelf()
            }
        }
    }

    private fun stopActiveRecordingAndService() {
        val (file, duration) = audioRecorder.stopRecording()
        if (file != null && file.exists() && duration >= 1000L) {
            val now = System.currentTimeMillis()
            val displayTitle = when {
                currentContactName.isNotBlank() -> currentContactName
                currentPhoneNumber.isNotBlank() -> "مكالمة $currentPhoneNumber"
                else -> "تسجيل مكالمة"
            }
            val record = CallRecording(
                id = "${now}_${file.nameWithoutExtension}",
                title = displayTitle,
                phoneNumber = currentPhoneNumber,
                timestampMillis = now,
                durationMillis = duration,
                filePath = file.absolutePath,
                isFavorite = false
            )
            SadaStore.addRecording(this, record)
        } else if (file != null && file.exists()) {
            runCatching { file.delete() }
        }

        currentPhoneNumber = ""
        currentContactName = ""

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun buildRecordingNotification(titleText: String, contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, RecorderService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(titleText)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, "إيقاف", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تسجيل مكالمات صدى",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار مستمر أثناء تسجيل المكالمة الصوتية"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        if (audioRecorder.isRecording) {
            audioRecorder.stopRecording()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "sada_recorder_channel"
        const val NOTIFICATION_ID = 2026
        const val ACTION_START = "com.sada.app.action.START_RECORDING"
        const val ACTION_STOP = "com.sada.app.action.STOP_RECORDING"
        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        const val EXTRA_CONTACT_NAME = "extra_contact_name"

        fun startService(context: Context, phoneNumber: String = "", contactName: String = "") {
            val intent = Intent(context, RecorderService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
                putExtra(EXTRA_CONTACT_NAME, contactName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, RecorderService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
