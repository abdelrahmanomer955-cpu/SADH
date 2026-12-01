package com.sada.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class RecordingMode(val labelAr: String) {
    AUTO_ALL("تلقائي لجميع المكالمات"),
    MANUAL("يدوي عند الطلب"),
    SELECTED_CONTACTS("جهات اتصال محددة")
}

enum class AudioQuality(val labelAr: String, val bitRate: Int, val sampleRate: Int) {
    HIGH("عالية (AAC 128kbps)", 128_000, 44_100),
    MEDIUM("متوسطة (AAC 64kbps)", 64_000, 22_050)
}

data class CallRecording(
    val id: String,
    val title: String,
    val phoneNumber: String,
    val timestampMillis: Long,
    val durationMillis: Long,
    val filePath: String,
    val isFavorite: Boolean = false
)

data class SadaSettings(
    val autoRecordEnabled: Boolean = true,
    val recordingMode: RecordingMode = RecordingMode.AUTO_ALL,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val showNotification: Boolean = true,
    val selectedContacts: Set<String> = emptySet()
)

object SadaStore {
    private const val PREFS_NAME = "sada_prefs"
    private const val KEY_RECORDINGS = "recordings_json"
    private const val KEY_AUTO_RECORD = "auto_record_enabled"
    private const val KEY_MODE = "recording_mode"
    private const val KEY_QUALITY = "audio_quality"
    private const val KEY_SHOW_NOTIF = "show_notification"
    private const val KEY_CONTACTS = "selected_contacts"

    fun loadSettings(context: Context): SadaSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val autoRecord = prefs.getBoolean(KEY_AUTO_RECORD, true)
        val modeName = prefs.getString(KEY_MODE, RecordingMode.AUTO_ALL.name) ?: RecordingMode.AUTO_ALL.name
        val qualityName = prefs.getString(KEY_QUALITY, AudioQuality.HIGH.name) ?: AudioQuality.HIGH.name
        val showNotif = prefs.getBoolean(KEY_SHOW_NOTIF, true)
        val contacts = prefs.getStringSet(KEY_CONTACTS, emptySet())?.toSet() ?: emptySet()

        val mode = runCatching { RecordingMode.valueOf(modeName) }.getOrDefault(RecordingMode.AUTO_ALL)
        val quality = runCatching { AudioQuality.valueOf(qualityName) }.getOrDefault(AudioQuality.HIGH)

        return SadaSettings(
            autoRecordEnabled = autoRecord,
            recordingMode = mode,
            audioQuality = quality,
            showNotification = showNotif,
            selectedContacts = contacts
        )
    }

    fun saveSettings(context: Context, settings: SadaSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_AUTO_RECORD, settings.autoRecordEnabled)
            .putString(KEY_MODE, settings.recordingMode.name)
            .putString(KEY_QUALITY, settings.audioQuality.name)
            .putBoolean(KEY_SHOW_NOTIF, settings.showNotification)
            .putStringSet(KEY_CONTACTS, settings.selectedContacts)
            .apply()
    }

    fun loadRecordings(context: Context): List<CallRecording> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECORDINGS, "[]") ?: "[]"
        val result = mutableListOf<CallRecording>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    CallRecording(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        phoneNumber = obj.optString("phoneNumber"),
                        timestampMillis = obj.optLong("timestampMillis"),
                        durationMillis = obj.optLong("durationMillis"),
                        filePath = obj.optString("filePath"),
                        isFavorite = obj.optBoolean("isFavorite", false)
                    )
                )
            }
        }
        return result.sortedByDescending { it.timestampMillis }
    }

    fun saveRecordings(context: Context, list: List<CallRecording>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("phoneNumber", item.phoneNumber)
                put("timestampMillis", item.timestampMillis)
                put("durationMillis", item.durationMillis)
                put("filePath", item.filePath)
                put("isFavorite", item.isFavorite)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_RECORDINGS, arr.toString()).apply()
    }

    fun addRecording(context: Context, recording: CallRecording) {
        val current = loadRecordings(context).toMutableList()
        current.removeAll { it.id == recording.id }
        current.add(0, recording)
        saveRecordings(context, current)
    }

    fun toggleFavorite(context: Context, id: String): List<CallRecording> {
        val updated = loadRecordings(context).map {
            if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
        }
        saveRecordings(context, updated)
        return updated
    }

    fun deleteRecording(context: Context, id: String): List<CallRecording> {
        val updated = loadRecordings(context).filterNot { it.id == id }
        saveRecordings(context, updated)
        return updated
    }
}
