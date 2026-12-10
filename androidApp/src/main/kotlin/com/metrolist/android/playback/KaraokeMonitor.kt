package com.metrolist.android.playback

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Process
import kotlin.concurrent.thread

/**
 * Monitor suara sendiri karaoke: mic langsung ke earphone.
 *
 * State yang diinginkan user disimpan di sini, bukan di composable, jadi
 * sakelar tidak mati sendiri pas kartu karaoke ditutup-buka atau lagu
 * ganti. Monitor hanya berhenti kalau user mematikannya. Kalau jalur
 * audio putus sesaat, thread mencoba nyambung lagi selama masih diinginkan.
 *
 * Latensi serendah mungkin: buffer terkecil yang diterima perangkat,
 * potongan baca kecil, mode performa latensi rendah, tanpa pemrosesan
 * berat di jalur monitor, hanya skala volume.
 */
object KaraokeMonitor {
    @Volatile private var desiredEnabled = false
    @Volatile private var threadRunning = false
    @Volatile var volume: Float = 0.6f

    /** Sakelar mengikuti keinginan user, bukan hidup-matinya thread sesaat. */
    val isRunning: Boolean get() = desiredEnabled

    @SuppressLint("MissingPermission")
    fun start() {
        desiredEnabled = true
        if (threadRunning) return
        threadRunning = true
        thread(name = "karaoke-monitor", isDaemon = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            try {
                while (desiredEnabled) {
                    runCatching { runMonitorLoop() }
                    // Jalur audio putus sesaat: coba lagi selama user belum
                    // mematikan sakelarnya, jangan mati diam-diam.
                    if (desiredEnabled) Thread.sleep(250)
                }
            } finally {
                threadRunning = false
            }
        }
    }

    private fun runMonitorLoop() {
        val rate = 44100
        val minBuf =
            AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                .coerceAtLeast(1024)
        val record =
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf,
            )
        val track =
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                ).setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(rate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                ).setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        try {
            check(record.state == AudioRecord.STATE_INITIALIZED)
            record.startRecording()
            track.play()
            // Potongan kecil, sekitar 6 ms per putaran, biar suara sendiri
            // sampai tanpa jeda yang kerasa.
            val buf = ShortArray(256)
            while (desiredEnabled) {
                val n = record.read(buf, 0, buf.size)
                if (n > 0) {
                    val v = volume.coerceIn(0f, 1f)
                    if (v != 1f) {
                        for (i in 0 until n) buf[i] = (buf[i] * v).toInt().toShort()
                    }
                    track.write(buf, 0, n)
                } else if (n < 0) {
                    break
                }
            }
        } finally {
            runCatching { record.stop() }
            record.release()
            runCatching { track.stop() }
            track.release()
        }
    }

    fun stop() {
        desiredEnabled = false
    }
}
