package com.sada.app

import android.content.Intent
import android.media.MediaPlayer
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val SadaColorScheme = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    secondary = Color(0xFFB91C1C),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SadaMainScreen(
    recordings: List<CallRecording>,
    settings: SadaSettings,
    hasAudioPermission: Boolean,
    hasAccessibilityEnabled: Boolean,
    isManualRecordingActive: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleManualRecord: () -> Unit,
    onUpdateSettings: (SadaSettings) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteRecording: (String) -> Unit
) {
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingId = null
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = SadaColorScheme) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = if (showSettings) "إعدادات صدى" else "صدى — مسجل المكالمات",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        actions = {
                            IconButton(onClick = { showSettings = !showSettings }) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "الإعدادات"
                                )
                            }
                        }
                    )
                }
            ) { innerPadding ->
                if (showSettings) {
                    SettingsView(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        settings = settings,
                        hasAudioPermission = hasAudioPermission,
                        hasAccessibilityEnabled = hasAccessibilityEnabled,
                        onRequestPermissions = onRequestPermissions,
                        onOpenAccessibility = {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        onUpdateSettings = onUpdateSettings,
                        onBackToList = { showSettings = false }
                    )
                } else {
                    RecordingsListView(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        recordings = recordings,
                        hasAudioPermission = hasAudioPermission,
                        hasAccessibilityEnabled = hasAccessibilityEnabled,
                        isManualRecordingActive = isManualRecordingActive,
                        playingId = playingId,
                        onRequestPermissions = onRequestPermissions,
                        onOpenAccessibility = {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        onToggleManualRecord = {
                            stopPlayback()
                            onToggleManualRecord()
                        },
                        onTogglePlay = { item ->
                            if (playingId == item.id) {
                                stopPlayback()
                            } else {
                                stopPlayback()
                                val player = SadaMedia.createPlayer(item.filePath) {
                                    stopPlayback()
                                }
                                if (player != null) {
                                    player.start()
                                    mediaPlayer = player
                                    playingId = item.id
                                }
                            }
                        },
                        onToggleFavorite = onToggleFavorite,
                        onDeleteRecording = { id ->
                            if (playingId == id) stopPlayback()
                            onDeleteRecording(id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingsListView(
    modifier: Modifier,
    recordings: List<CallRecording>,
    hasAudioPermission: Boolean,
    hasAccessibilityEnabled: Boolean,
    isManualRecordingActive: Boolean,
    playingId: String?,
    onRequestPermissions: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onToggleManualRecord: () -> Unit,
    onTogglePlay: (CallRecording) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteRecording: (String) -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StatusAndControlCard(
                hasAudioPermission = hasAudioPermission,
                hasAccessibilityEnabled = hasAccessibilityEnabled,
                isManualRecordingActive = isManualRecordingActive,
                onRequestPermissions = onRequestPermissions,
                onOpenAccessibility = onOpenAccessibility,
                onToggleManualRecord = onToggleManualRecord
            )
        }

        item {
            Text(
                text = "التسجيلات المحفوظة (${recordings.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (recordings.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "لا توجد تسجيلات بعد",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "يمكنك بدء تسجيل يدوي من الزر بالأعلى أو تفعيل التسجيل التلقائي للمكالمات.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        } else {
            items(recordings, key = { it.id }) { item ->
                val isPlaying = playingId == item.id
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onTogglePlay(item) }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (item.phoneNumber.isNotBlank()) {
                                Text(
                                    text = item.phoneNumber,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${SadaMedia.formatTimestamp(item.timestampMillis)} • ${SadaMedia.formatDuration(item.durationMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(item.id) }) {
                            Icon(
                                imageVector = if (item.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "المفضلة",
                                tint = if (item.isFavorite) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        IconButton(onClick = { onDeleteRecording(item.id) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "حذف",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusAndControlCard(
    hasAudioPermission: Boolean,
    hasAccessibilityEnabled: Boolean,
    isManualRecordingActive: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onToggleManualRecord: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Phone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "حالة التشغيل والصلاحيات",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = if (hasAudioPermission) "صلاحية الميكروفون والهاتف: مفعّلة" else "صلاحية الميكروفون والهاتف: مطلوبة",
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasAudioPermission) Color(0xFF15803D) else MaterialTheme.colorScheme.secondary
            )

            Text(
                text = if (hasAccessibilityEnabled) "خدمة إمكانية الوصول (متابعة المكالمات): مفعّلة" else "خدمة إمكانية الوصول: غير مفعّلة (مطلوبة للتسجيل التلقائي)",
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasAccessibilityEnabled) Color(0xFF15803D) else Color(0xFFB45309)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!hasAudioPermission) {
                    OutlinedButton(
                        onClick = onRequestPermissions,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("منح الصلاحيات")
                    }
                }
                if (!hasAccessibilityEnabled) {
                    OutlinedButton(
                        onClick = onOpenAccessibility,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("تفعيل الوصول")
                    }
                }
            }

            Button(
                onClick = onToggleManualRecord,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isManualRecordingActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = if (isManualRecordingActive) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isManualRecordingActive) "إيقاف التسجيل الآن" else "بدء تسجيل يدوي"
                )
            }
        }
    }
}

@Composable
private fun SettingsView(
    modifier: Modifier,
    settings: SadaSettings,
    hasAudioPermission: Boolean,
    hasAccessibilityEnabled: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onUpdateSettings: (SadaSettings) -> Unit,
    onBackToList: () -> Unit
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "التسجيل التلقائي للمكالمات",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Switch(
                checked = settings.autoRecordEnabled,
                onCheckedChange = { enabled ->
                    onUpdateSettings(settings.copy(autoRecordEnabled = enabled))
                }
            )
        }

        Text(
            text = "وضع التسجيل",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordingMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.recordingMode == mode,
                    onClick = { onUpdateSettings(settings.copy(recordingMode = mode)) },
                    label = { Text(mode.labelAr) }
                )
            }
        }

        Text(
            text = "جودة الصوت",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioQuality.entries.forEach { quality ->
                FilterChip(
                    selected = settings.audioQuality == quality,
                    onClick = { onUpdateSettings(settings.copy(audioQuality = quality)) },
                    label = { Text(quality.labelAr) }
                )
            }
        }

        if (!hasAudioPermission) {
            OutlinedButton(onClick = onRequestPermissions, modifier = Modifier.fillMaxWidth()) {
                Text("منح صلاحيات الميكروفون والهاتف والإشعارات")
            }
        }

        if (!hasAccessibilityEnabled) {
            OutlinedButton(onClick = onOpenAccessibility, modifier = Modifier.fillMaxWidth()) {
                Text("فتح إعدادات إمكانية الوصول لتفعيل صدى")
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(onClick = onBackToList, modifier = Modifier.fillMaxWidth()) {
            Text("العودة للتسجيلات")
        }
    }
}
