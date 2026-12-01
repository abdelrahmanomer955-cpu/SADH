package com.sada.app

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val context = LocalContext.current
            var recordings by remember { mutableStateOf(SadaStore.loadRecordings(context)) }
            var settings by remember { mutableStateOf(SadaStore.loadSettings(context)) }
            var isManualRecording by remember { mutableStateOf(false) }

            var hasAudioPermission by remember {
                mutableStateOf(checkRequiredPermissions(context))
            }
            var hasAccessibilityEnabled by remember {
                mutableStateOf(isAccessibilityServiceEnabled(context))
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                hasAudioPermission = checkRequiredPermissions(context)
                hasAccessibilityEnabled = isAccessibilityServiceEnabled(context)
            }

            fun refreshStates() {
                hasAudioPermission = checkRequiredPermissions(context)
                hasAccessibilityEnabled = isAccessibilityServiceEnabled(context)
                recordings = SadaStore.loadRecordings(context)
            }

            LaunchedEffect(Unit) {
                refreshStates()
            }

            SadaMainScreen(
                recordings = recordings,
                settings = settings,
                hasAudioPermission = hasAudioPermission,
                hasAccessibilityEnabled = hasAccessibilityEnabled,
                isManualRecordingActive = isManualRecording,
                onRequestPermissions = {
                    val perms = buildList {
                        add(Manifest.permission.RECORD_AUDIO)
                        add(Manifest.permission.READ_PHONE_STATE)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                    permissionLauncher.launch(perms)
                },
                onToggleManualRecord = {
                    refreshStates()
                    if (!hasAudioPermission) {
                        val perms = buildList {
                            add(Manifest.permission.RECORD_AUDIO)
                            add(Manifest.permission.READ_PHONE_STATE)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }.toTypedArray()
                        permissionLauncher.launch(perms)
                        return@SadaMainScreen
                    }

                    if (isManualRecording) {
                        RecorderService.stopService(context)
                        isManualRecording = false
                        recordings = SadaStore.loadRecordings(context)
                    } else {
                        RecorderService.startService(
                            context = context,
                            phoneNumber = "",
                            contactName = "تسجيل يدوي"
                        )
                        isManualRecording = true
                    }
                },
                onUpdateSettings = { updated ->
                    settings = updated
                    SadaStore.saveSettings(context, updated)
                },
                onToggleFavorite = { id ->
                    recordings = SadaStore.toggleFavorite(context, id)
                },
                onDeleteRecording = { id ->
                    val target = recordings.find { it.id == id }
                    if (target != null) {
                        SadaMedia.deleteFileIfExists(target.filePath)
                    }
                    recordings = SadaStore.deleteRecording(context, id)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        recordingsRefreshTrigger()
    }

    private var onResumeRefresh: (() -> Unit)? = null

    private fun recordingsRefreshTrigger() {
        onResumeRefresh?.invoke()
    }

    private fun checkRequiredPermissions(context: android.content.Context): Boolean {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val phoneGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        return micGranted && phoneGranted && notifGranted
    }

    private fun isAccessibilityServiceEnabled(context: android.content.Context): Boolean {
        if (CallAccessibilityService.instance != null) return true
        val expectedComponent = ComponentName(context, CallAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabledServices.split(':').any { it.equals(expectedComponent, ignoreCase = true) }
    }
}
