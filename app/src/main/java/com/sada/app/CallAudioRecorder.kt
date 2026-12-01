package com.sada.app

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class CallAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMillis: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(phoneNumber: String, quality: AudioQuality): File? {
        if (recorder != null) return outputFile

        val outFile = SadaMedia.createOutputFile(context, phoneNumber)
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return runCatching {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(quality.bitRate)
            mr.setAudioSamplingRate(quality.sampleRate)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            outputFile = outFile
            startTimeMillis = System.currentTimeMillis()
            outFile
        }.getOrElse {
            runCatching { mr.release() }
            recorder = null
            outputFile = null
            startTimeMillis = 0L
            null
        }
    }

    fun stopRecording(): Pair<File?, Long> {
        val mr = recorder ?: return Pair(null, 0L)
        val file = outputFile
        val elapsed = if (startTimeMillis > 0L) {
            (System.currentTimeMillis() - startTimeMillis).coerceAtLeast(0L)
        } else {
            0L
        }

        runCatching { mr.stop() }
        runCatching { mr.reset() }
        runCatching { mr.release() }

        recorder = null
        outputFile = null
        startTimeMillis = 0L
        return Pair(file, elapsed)
    }
}
