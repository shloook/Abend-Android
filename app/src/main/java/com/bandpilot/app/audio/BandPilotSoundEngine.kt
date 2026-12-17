package com.bandpilot.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

interface SoundFeedback {
    fun setSoundEnabled(enabled: Boolean) = Unit
    fun playTabChange()
    fun playPopupOpen()
    fun playPopupDismiss()
    fun playSuccess()
}

object NoOpSoundFeedback : SoundFeedback {
    override fun playTabChange() = Unit
    override fun playPopupOpen() = Unit
    override fun playPopupDismiss() = Unit
    override fun playSuccess() = Unit
}

val LocalSoundFeedback = staticCompositionLocalOf<SoundFeedback> { NoOpSoundFeedback }

class AndroidSoundFeedback(
    context: Context
) : SoundFeedback {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    private var isSoundEnabled: Boolean = true

    private val tabTone: ShortArray by lazy {
        synthesizeSequence(
            listOf(
                ToneSpec(freqHz = 880.0, durationMs = 28, gain = 0.14),
                ToneSpec(freqHz = 1174.66, durationMs = 36, gain = 0.12)
            ),
            gapMs = 8
        )
    }

    private val popupOpenTone: ShortArray by lazy {
        synthesizeSequence(
            listOf(
                ToneSpec(freqHz = 523.25, durationMs = 55, gain = 0.16),
                ToneSpec(freqHz = 659.25, durationMs = 85, gain = 0.18)
            ),
            gapMs = 14
        )
    }

    private val popupDismissTone: ShortArray by lazy {
        synthesizeSequence(
            listOf(
                ToneSpec(freqHz = 523.25, durationMs = 42, gain = 0.13),
                ToneSpec(freqHz = 392.00, durationMs = 60, gain = 0.11)
            ),
            gapMs = 10
        )
    }

    private val successTone: ShortArray by lazy {
        synthesizeSequence(
            listOf(
                ToneSpec(freqHz = 523.25, durationMs = 55, gain = 0.16),
                ToneSpec(freqHz = 659.25, durationMs = 55, gain = 0.16),
                ToneSpec(freqHz = 783.99, durationMs = 120, gain = 0.18)
            ),
            gapMs = 16
        )
    }

    override fun setSoundEnabled(enabled: Boolean) {
        isSoundEnabled = enabled
    }

    override fun playTabChange() {
        playSamples { tabTone }
    }

    override fun playPopupOpen() {
        playSamples { popupOpenTone }
    }

    override fun playPopupDismiss() {
        playSamples { popupDismissTone }
    }

    override fun playSuccess() {
        playSamples { successTone }
    }

    private fun playSamples(provider: () -> ShortArray) {
        if (!shouldPlaySound()) return
        executor.execute {
            runCatching {
                val samples = provider()
                val minBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val byteCount = (samples.size * 2).coerceAtLeast(minBytes)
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
                            .setSampleRate(SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / SAMPLE_RATE_HZ + 40L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun shouldPlaySound(): Boolean {
        if (!isSoundEnabled) return false
        val manager = audioManager ?: return true
        return manager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private data class ToneSpec(
        val freqHz: Double,
        val durationMs: Int,
        val gain: Double
    )

    private fun synthesizeSequence(specs: List<ToneSpec>, gapMs: Int): ShortArray {
        val gapSamples = (SAMPLE_RATE_HZ * gapMs) / 1000
        val chunks = specs.map { synthesizeTone(it) }
        val total = chunks.sumOf { it.size } + gapSamples * (specs.size - 1).coerceAtLeast(0)
        val output = ShortArray(total)
        var offset = 0
        chunks.forEachIndexed { index, chunk ->
            chunk.copyInto(output, destinationOffset = offset)
            offset += chunk.size
            if (index < chunks.lastIndex) {
                offset += gapSamples
            }
        }
        return output
    }

    private fun synthesizeTone(spec: ToneSpec): ShortArray {
        val count = ((SAMPLE_RATE_HZ * spec.durationMs) / 1000).coerceAtLeast(1)
        val out = ShortArray(count)
        val attackSamples = (count * 0.12).coerceAtLeast(1.0)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE_HZ
            val attack = (i / attackSamples).coerceIn(0.0, 1.0)
            val decay = exp(-5.0 * i / count)
            val fundamental = sin(2.0 * PI * spec.freqHz * t)
            val shimmer = 0.25 * sin(2.0 * PI * spec.freqHz * 2.0 * t)
            val sample = (fundamental + shimmer) * attack * decay * spec.gain
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private companion object {
        const val SAMPLE_RATE_HZ = 44_100
    }
}
