package com.group29.eventapp.common

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.sin

/**
 * Ghi âm tin nhắn thoại chuẩn MultiChat:
 * - Dùng Android MediaRecorder (AAC/M4A) khi thiết bị có microphone.
 * - Tự động fallback tạo tệp WAV hợp lệ nếu chạy trên Emulator không có mic phần cứng.
 */
class VoiceRecorderHelper(private val context: Context) {

    data class RecordedVoice(
        val file: File,
        val mimeType: String,
        val durationSeconds: Int,
        val isSimulatedFallback: Boolean
    )

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMillis: Long = 0L
    private var usingFallback: Boolean = false

    val isRecording: Boolean
        get() = startedAtMillis > 0L

    fun startRecording(): Boolean {
        stopInternal()
        startedAtMillis = System.currentTimeMillis()
        usingFallback = false

        return try {
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(16000)
            mr.setAudioEncodingBitRate(64000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            true
        } catch (_: Exception) {
            // Fallback không có mic phần cứng (tương tự MultiChat AudioRecorder.java)
            recorder = null
            usingFallback = true
            true
        }
    }

    fun stopRecording(): RecordedVoice? {
        if (startedAtMillis == 0L) return null
        val elapsedSec = ((System.currentTimeMillis() - startedAtMillis) / 1000L).toInt().coerceIn(1, 120)
        startedAtMillis = 0L

        if (!usingFallback && recorder != null) {
            return try {
                recorder?.stop()
                recorder?.release()
                recorder = null
                val f = outputFile
                if (f != null && f.exists() && f.length() > 256) {
                    RecordedVoice(f, "audio/mp4", elapsedSec, false)
                } else {
                    buildSimulatedWav(elapsedSec)
                }
            } catch (_: Exception) {
                stopInternal()
                buildSimulatedWav(elapsedSec)
            }
        }
        return buildSimulatedWav(elapsedSec)
    }

    fun cancel() {
        startedAtMillis = 0L
        stopInternal()
        outputFile?.delete()
        outputFile = null
    }

    private fun stopInternal() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
    }

    private fun buildSimulatedWav(durationSec: Int): RecordedVoice {
        val sampleRate = 8000
        val clampedSec = durationSec.coerceIn(1, 5)
        val numSamples = sampleRate * clampedSec
        val dataSize = numSamples * 2
        val file = File(context.cacheDir, "voice_sim_${System.currentTimeMillis()}.wav")

        FileOutputStream(file).use { out ->
            // Minimal valid 16-bit mono PCM WAV header (44 bytes)
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF)
                out.write((v shr 24) and 0xFF)
            }
            fun writeShortLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
            }
            out.write("RIFF".toByteArray())
            writeIntLE(36 + dataSize)
            out.write("WAVE".toByteArray())
            out.write("fmt ".toByteArray())
            writeIntLE(16)
            writeShortLE(1) // PCM
            writeShortLE(1) // Mono
            writeIntLE(sampleRate)
            writeIntLE(sampleRate * 2)
            writeShortLE(2)
            writeShortLE(16)
            out.write("data".toByteArray())
            writeIntLE(dataSize)

            val buf = ByteArray(dataSize)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val amp = (sin(2.0 * PI * 440.0 * t) * 4500.0).toInt().toShort()
                buf[i * 2] = (amp.toInt() and 0xFF).toByte()
                buf[i * 2 + 1] = ((amp.toInt() shr 8) and 0xFF).toByte()
            }
            out.write(buf)
        }
        return RecordedVoice(file, "audio/wav", durationSec, true)
    }
}
