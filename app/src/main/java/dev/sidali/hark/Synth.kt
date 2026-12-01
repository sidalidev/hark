package dev.sidali.hark

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** What separates two notes. Glides hide the last note best, breath is softer. */
enum class Between { GLIDES, BREATH, SILENCE }

object Synth {
    const val RATE = 48_000
    private const val PEAK = 0.8

    /** A computed note as 16-bit mono samples, for builds without the recorded ones. */
    fun note(hz: Double, instrument: Instrument, seconds: Double = 1.6): ShortArray {
        val n = (RATE * seconds).toInt()
        val mix = DoubleArray(n)
        val blown = instrument == Instrument.FLUTE || instrument == Instrument.WHISTLE
        val partials = when (instrument) {
            Instrument.GUITAR -> listOf(1.0, 0.7, 0.45, 0.2, 0.1, 0.06, 0.04)
            Instrument.PIANO -> listOf(1.0, 0.55, 0.32, 0.2, 0.12, 0.07)
            Instrument.FLUTE, Instrument.WHISTLE -> listOf(1.0, 0.22, 0.1, 0.03)
        }
        for ((i, gain) in partials.withIndex()) {
            val f = hz * (i + 1)
            if (f > RATE / 2.2) break
            for (t in 0 until n) {
                val s = t.toDouble() / RATE
                val shape = if (blown) 1.0 else exp(-s * (if (instrument == Instrument.GUITAR) 2.2 + 1.6 * i else 2.0 + 0.9 * i))
                mix[t] += gain * shape * sin(2 * PI * f * s)
            }
        }
        val attack = if (blown) 0.06 else 0.004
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

/** The recorded notes of one instrument, loaded once. A build may not have them (see ASSETS.md). */
class Notebook(private val ctx: Context, val instrument: Instrument) : AutoCloseable {
    private val pool = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
    ).build()
    private val ready: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    private val ids: Map<Int, Int>
    private var stream = 0

    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready += id }
        ids = instrument.all.flatMap { o -> (0..11).map { Question(it, o).midi } }
            .associateWith { m -> resource(m).let { if (it == 0) 0 else pool.load(ctx, it, 1) } }
    }

    @SuppressLint("DiscouragedApi")
    private fun resource(midi: Int) = ctx.resources.getIdentifier("n_${instrument.file}_$midi", "raw", ctx.packageName)

    /** False when this build does not have the note, or it did not load in time. */
    suspend fun play(q: Question): Boolean {
        val id = ids[q.midi] ?: 0
        if (id == 0) return false
        var waited = 0
        while (id !in ready && waited < PATIENCE_MS) { delay(STEP_MS); waited += STEP_MS.toInt() }
        if (id !in ready) return false
        stop()
        stream = pool.play(id, 1f, 1f, 1, 0, 1f)
        return stream != 0
    }

    fun stop() { if (stream != 0) pool.stop(stream); stream = 0 }
    override fun close() = pool.release()

    private companion object { const val PATIENCE_MS = 1500; const val STEP_MS = 20L }
}
