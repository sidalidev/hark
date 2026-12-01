package dev.sidali.hark

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** What a note sounds like. Computed, never sampled: the app ships no recording. */
enum class Voice { PIANO, FLUTE }

/** What separates two notes. Glides hide the last note best, breath is softer. */
enum class Between { GLIDES, BREATH, SILENCE }

object Synth {
    const val RATE = 48_000
    private const val PEAK = 0.8

    /** A note as 16-bit mono samples. */
    fun note(hz: Double, voice: Voice, seconds: Double = 1.6): ShortArray {
        val n = (RATE * seconds).toInt()
        val mix = DoubleArray(n)
        val partials = when (voice) {
            Voice.PIANO -> listOf(1.0, 0.55, 0.32, 0.2, 0.12, 0.07)
            Voice.FLUTE -> listOf(1.0, 0.22, 0.1, 0.03)
        }
        for ((i, gain) in partials.withIndex()) {
            val f = hz * (i + 1)
            if (f > RATE / 2.2) break
            for (t in 0 until n) {
                val s = t.toDouble() / RATE
                val shape = when (voice) {
                    Voice.PIANO -> exp(-s * (2.0 + 0.9 * i))
                    Voice.FLUTE -> 1.0
                }
                mix[t] += gain * shape * sin(2 * PI * f * s)
            }
        }
        val attack = if (voice == Voice.PIANO) 0.004 else 0.06
        return finish(mix, attack, 0.12)
    }

    /** Gliding tones with no stable pitch, so the next note is not compared to the last one. */
    fun glides(random: Random, seconds: Double = 2.0): ShortArray {
        val n = (RATE * seconds).toInt()
        val mix = DoubleArray(n)
        val step = RATE / 4
        repeat(3) {
            var phase = 0.0
            var from = 160.0 + random.nextDouble() * 600
            var to = 160.0 + random.nextDouble() * 600
            for (t in 0 until n) {
                val k = t % step
                if (k == 0 && t > 0) { from = to; to = 160.0 + random.nextDouble() * 600 }
                phase += 2 * PI * (from + (to - from) * k / step) / RATE
                mix[t] += sin(phase)
            }
        }
        return finish(mix, 0.3, 0.4, PEAK * 0.22)
    }

    /** A soft breath of noise, no pitch at all: used when the recorded one is not in the build. */
    fun breath(random: Random, seconds: Double = 1.4): ShortArray {
        val n = (RATE * seconds).toInt()
        var low = 0.0
        val mix = DoubleArray(n) { t ->
            low += 0.06 * ((random.nextDouble() * 2 - 1) - low)
            low * sin(PI * t / n)
        }
        return finish(mix, 0.05, 0.2, PEAK * 0.3)
    }

    private fun finish(mix: DoubleArray, attack: Double, release: Double, peak: Double = PEAK): ShortArray {
        val top = mix.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-9)
        val a = (attack * RATE).toInt().coerceAtLeast(1)
        val r = (release * RATE).toInt().coerceAtLeast(1)
        return ShortArray(mix.size) { t ->
            val env = min(1.0, min(t.toDouble() / a, (mix.size - 1 - t).toDouble() / r))
            (mix[t] / top * peak * env * Short.MAX_VALUE).toInt().toShort()
        }
    }
}

/** Plays one sound at a time; a new one cuts the previous one. */
class Player : AutoCloseable {
    private var track: AudioTrack? = null

    @Synchronized fun play(samples: ShortArray) {
        stop()
        track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
            )
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(Synth.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .also { it.write(samples, 0, samples.size); it.play() }
    }

    @Synchronized fun stop() {
        track?.let { runCatching { it.pause(); it.flush() }; it.release() }
        track = null
    }

    override fun close() = stop()
}

/** The feedback sounds. Each one plays if the build has it (see ASSETS.md), and is silent otherwise. */
class Effects(private val ctx: Context) : AutoCloseable {
    enum class Fx(val file: String) { RIGHT("fx_right"), WRONG("fx_wrong"), WASH("fx_wash"), PASSED("fx_passed") }

    private val pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val ids = Fx.entries.associateWith { resource(it).let { r -> if (r == 0) 0 else pool.load(ctx, r, 1) } }

    // By name: the sounds are not in the repository, so a build may not have them.
    @SuppressLint("DiscouragedApi")
    private fun resource(fx: Fx) = ctx.resources.getIdentifier(fx.file, "raw", ctx.packageName)

    /** False when this build does not have the sound. */
    fun play(fx: Fx): Boolean {
        val id = ids.getValue(fx)
        return id != 0 && pool.play(id, VOLUME, VOLUME, 1, 0, 1f) != 0
    }

    fun stop() = pool.autoPause()
    override fun close() = pool.release()

    private companion object { const val VOLUME = 0.7f }
}
