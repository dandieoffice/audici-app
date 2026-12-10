package com.metrolist.android.playback

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlin.concurrent.thread

/** Monitor suara sendiri karaoke: mic langsung ke earphone, volume diatur. */
object KaraokeMonitor {
    @Volatile private var running = false
    @Volatile var volume: Float = 0.6f
    val isRunning: Boolean get() = running

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        running = true
        thread(name = "karaoke-monitor", isDaemon = true) {
            val rate = 44100
            val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val record = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, 4096))
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minBuf, 4096))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            try {
                record.startRecording(); track.play()
                val buf = ShortArray(1024)
                while (running) {
                    val n = record.read(buf, 0, buf.size)
                    if (n > 0) {
                        val v = volume.coerceIn(0f, 1f)
                        for (i in 0 until n) buf[i] = (buf[i] * v).toInt().toShort()
                        track.write(buf, 0, n)
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { record.stop() }; record.release()
                runCatching { track.stop() }; track.release()
                running = false
            }
        }
    }

    fun stop() { running = false }
}
