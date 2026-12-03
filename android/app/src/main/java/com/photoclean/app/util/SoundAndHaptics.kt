package com.photoclean.app.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset procedural sound engine for tactile paper-flip, swipe discard,
 * shake undo, and monthly stamp thud effects. Can be muted anytime in settings.
 */
object SoundEngine {
    @Volatile
    var soundEnabled: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val SAMPLE_RATE = 22050

    fun playPaperFlip() {
        if (!soundEnabled) return
        playAsync(durationMs = 95) { t, progress ->
            val env = sin(PI * progress).toFloat() * exp(-progress * 3.0).toFloat()
            val noise = (Random.nextFloat() * 2f - 1f) * 0.22f
            val softTone = sin(2.0 * PI * (340.0 + progress * 220.0) * t).toFloat() * 0.08f
            (noise + softTone) * env
        }
    }

    fun playSwipeDiscard() {
        if (!soundEnabled) return
        playAsync(durationMs = 110) { t, progress ->
            val freq = 420.0 - progress * 240.0
            val env = exp(-progress * 4.5).toFloat()
            sin(2.0 * PI * freq * t).toFloat() * 0.25f * env
        }
    }

    fun playUndo() {
        if (!soundEnabled) return
        playAsync(durationMs = 130) { t, progress ->
            val freq = 320.0 + progress * 360.0
            val env = sin(PI * progress).toFloat() * 0.26f
            sin(2.0 * PI * freq * t).toFloat() * env
        }
    }

    fun playStampThud() {
        if (!soundEnabled) return
        playAsync(durationMs = 160) { t, progress ->
            val freq = 145.0 * exp(-progress * 2.2) + 48.0
            val env = exp(-progress * 5.2).toFloat()
            sin(2.0 * PI * freq * t).toFloat() * 0.42f * env
        }
    }

    private fun playAsync(durationMs: Int, sampleAt: (tSec: Double, progress: Double) -> Float) {
        scope.launch {
            runCatching {
                val sampleCount = (SAMPLE_RATE * durationMs) / 1000
                val pcm = ShortArray(sampleCount)
                for (i in 0 until sampleCount) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val p = i.toDouble() / sampleCount
                    val sample = sampleAt(t, p).coerceIn(-1f, 1f)
                    pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 40L)
                track.stop()
                track.release()
            }
        }
    }
}
