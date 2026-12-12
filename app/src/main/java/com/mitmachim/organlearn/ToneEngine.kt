package com.mitmachim.organlearn

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** מנוע צליל אופליין: מייצר צליל בסגנון אורגנית (הרמוניות מצטברות) ומנגן בלולאה כל עוד הקליד לחוץ. */
class ToneEngine {
    private class Voice(val track: AudioTrack, val frames: Int)

    private val sampleRate = 44100
    private val voices = HashMap<Int, Voice>()
    private val lock = Any()

    private fun build(midi: Int): Voice {
        val f = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val cycles = max(1, (f * 0.1).roundToInt())
        val frames = (cycles * sampleRate / f).roundToInt()
        val fEff = cycles.toDouble() * sampleRate / frames
        val harmonics = doubleArrayOf(1.0, 0.55, 0.4, 0.28, 0.16, 0.1)
        val norm = harmonics.sum()
        val data = ShortArray(frames)
        for (i in 0 until frames) {
            var s = 0.0
            for (h in harmonics.indices) {
                s += harmonics[h] * sin(2.0 * PI * (h + 1) * fEff * i / sampleRate)
            }
            data[i] = (s / norm * 0.7 * 32767).toInt().toShort()
        }
        val track = AudioTrack.Builder()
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
            .setBufferSizeInBytes(frames * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(data, 0, data.size)
        track.setLoopPoints(0, frames, -1)
        return Voice(track, frames)
    }

    /** מכין מראש את הצלילים של האוקטבה הנוכחית ומשחרר צלילים רחוקים. */
    fun warmUp(baseMidi: Int) {
        synchronized(lock) {
            val range = baseMidi..(baseMidi + 12)
            voices.keys.filter { it !in range }.forEach { k ->
                voices.remove(k)?.track?.release()
            }
            for (m in range) {
                if (!voices.containsKey(m)) {
                    try { voices[m] = build(m) } catch (_: Exception) { }
                }
            }
        }
    }

    fun noteOn(midi: Int) {
        synchronized(lock) {
            try {
                val v = voices.getOrPut(midi) { build(midi) }
                v.track.setVolume(1f)
                v.track.play()
            } catch (_: Exception) { }
        }
    }

    fun noteOff(midi: Int) {
        synchronized(lock) {
            val v = voices[midi] ?: return
            try {
                v.track.setVolume(0f)
                v.track.stop()
                v.track.reloadStaticData()
                v.track.setLoopPoints(0, v.frames, -1)
            } catch (_: Exception) { }
        }
    }

    fun release() {
        synchronized(lock) {
            voices.values.forEach { try { it.track.release() } catch (_: Exception) { } }
            voices.clear()
        }
    }
}
