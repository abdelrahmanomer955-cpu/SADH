package com.sada.app

import android.content.Context
import android.media.MediaPlayer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SadaMedia {
    fun getRecordingsDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "Recordings")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createOutputFile(context: Context, phoneNumber: String): File {
        val cleanNumber = phoneNumber.ifBlank { "Unknown" }.replace(Regex("[^a-zA-Z0-9_+]"), "_")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(getRecordingsDir(context), "Sada_${cleanNumber}_$stamp.m4a")
    }

    fun deleteFileIfExists(path: String) {
        if (path.isBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    fun formatDuration(durationMillis: Long): String {
        val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatTimestamp(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy - hh:mm a", Locale("ar"))
        return sdf.format(Date(timestampMillis))
    }

    fun createPlayer(path: String, onCompletion: () -> Unit): MediaPlayer? {
        return runCatching {
            MediaPlayer().apply {
                setDataSource(path)
                prepare()
                setOnCompletionListener { onCompletion() }
            }
        }.getOrNull()
    }
}
