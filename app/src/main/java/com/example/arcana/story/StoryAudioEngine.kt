package com.example.arcana.story

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Motor de audio independiente del Modo Historia de ARCANA.
 * Genera atmósferas oscuras sutiles (drones, viento, silencios) y efectos diegéticos discretos
 * en hilos daemon separados sin tocar ni interferir con ArcanaAudio / ArcanaSkillAudio.
 */
class StoryAudioEngine(
    initialSettings: StoryAudioSettings = StoryAudioSettings()
) {
    private val settingsRef = AtomicReference(initialSettings)
    private val moodRef = AtomicReference(StoryMood.SILENCE)
    private val running = AtomicBoolean(false)
    private val released = AtomicBoolean(false)

    @Volatile
    private var ambienceThread: Thread? = null

    @Volatile
    private var ambienceTrack: AudioTrack? = null

    @Volatile
    private var currentGain = 0f

    fun start() {
        if (released.get() || !running.compareAndSet(false, true)) return
        val thread = Thread({ runAmbienceLoop() }, "arcana-story-ambience").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY + 1
        }
        ambienceThread = thread
        runCatching { thread.start() }
    }

    fun updateSettings(settings: StoryAudioSettings) {
        settingsRef.set(settings)
    }

    fun setMood(mood: StoryMood) {
        moodRef.set(mood)
    }

    fun playCue(cue: StorySfxCue) {
        if (cue == StorySfxCue.NONE || released.get()) return
        val settings = settingsRef.get()
        if (settings.muted || settings.sfxVolume <= 0.01f) return
        val volume = settings.sfxVolume.coerceIn(0f, 1f) * 0.55f

        val t = Thread({
            runCatching { renderAndPlayCue(cue, volume) }
        }, "arcana-story-cue-${cue.name.lowercase()}").apply {
            isDaemon = true
        }
        runCatching { t.start() }
    }

    fun stopAndRelease() {
        if (!released.compareAndSet(false, true)) return
        running.set(false)
        runCatching { ambienceThread?.interrupt() }
        runCatching {
            ambienceTrack?.pause()
            ambienceTrack?.flush()
            ambienceTrack?.release()
        }
        ambienceTrack = null
        ambienceThread = null
    }

    private fun runAmbienceLoop() {
        val sampleRate = AMBIENCE_SAMPLE_RATE
        val minBuf = runCatching {
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        }.getOrDefault(0)
        if (minBuf <= 0) return

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf * 2, CHUNK_SAMPLES * 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        ambienceTrack = track
        runCatching { track.play() }

        val buffer = ShortArray(CHUNK_SAMPLES)
        var phaseA = 0.0
        var phaseB = 0.0
        var phaseLfo = 0.0
        var windFilter = 0f
        val rng = Random(719)

        while (running.get() && !released.get()) {
            val settings = settingsRef.get()
            val mood = moodRef.get()
            val targetGain = if (settings.muted || !settings.ambienceEnabled || mood == StoryMood.SILENCE) {
                0f
            } else {
                settings.musicVolume.coerceIn(0f, 1f) * when (mood) {
                    StoryMood.SILENCE -> 0f
                    StoryMood.MYSTERY -> 0.22f
                    StoryMood.TENSION -> 0.26f
                    StoryMood.DREAD -> 0.29f
                    StoryMood.COMBAT -> 0.30f
                    StoryMood.AFTERMATH -> 0.18f
                    StoryMood.REVELATION -> 0.25f
                }
            }

            val (freqA, freqB, windMix, pulseRate) = moodParams(mood)
            val incA = 2.0 * PI * freqA / sampleRate
            val incB = 2.0 * PI * freqB / sampleRate
            val incLfo = 2.0 * PI * pulseRate / sampleRate

            for (i in buffer.indices) {
                currentGain += (targetGain - currentGain) * 0.00055f
                val lfo = 0.65 + 0.35 * sin(phaseLfo)
                val drone = (sin(phaseA) * 0.58 + sin(phaseB) * 0.32 + sin(phaseA * 2.0) * 0.10) * lfo

                // Ruido filtrado suave que simula viento/ceniza lejana
                val noise = (rng.nextFloat() * 2f - 1f)
                windFilter += (noise - windFilter) * 0.025f
                val sample = (drone * (1.0 - windMix) + windFilter * windMix * 2.2) * currentGain
                val clamped = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                buffer[i] = clamped.toShort()

                phaseA = (phaseA + incA) % (2.0 * PI)
                phaseB = (phaseB + incB) % (2.0 * PI)
                phaseLfo = (phaseLfo + incLfo) % (2.0 * PI)
            }

            val written = runCatching { track.write(buffer, 0, buffer.size) }.getOrDefault(-1)
            if (written < 0) break
        }

        runCatching {
            track.pause()
            track.flush()
            track.release()
        }
        if (ambienceTrack === track) ambienceTrack = null
    }

    private data class MoodSynthParams(
        val freqA: Double,
        val freqB: Double,
        val windMix: Double,
        val pulseRate: Double
    )

    private fun moodParams(mood: StoryMood): MoodSynthParams = when (mood) {
        StoryMood.SILENCE -> MoodSynthParams(44.0, 66.0, 0.2, 0.08)
        StoryMood.MYSTERY -> MoodSynthParams(55.0, 82.4, 0.28, 0.12)       // A1 + E2 oscuro
        StoryMood.TENSION -> MoodSynthParams(51.9, 73.4, 0.20, 0.28)       // Ab1 + D2 disonante
        StoryMood.DREAD -> MoodSynthParams(46.2, 65.4, 0.34, 0.18)         // F#1 + C2 grave
        StoryMood.COMBAT -> MoodSynthParams(61.7, 92.5, 0.16, 0.55)        // B1 + F#2 pulso tenso
        StoryMood.AFTERMATH -> MoodSynthParams(49.0, 73.4, 0.42, 0.09)     // G1 + ceniza y viento
        StoryMood.REVELATION -> MoodSynthParams(58.3, 87.3, 0.22, 0.16)    // Bb1 + F2 solemne
    }

    private fun renderAndPlayCue(cue: StorySfxCue, volume: Float) {
        val sampleRate = SFX_SAMPLE_RATE
        val durationSec = when (cue) {
            StorySfxCue.PAGE_TURN -> 0.19
            StorySfxCue.HEARTBEAT_LOW -> 0.62
            StorySfxCue.CRACK_SEAL -> 0.44
            StorySfxCue.CHAIN_RATTLE -> 0.52
            StorySfxCue.IMPACT_HEAVY -> 0.58
            StorySfxCue.WIND_ASH -> 0.72
            StorySfxCue.SIGNAL_GLITCH -> 0.38
            StorySfxCue.ULTIMATE_SWELL -> 0.85
            StorySfxCue.NONE -> 0.0
        }
        val totalSamples = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val pcm = ShortArray(totalSamples)
        val rng = Random(cue.ordinal * 31 + 17)
        var filter = 0f

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val p = i.toDouble() / totalSamples
            val raw = when (cue) {
                StorySfxCue.PAGE_TURN -> {
                    val env = sin(p * PI) * exp(-p * 3.0)
                    val n = rng.nextFloat() * 2f - 1f
                    filter += (n - filter) * 0.18f
                    (filter * env * 0.75).toDouble()
                }
                StorySfxCue.HEARTBEAT_LOW -> {
                    val beat1 = exp(-((t - 0.09) * 18.0).let { it * it })
                    val beat2 = exp(-((t - 0.30) * 14.0).let { it * it }) * 0.7
                    (sin(2.0 * PI * 48.0 * t) * (beat1 + beat2) * 0.95)
                }
                StorySfxCue.CRACK_SEAL -> {
                    val crack = if (t < 0.04) (rng.nextDouble() * 2 - 1) * (1.0 - t / 0.04) else 0.0
                    val ring = sin(2.0 * PI * 195.0 * t) * exp(-t * 9.0) * 0.4
                    val glass = sin(2.0 * PI * 860.0 * t) * exp(-t * 14.0) * 0.2
                    val low = sin(2.0 * PI * 68.0 * t) * exp(-t * 5.0) * 0.5
                    crack * 0.75 + ring + glass + low
                }
                StorySfxCue.CHAIN_RATTLE -> {
                    val burst = ((sin(t * 28.0) > 0.3).compareTo(false)) * 0.75 + 0.25
                    val clink = (sin(2.0 * PI * 1340.0 * t) + sin(2.0 * PI * 1790.0 * t)) * 0.18
                    val n = (rng.nextDouble() * 2 - 1) * 0.3
                    (clink + n) * burst * exp(-p * 2.4)
                }
                StorySfxCue.IMPACT_HEAVY -> {
                    val freq = 95.0 - 52.0 * p
                    val punch = sin(2.0 * PI * freq * t) * exp(-t * 6.0)
                    val grit = (rng.nextDouble() * 2 - 1) * exp(-t * 16.0) * 0.45
                    punch * 0.9 + grit
                }
                StorySfxCue.WIND_ASH -> {
                    val n = rng.nextFloat() * 2f - 1f
                    filter += (n - filter) * 0.045f
                    (filter * sin(p * PI) * 1.4).toDouble()
                }
                StorySfxCue.SIGNAL_GLITCH -> {
                    val stepFreq = if (((t * 24.0).toInt() % 3) == 0) 680.0 else if (((t * 24.0).toInt() % 3) == 1) 290.0 else 1120.0
                    val sq = if (sin(2.0 * PI * stepFreq * t) >= 0) 0.25 else -0.25
                    val staticNoise = (rng.nextDouble() * 2 - 1) * 0.18
                    (sq + staticNoise) * (1.0 - p * 0.7)
                }
                StorySfxCue.ULTIMATE_SWELL -> {
                    val env = sin(p * PI) * p.coerceAtLeast(0.05)
                    val low = sin(2.0 * PI * (55.0 + 28.0 * p) * t) * 0.65
                    val fifth = sin(2.0 * PI * (82.4 + 41.2 * p) * t) * 0.45
                    val breath = (rng.nextFloat() * 2f - 1f).let {
                        filter += (it - filter) * 0.06f
                        filter * 0.4
                    }
                    (low + fifth + breath) * env
                }
                StorySfxCue.NONE -> 0.0
            }

            val s = (raw * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = s.toShort()
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        runCatching {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((durationSec * 1000).toLong() + 90L)
        }
        runCatching {
            track.stop()
            track.release()
        }
    }

    companion object {
        private const val AMBIENCE_SAMPLE_RATE = 16000
        private const val SFX_SAMPLE_RATE = 22050
        private const val CHUNK_SAMPLES = 2048
    }
}
