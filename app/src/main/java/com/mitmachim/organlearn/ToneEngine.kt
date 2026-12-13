package com.mitmachim.organlearn

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * מנוע צליל אופליין: AudioTrack אחד בזרימה + מיקסר פוליפוני.
 * חביון נמוך, ללא קליקים (אטאק/ריליס), ללא הגבלה על כמות צלילים בו זמנית (אקורדים).
 * כשאין צליל פעיל המנוע ישן וחוסך סוללה.
 */
class ToneEngine {
    private class Voice(val inc: Double) {
        @Volatile var gate = true
        var env = 0f
        var phase = 0.0
    }

    /** תדר המכשיר הטבעי: מאפשר נתיב שמע מהיר (חביון נמוך) בלי המרה. */
    private val sampleRate: Int = try {
        AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC).takeIf { it in 8000..192000 } ?: 44100
    } catch (e: Exception) {
        44100
    }
    private val tableSize = 2048
    @Volatile private var table = FloatArray(tableSize + 1)
    private val voices = ConcurrentHashMap<Int, Voice>()
    private val lock = ReentrantLock()
    private val cond = lock.newCondition()
    @Volatile private var running = true

    private val timbres = listOf(
        doubleArrayOf(1.0, 0.55, 0.4, 0.28, 0.16, 0.1),      // אורגן
        doubleArrayOf(1.0, 0.2, 0.05),                        // רך
        doubleArrayOf(1.0, 0.8, 0.6, 0.5, 0.4, 0.3, 0.2, 0.1) // בהיר
    )

    private fun buildTable(h: DoubleArray): FloatArray {
        val tb = FloatArray(tableSize + 1)
        var peak = 0.0
        for (i in 0 until tableSize) {
            var s = 0.0
            for (k in h.indices) s += h[k] * sin(2.0 * PI * (k + 1) * i / tableSize)
            tb[i] = s.toFloat()
            peak = max(peak, abs(s))
        }
        for (i in 0 until tableSize) tb[i] = (tb[i] / peak).toFloat()
        tb[tableSize] = tb[0]
        return tb
    }

    fun setTimbre(i: Int) {
        table = buildTable(timbres[i.coerceIn(0, timbres.size - 1)])
    }

    init {
        table = buildTable(timbres[0])
        Thread { loop() }.apply { isDaemon = true; start() }
    }

    private fun loop() {
        val chunk = 128
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(max(minBuf, chunk * 2 * 2))
                .build()
        } catch (e: Exception) {
            return
        }
        var frames = chunk * 4
        try { t.setBufferSizeInFrames(frames) } catch (_: Exception) { }
        var lastUnderrun = 0
        var loops = 0
        try { t.play() } catch (_: Exception) { }
        val mix = FloatArray(chunk)
        val out = ShortArray(chunk)
        val up = 1f / (sampleRate * 0.003f)
        val down = 1f / (sampleRate * 0.08f)
        var idle = 0
        while (running) {
            if (voices.isEmpty()) {
                idle++
                if (idle > 1500) {
                    try { t.pause(); t.flush() } catch (_: Exception) { }
                    lock.withLock { while (voices.isEmpty() && running) cond.await() }
                    if (!running) break
                    try { t.play() } catch (_: Exception) { }
                    idle = 0
                }
            } else {
                idle = 0
            }
            java.util.Arrays.fill(mix, 0f)
            val tb = table
            for ((midi, v) in voices) {
                var env = v.env
                var ph = v.phase
                val g = v.gate
                for (i in 0 until chunk) {
                    if (g) {
                        if (env < 1f) { env += up; if (env > 1f) env = 1f }
                    } else {
                        env -= down
                        if (env <= 0f) { env = 0f; break }
                    }
                    val idx = ph.toInt()
                    val fr = (ph - idx).toFloat()
                    val s = tb[idx] + (tb[idx + 1] - tb[idx]) * fr
                    mix[i] += s * env * 0.3f
                    ph += v.inc
                    if (ph >= tableSize) ph -= tableSize
                }
                v.env = env
                v.phase = ph
                if (!v.gate && env <= 0f) voices.remove(midi, v)
            }
            for (i in 0 until chunk) out[i] = (tanh(mix[i]) * 32000f).toInt().toShort()
            try { t.write(out, 0, chunk) } catch (_: Exception) { }
            loops++
            if (loops % 64 == 0) {
                try {
                    val u = t.underrunCount
                    if (u > lastUnderrun) {
                        lastUnderrun = u
                        if (frames < chunk * 16) {
                            frames += chunk * 2
                            t.setBufferSizeInFrames(frames)
                        }
                    }
                } catch (_: Exception) { }
            }
        }
        try { t.stop(); t.release() } catch (_: Exception) { }
    }

    fun noteOn(midi: Int) {
        val f = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val v = Voice(f * tableSize / sampleRate)
        voices[midi]?.let { v.env = it.env; v.phase = it.phase }
        voices[midi] = v
        lock.withLock { cond.signalAll() }
    }

    fun noteOff(midi: Int) {
        voices[midi]?.gate = false
    }

    fun release() {
        running = false
        lock.withLock { cond.signalAll() }
    }
}
