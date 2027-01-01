package com.example.arcana.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.arcana.data.AudioSettings
import com.example.arcana.data.CardColor
import com.example.arcana.data.EffectCategory
import com.example.arcana.data.SkillId
import com.example.arcana.data.SkillLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Sistema estándar de composición sonora temática para habilidades de ARCANA.
 * - Genera efectos ligeros en tiempo real con síntesis PCM (sin depender de archivos externos
 *   ni fallos de carga), con envolventes suaves, armónicos sutiles y volumen equilibrado.
 * - Evita duplicados por evento (eventKey) y superposiciones estridentes.
 * - Respeta estrictamente el silencio y volumen maestro/SFX de ARCANA.
 * - Sirve como base común para Vínculo de Sangre, Búsqueda Colorida y todas las próximas habilidades.
 */
class ArcanaSkillAudio(
    private val settingsProvider: () -> AudioSettings
) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lastCueMs = ConcurrentHashMap<String, Long>()
    private val playedEventKeys = ConcurrentHashMap<String, Long>()
    private val activeTracks = ConcurrentHashMap.newKeySet<AudioTrack>()

    @Volatile
    private var lastGlobalCueMs: Long = 0L

    private fun effectiveVolume(gain: Float = 1f): Float {
        val s = settingsProvider()
        if (s.muted || s.sfxVolume <= 0.01f || s.masterVolume <= 0.01f) return 0f
        return (s.masterVolume.coerceIn(0f, 1f) * s.sfxVolume.coerceIn(0f, 1f) * gain).coerceIn(0f, 0.85f)
    }

    private fun canPlay(cueKey: String, minCooldownMs: Long, eventKey: String? = null): Boolean {
        val now = System.currentTimeMillis()
        // Prevent playing the exact same logical event twice within 4 seconds
        if (eventKey != null) {
            val prevEvt = playedEventKeys[eventKey]
            if (prevEvt != null && now - prevEvt < 4000L) return false
            playedEventKeys[eventKey] = now
            // Occasional prune to keep memory tiny
            if (playedEventKeys.size > 96) {
                playedEventKeys.entries.removeIf { now - it.value > 10_000L }
            }
        }
        val prevCue = lastCueMs[cueKey] ?: 0L
        if (now - prevCue < minCooldownMs) return false
        lastCueMs[cueKey] = now
        lastGlobalCueMs = now
        return true
    }

    // ---------------- BÚSQUEDA COLORIDA ----------------

    /** 1. Aparición mágica de la lupa encantada. */
    fun playLensAppear(eventKey: String? = null) {
        if (!canPlay("lens_appear", 350L, eventKey)) return
        val vol = effectiveVolume(0.42f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 587.33, freqEnd = 783.99, durationMs = 210, delayMs = 0, harmonic = 0.28f, gain = 0.72f),
                ToneSpec(freqStart = 880.0, freqEnd = 1174.66, durationMs = 260, delayMs = 85, harmonic = 0.22f, gain = 0.55f)
            ),
            volume = vol
        )
    }

    /** 2. Sonido sutil de búsqueda y exploración mientras se desliza la lupa. */
    fun playLensSearchSweep(step: Int = 0, eventKey: String? = null) {
        if (!canPlay("lens_sweep_$step", 160L, eventKey)) return
        val vol = effectiveVolume(0.24f)
        if (vol <= 0f) return
        val base = 360.0 + (step % 4) * 55.0
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = base, freqEnd = base * 1.28, durationMs = 155, delayMs = 0, harmonic = 0.16f, gain = 0.65f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 3. Matiz sonoro único para cada uno de los 4 colores oficiales al pasar por la lente. */
    fun playColorScanTone(color: CardColor, eventKey: String? = null) {
        if (!canPlay("color_scan_${color.name}", 120L, eventKey)) return
        val vol = effectiveVolume(0.32f)
        if (vol <= 0f) return
        val (f1, f2, harm) = when (color) {
            CardColor.ROJO -> Triple(440.0, 523.25, 0.34f)      // Warm resonant brass-like A4->C5
            CardColor.AZUL -> Triple(587.33, 698.46, 0.18f)     // Glassy cool bell D5->F5
            CardColor.VERDE -> Triple(523.25, 659.25, 0.24f)    // Airy emerald chime C5->E5
            CardColor.AMARILLO -> Triple(739.99, 880.0, 0.20f)  // Sparkling bright F#5->A5
            CardColor.NEGRO -> Triple(293.66, 329.63, 0.30f)
        }
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = f1, freqEnd = f2, durationMs = 190, delayMs = 0, harmonic = harm, gain = 0.7f)
            ),
            volume = vol
        )
    }

    /** 4. Transformación especial cuando la lupa se vuelve dorada. */
    fun playGoldenLensTransform(variantColor: CardColor = CardColor.AMARILLO, eventKey: String? = null) {
        if (!canPlay("lens_golden", 400L, eventKey)) return
        val vol = effectiveVolume(0.46f)
        if (vol <= 0f) return
        val shift = when (variantColor) {
            CardColor.ROJO -> 0.94
            CardColor.AZUL -> 1.00
            CardColor.VERDE -> 1.06
            CardColor.AMARILLO -> 1.12
            CardColor.NEGRO -> 1.00
        }
        playNotes(
            notes = listOf(
                ToneSpec(523.25 * shift, 523.25 * shift, 280, 0, harmonic = 0.30f, gain = 0.55f),
                ToneSpec(659.25 * shift, 659.25 * shift, 310, 65, harmonic = 0.28f, gain = 0.62f),
                ToneSpec(783.99 * shift, 783.99 * shift, 340, 130, harmonic = 0.26f, gain = 0.68f),
                ToneSpec(1046.50 * shift, 1080.0 * shift, 440, 195, harmonic = 0.22f, gain = 0.62f)
            ),
            volume = vol
        )
    }

    /** 5. Confirmación mágica cuando se encuentra el color solicitado. */
    fun playColorFoundConfirm(color: CardColor, eventKey: String? = null) {
        if (!canPlay("color_found", 350L, eventKey)) return
        val vol = effectiveVolume(0.48f)
        if (vol <= 0f) return
        val root = when (color) {
            CardColor.ROJO -> 440.0
            CardColor.AZUL -> 493.88
            CardColor.VERDE -> 523.25
            CardColor.AMARILLO -> 587.33
            CardColor.NEGRO -> 392.0
        }
        playNotes(
            notes = listOf(
                ToneSpec(root, root, 420, 0, harmonic = 0.25f, gain = 0.65f),
                ToneSpec(root * 1.25, root * 1.25, 420, 45, harmonic = 0.20f, gain = 0.58f),
                ToneSpec(root * 1.50, root * 1.50, 480, 90, harmonic = 0.18f, gain = 0.55f),
                ToneSpec(root * 2.00, root * 2.00, 520, 135, harmonic = 0.12f, gain = 0.42f)
            ),
            volume = vol
        )
    }

    /** 6. Sonido variado por cada carta robada durante la Búsqueda Colorida. */
    fun playSearchDrawCard(stepIndex: Int, matched: Boolean = false) {
        if (!canPlay("search_draw", 90L)) return
        val vol = effectiveVolume(if (matched) 0.40f else 0.26f)
        if (vol <= 0f) return
        val pitchOffset = (stepIndex % 6) * 28.0
        val start = (if (matched) 580.0 else 330.0) + pitchOffset
        playNotes(
            notes = listOf(
                ToneSpec(start, start * (if (matched) 1.45 else 1.18), 115, 0, harmonic = 0.22f, gain = 0.62f, softWave = true)
            ),
            volume = vol
        )
    }

    // ---------------- VÍNCULO DE SANGRE ----------------

    /** 1. Invocación inicial grave y ritual de Vínculo de Sangre. */
    fun playBloodInvocation(eventKey: String? = null) {
        if (!canPlay("blood_invoke", 500L, eventKey)) return
        val vol = effectiveVolume(0.46f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(110.0, 98.0, 520, 0, harmonic = 0.42f, gain = 0.72f, softWave = true),
                ToneSpec(164.81, 146.83, 460, 70, harmonic = 0.35f, gain = 0.52f, softWave = true),
                ToneSpec(220.0, 196.0, 380, 140, harmonic = 0.24f, gain = 0.35f)
            ),
            volume = vol
        )
    }

    /** 2. Energía sanguínea recorriendo el lazo hacia el objetivo. */
    fun playBloodLasso(eventKey: String? = null) {
        if (!canPlay("blood_lasso", 500L, eventKey)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(155.0, 310.0, 390, 0, harmonic = 0.38f, gain = 0.65f, softWave = true),
                ToneSpec(232.0, 195.0, 320, 140, harmonic = 0.30f, gain = 0.45f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 3. Impacto / conexión cuando el lazo enlaza al personaje afectado. */
    fun playBloodConnection(eventKey: String? = null) {
        if (!canPlay("blood_connect", 500L, eventKey)) return
        val vol = effectiveVolume(0.50f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                // Subtle heartbeat double-thud + crimson seal ring
                ToneSpec(98.0, 58.0, 190, 0, harmonic = 0.30f, gain = 0.85f, softWave = true),
                ToneSpec(116.0, 62.0, 240, 135, harmonic = 0.30f, gain = 0.72f, softWave = true),
                ToneSpec(293.66, 220.0, 420, 120, harmonic = 0.26f, gain = 0.45f)
            ),
            volume = vol
        )
    }

    /** 4. Pulso sutil ocasional mientras la vena está activa (limitado para no saturar). */
    fun playBloodVeinPulse() {
        if (!canPlay("blood_vein_pulse", 5800L)) return
        val vol = effectiveVolume(0.16f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(82.41, 56.0, 160, 0, harmonic = 0.18f, gain = 0.70f, softWave = true),
                ToneSpec(92.50, 58.0, 190, 155, harmonic = 0.18f, gain = 0.50f, softWave = true)
            ),
            volume = vol
        )
    }

    // ---------------- PIERDE TURNO (4 FASES) ----------------

    fun playSkipCharge(eventKey: String? = null) {
        if (!canPlay("skip_charge", 350L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(138.59, 98.0, 420, 0, harmonic = 0.40f, gain = 0.72f, softWave = true),
                ToneSpec(207.65, 130.81, 380, 55, harmonic = 0.28f, gain = 0.46f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playSkipImpact(eventKey: String? = null) {
        if (!canPlay("skip_impact", 350L, eventKey)) return
        val vol = effectiveVolume(0.54f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(120.0, 44.0, 260, 0, harmonic = 0.36f, gain = 0.92f, softWave = true),
                ToneSpec(293.66, 110.0, 210, 0, harmonic = 0.45f, gain = 0.62f),
                ToneSpec(174.61, 82.41, 300, 35, harmonic = 0.32f, gain = 0.48f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playSkipConfirm(eventKey: String? = null) {
        if (!canPlay("skip_confirm", 350L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(261.63, 220.0, 210, 0, harmonic = 0.26f, gain = 0.58f),
                ToneSpec(196.0, 146.83, 290, 95, harmonic = 0.28f, gain = 0.56f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playSkipDissipate(eventKey: String? = null) {
        if (!canPlay("skip_dissipate", 350L, eventKey)) return
        val vol = effectiveVolume(0.24f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(329.63, 196.0, 340, 0, harmonic = 0.14f, gain = 0.48f, softWave = true)
            ),
            volume = vol
        )
    }

    // ---------------- REVERSA (3 FASES MODERADAS) ----------------

    fun playReverseAppear(eventKey: String? = null) {
        if (!canPlay("rev_appear", 350L, eventKey)) return
        val vol = effectiveVolume(0.24f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(220.0, 329.63, 150, 0, harmonic = 0.18f, gain = 0.55f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playReverseCharge(color: CardColor? = null, eventKey: String? = null) {
        if (!canPlay("rev_charge", 350L, eventKey)) return
        val vol = effectiveVolume(0.24f)
        if (vol <= 0f) return
        val root = when (color) {
            CardColor.ROJO -> 329.63
            CardColor.AZUL -> 392.0
            CardColor.VERDE -> 440.0
            CardColor.AMARILLO -> 493.88
            else -> 349.23
        }
        playNotes(
            notes = listOf(
                ToneSpec(root * 0.85, root * 1.15, 190, 0, harmonic = 0.18f, gain = 0.52f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playReverseSpin(eventKey: String? = null) {
        if (!canPlay("rev_spin", 350L, eventKey)) return
        val vol = effectiveVolume(0.28f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(440.0, 293.66, 170, 0, harmonic = 0.18f, gain = 0.55f, softWave = true),
                ToneSpec(329.63, 523.25, 180, 140, harmonic = 0.16f, gain = 0.50f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playReverseConfirm(color: CardColor? = null, eventKey: String? = null) {
        if (!canPlay("rev_confirm", 350L, eventKey)) return
        val vol = effectiveVolume(0.28f)
        if (vol <= 0f) return
        val root = when (color) {
            CardColor.ROJO -> 440.0
            CardColor.AZUL -> 493.88
            CardColor.VERDE -> 523.25
            CardColor.AMARILLO -> 587.33
            else -> 440.0
        }
        playNotes(
            notes = listOf(
                ToneSpec(root, root, 160, 0, harmonic = 0.18f, gain = 0.56f, softWave = true),
                ToneSpec(root * 1.5, root * 1.5, 200, 70, harmonic = 0.14f, gain = 0.44f, softWave = true)
            ),
            volume = vol
        )
    }

    // ---------------- PRISMA 3D DE CAMBIO DE COLOR (5 FASES) ----------------

    fun playPrismAppear(eventKey: String? = null) {
        if (!canPlay("prism_appear", 350L, eventKey)) return
        val vol = effectiveVolume(0.32f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(523.25, 659.25, 220, 0, harmonic = 0.24f, gain = 0.55f),
                ToneSpec(783.99, 1046.5, 280, 65, harmonic = 0.18f, gain = 0.46f)
            ),
            volume = vol
        )
    }

    fun playPrismRotate() {
        if (!canPlay("prism_rotate", 220L)) return
        val vol = effectiveVolume(0.20f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(659.25, 783.99, 120, 0, harmonic = 0.18f, gain = 0.48f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playPrismSelect(color: CardColor) {
        if (!canPlay("prism_select", 90L)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        val freq = when (color) {
            CardColor.ROJO -> 440.0
            CardColor.AZUL -> 523.25
            CardColor.VERDE -> 587.33
            CardColor.AMARILLO -> 659.25
            CardColor.NEGRO -> 329.63
        }
        playNotes(
            notes = listOf(
                ToneSpec(freq, freq * 1.15, 165, 0, harmonic = 0.26f, gain = 0.72f),
                ToneSpec(freq * 1.5, freq * 1.5, 220, 45, harmonic = 0.18f, gain = 0.48f)
            ),
            volume = vol
        )
    }

    fun playPrismTransform(color: CardColor) {
        if (!canPlay("prism_transform", 200L)) return
        val vol = effectiveVolume(0.42f)
        if (vol <= 0f) return
        val root = when (color) {
            CardColor.ROJO -> 392.0
            CardColor.AZUL -> 440.0
            CardColor.VERDE -> 493.88
            CardColor.AMARILLO -> 554.37
            CardColor.NEGRO -> 293.66
        }
        playNotes(
            notes = listOf(
                ToneSpec(root, root * 1.5, 260, 0, harmonic = 0.30f, gain = 0.65f, softWave = true),
                ToneSpec(root * 1.25, root * 2.0, 290, 60, harmonic = 0.22f, gain = 0.52f)
            ),
            volume = vol
        )
    }

    fun playPrismConfirm(color: CardColor) {
        playColorWheelConfirm(color)
    }

    // ---------------- ROTACIÓN DE MAZOS (5 FASES) ----------------

    fun playRotationActivate(eventKey: String? = null) {
        if (!canPlay("rot_activate", 400L, eventKey)) return
        val vol = effectiveVolume(0.42f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(261.63, 392.0, 280, 0, harmonic = 0.28f, gain = 0.62f, softWave = true),
                ToneSpec(392.0, 523.25, 310, 80, harmonic = 0.24f, gain = 0.56f)
            ),
            volume = vol
        )
    }

    fun playRotationLift(eventKey: String? = null) {
        if (!canPlay("rot_lift", 400L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(349.23, 587.33, 240, 0, harmonic = 0.20f, gain = 0.58f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playRotationWhoosh(step: Int = 0) {
        if (!canPlay("rot_whoosh_$step", 140L)) return
        val vol = effectiveVolume(0.30f)
        if (vol <= 0f) return
        val base = 290.0 + (step % 5) * 42.0
        playNotes(
            notes = listOf(
                ToneSpec(base, base * 1.48, 175, 0, harmonic = 0.26f, gain = 0.58f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playRotationArrive(eventKey: String? = null) {
        if (!canPlay("rot_arrive", 350L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(523.25, 392.0, 170, 0, harmonic = 0.22f, gain = 0.60f),
                ToneSpec(659.25, 523.25, 190, 55, harmonic = 0.18f, gain = 0.48f)
            ),
            volume = vol
        )
    }

    fun playRotationConfirm(eventKey: String? = null) {
        if (!canPlay("rot_confirm", 400L, eventKey)) return
        val vol = effectiveVolume(0.46f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(440.0, 440.0, 260, 0, harmonic = 0.24f, gain = 0.62f),
                ToneSpec(554.37, 554.37, 300, 55, harmonic = 0.20f, gain = 0.58f),
                ToneSpec(659.25, 659.25, 360, 110, harmonic = 0.18f, gain = 0.56f),
                ToneSpec(880.0, 880.0, 400, 165, harmonic = 0.14f, gain = 0.44f)
            ),
            volume = vol
        )
    }

    // ---------------- DOMO, CADENAS & RULETA DE HABILIDADES ----------------

    fun playDomeActivate(eventKey: String? = null) {
        if (!canPlay("dome_activate", 500L, eventKey)) return
        val vol = effectiveVolume(0.44f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(329.63, 659.25, 340, 0, harmonic = 0.22f, gain = 0.62f, softWave = true),
                ToneSpec(493.88, 987.77, 380, 90, harmonic = 0.20f, gain = 0.54f),
                ToneSpec(659.25, 659.25, 420, 190, harmonic = 0.18f, gain = 0.46f)
            ),
            volume = vol
        )
    }

    fun playChainsLockSequence(eventKey: String? = null) {
        if (!canPlay("chains_lock", 500L, eventKey)) return
        val vol = effectiveVolume(0.44f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(246.94, 146.83, 120, 0, harmonic = 0.44f, gain = 0.72f),
                ToneSpec(277.18, 164.81, 130, 130, harmonic = 0.44f, gain = 0.75f),
                ToneSpec(220.0, 110.0, 260, 265, harmonic = 0.48f, gain = 0.82f)
            ),
            volume = vol
        )
    }

    fun playRouletteTick(step: Int) {
        if (!canPlay("roulette_tick", 95L)) return
        val vol = effectiveVolume(0.20f)
        if (vol <= 0f) return
        val freq = 540.0 + (step % 5) * 44.0
        playNotes(
            notes = listOf(ToneSpec(freq, freq * 0.92, 36, 0, harmonic = 0.12f, gain = 0.58f, softWave = true)),
            volume = vol
        )
    }

    fun playRouletteLock(eventKey: String? = null) {
        if (!canPlay("roulette_lock", 260L, eventKey)) return
        val vol = effectiveVolume(0.32f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(587.33, 587.33, 140, 0, harmonic = 0.18f, gain = 0.58f, softWave = true),
                ToneSpec(880.0, 880.0, 210, 75, harmonic = 0.16f, gain = 0.52f, softWave = true)
            ),
            volume = vol
        )
    }

    /** Clic metálico individual al cargar cada recámara del tambor (Ruleta Rusa Fase 1). */
    fun playRouletteCylinderLoad(chamberIndex: Int) {
        if (!canPlay("roulette_load", 75L)) return
        val vol = effectiveVolume(0.26f)
        if (vol <= 0f) return
        val baseFreq = 690.0 + (chamberIndex % 8) * 32.0
        playNotes(
            notes = listOf(
                ToneSpec(baseFreq, baseFreq * 0.62, 34, 0, harmonic = 0.36f, gain = 0.72f),
                ToneSpec(1320.0, 920.0, 20, 12, harmonic = 0.22f, gain = 0.45f)
            ),
            volume = vol
        )
    }

    /** Cierre seco del tambor seguido de giro breve de aleatorización. */
    fun playRouletteChamberSpin(eventKey: String? = null) {
        if (!canPlay("roulette_spin_cin", 320L, eventKey)) return
        val vol = effectiveVolume(0.32f)
        if (vol <= 0f) return
        val ticks = (0 until 7).map { i ->
            ToneSpec(
                freqStart = 820.0 - i * 48.0,
                freqEnd = 600.0 - i * 38.0,
                durationMs = 26,
                delayMs = i * (36 + i * 6),
                harmonic = 0.28f,
                gain = 0.55f
            )
        }
        playNotes(
            notes = listOf(
                ToneSpec(240.0, 140.0, 60, 0, harmonic = 0.42f, gain = 0.80f)
            ) + ticks,
            volume = vol
        )
    }

    /** Latido grave de suspenso justo antes de accionar el gatillo. */
    fun playRouletteSuspenseBeat(eventKey: String? = null) {
        if (!canPlay("roulette_suspense", 350L, eventKey)) return
        val vol = effectiveVolume(0.30f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(98.0, 64.0, 120, 0, harmonic = 0.14f, gain = 0.82f, softWave = true),
                ToneSpec(88.0, 56.0, 160, 180, harmonic = 0.12f, gain = 0.72f, softWave = true)
            ),
            volume = vol
        )
    }

    /** Respiración metálica/acorde suave cuando la recámara está vacía. */
    fun playRouletteDryRelief(eventKey: String? = null) {
        if (!canPlay("roulette_relief", 280L, eventKey)) return
        val vol = effectiveVolume(0.26f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(940.0, 420.0, 34, 0, harmonic = 0.30f, gain = 0.70f),
                ToneSpec(329.63, 392.0, 220, 75, harmonic = 0.16f, gain = 0.44f, softWave = true)
            ),
            volume = vol
        )
    }

    /** Sonido mecánico metálico al amartillar el percutor antes de la pausa de silencio. */
    fun playRouletteHammerCock(eventKey: String? = null) {
        if (!canPlay("roulette_hammer", 320L, eventKey)) return
        val vol = effectiveVolume(0.32f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(420.0, 260.0, 42, 0, harmonic = 0.38f, gain = 0.78f),
                ToneSpec(1180.0, 740.0, 28, 86, harmonic = 0.42f, gain = 0.85f)
            ),
            volume = vol
        )
    }

    /** Disparo en seco del gatillo sobre una recámara vacía. */
    fun playRouletteTriggerClick(eventKey: String? = null) {
        if (!canPlay("roulette_trigger", 280L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(1520.0, 560.0, 24, 0, harmonic = 0.45f, gain = 0.92f),
                ToneSpec(360.0, 190.0, 40, 20, harmonic = 0.28f, gain = 0.65f)
            ),
            volume = vol
        )
    }

    /** Transición atmosférica discreta al pasar al siguiente participante. */
    fun playRouletteTurnShift(eventKey: String? = null) {
        if (!canPlay("roulette_shift", 260L, eventKey)) return
        val vol = effectiveVolume(0.20f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(196.0, 146.83, 180, 0, harmonic = 0.14f, gain = 0.56f, softWave = true)
            ),
            volume = vol
        )
    }

    /** Liberación del pestillo metálico al abrir el tambor lateral del revólver. */
    fun playRouletteDrumOpen(eventKey: String? = null) {
        if (!canPlay("roulette_drum_open", 280L, eventKey)) return
        val vol = effectiveVolume(0.28f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(880.0, 520.0, 32, 0, harmonic = 0.35f, gain = 0.72f),
                ToneSpec(320.0, 440.0, 75, 42, harmonic = 0.24f, gain = 0.55f)
            ),
            volume = vol
        )
    }

    /** Cierre pesado y preciso del tambor dentro del armazón de acero. */
    fun playRouletteDrumClose(eventKey: String? = null) {
        if (!canPlay("roulette_drum_close", 280L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(290.0, 130.0, 58, 0, harmonic = 0.44f, gain = 0.88f),
                ToneSpec(1260.0, 680.0, 26, 22, harmonic = 0.36f, gain = 0.68f)
            ),
            volume = vol
        )
    }

    /** Roce metálico sutil cuando el personaje toma el revólver de la mesa. */
    fun playRoulettePickup(eventKey: String? = null) {
        if (!canPlay("roulette_pickup", 260L, eventKey)) return
        val vol = effectiveVolume(0.24f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(240.0, 310.0, 52, 0, harmonic = 0.22f, gain = 0.52f, softWave = true),
                ToneSpec(640.0, 480.0, 28, 60, harmonic = 0.30f, gain = 0.46f)
            ),
            volume = vol
        )
    }

    fun playSkillPreviewTap(skillId: SkillId) {
        playGenericSkillPresentation(skillId, eventKey = null)
    }

    // ---------------- OJO DE SENU — VUELO DEL ÁGUILA ----------------

    /** Entrada aérea suave cuando Senu aparece sobre la mesa. */
    fun playEagleAppear(eventKey: String? = null) {
        if (!canPlay("senu_appear", 420L, eventKey)) return
        val vol = effectiveVolume(0.28f)
        if (vol <= 0f) return
        playEagleWingBurst(durationMs = 460, volume = vol, flaps = 2, pitchFactor = 1.08f, rising = true)
    }

    /** Aleteo aireado sincronizado con el vuelo de Senu entre asientos. */
    fun playEagleWingWhoosh(eventKey: String? = null) {
        if (!canPlay("senu_wing", 300L, eventKey)) return
        val vol = effectiveVolume(0.30f)
        if (vol <= 0f) return
        playEagleWingBurst(durationMs = 520, volume = vol, flaps = 3, pitchFactor = 0.96f, rising = false)
    }

    /**
     * Chillido reconocible de águila (barrido descendente con vibrato orgánico y
     * ligera aspereza de ave rapaz), controlado para no sonar estridente ni repetitivo.
     */
    fun playEagleRaptorCall(eventKey: String? = null) {
        if (!canPlay("senu_call", 900L, eventKey)) return
        val vol = effectiveVolume(0.27f)
        if (vol <= 0f) return
        playEagleScreech(volume = vol)
    }

    /** Descenso, aterrizaje y sujeción firme de 2 cartas en las garras de Senu. */
    fun playEagleLandAndGrab(eventKey: String? = null) {
        if (!canPlay("senu_grab", 320L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(175.0, 82.0, 140, 0, harmonic = 0.28f, gain = 0.48f, softWave = true),
                ToneSpec(580.0, 410.0, 72, 105, harmonic = 0.20f, gain = 0.56f),
                ToneSpec(690.0, 470.0, 68, 175, harmonic = 0.18f, gain = 0.52f)
            ),
            volume = vol
        )
    }

    /** Depósito de cartas, despegue y aleteo final mientras Senu se aleja. */
    fun playEagleDeliverAndExit(eventKey: String? = null) {
        if (!canPlay("senu_exit", 420L, eventKey)) return
        val vol = effectiveVolume(0.30f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(520.0, 650.0, 105, 0, harmonic = 0.16f, gain = 0.42f, softWave = true),
                ToneSpec(430.0, 520.0, 90, 85, harmonic = 0.14f, gain = 0.34f, softWave = true)
            ),
            volume = vol
        )
        playEagleWingBurst(durationMs = 680, volume = vol * 0.9f, flaps = 3, pitchFactor = 0.88f, rising = false, delayMs = 95L)
    }

    // ---------------- SELECTOR CIRCULAR & ESTÁNDAR DE HABILIDADES ----------------

    /** Selección directa sobre la rueda circular / prisma de 4 colores. */
    fun playColorWheelSelect(color: CardColor) {
        playPrismSelect(color)
    }

    /** Confirmación al elegir un color en la rueda circular / prisma. */
    fun playColorWheelConfirm(color: CardColor) {
        if (!canPlay("wheel_confirm", 180L)) return
        val vol = effectiveVolume(0.44f)
        if (vol <= 0f) return
        val root = when (color) {
            CardColor.ROJO -> 440.0
            CardColor.AZUL -> 493.88
            CardColor.VERDE -> 523.25
            CardColor.AMARILLO -> 587.33
            CardColor.NEGRO -> 392.0
        }
        playNotes(
            notes = listOf(
                ToneSpec(root, root, 230, 0, harmonic = 0.24f, gain = 0.65f),
                ToneSpec(root * 1.5, root * 1.5, 310, 60, harmonic = 0.20f, gain = 0.55f)
            ),
            volume = vol
        )
    }

    /** Sonido breve de resolución para notificaciones superiores de habilidades instantáneas. */
    fun playInstantSkillResolution(skillId: SkillId, eventKey: String? = null) {
        if (!canPlay("instant_resolve_${skillId.name}", 400L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        val root = when (skillId) {
            SkillId.BUSQUEDA_COLORIDA -> 659.25
            SkillId.DIVIDE_Y_VENCERAS -> 523.25
            SkillId.ROTACION_DE_MAZOS -> 493.88
            SkillId.EQUILIBRIO_PERFECTO -> 587.33
            SkillId.CADENAS_PERPETUAS -> 293.66
            else -> 554.37
        }
        playNotes(
            notes = listOf(
                ToneSpec(root, root, 180, 0, harmonic = 0.22f, gain = 0.58f),
                ToneSpec(root * 1.25, root * 1.33, 240, 80, harmonic = 0.16f, gain = 0.50f)
            ),
            volume = vol
        )
    }

    /**
     * Composición sonora diferenciada por identidad para las 23 habilidades de ARCANA.
     */
    fun playGenericSkillPresentation(skillId: SkillId, eventKey: String? = null) {
        if (!canPlay("generic_pres_${skillId.name}", 320L, eventKey)) return
        val vol = effectiveVolume(0.40f)
        if (vol <= 0f) return
        val notes = when (skillId) {
            SkillId.VINCULO_DE_SANGRE -> listOf(
                ToneSpec(110.0, 98.0, 380, 0, harmonic = 0.42f, gain = 0.72f, softWave = true),
                ToneSpec(164.81, 146.83, 340, 70, harmonic = 0.34f, gain = 0.52f, softWave = true)
            )
            SkillId.BUSQUEDA_COLORIDA -> listOf(
                ToneSpec(587.33, 783.99, 200, 0, harmonic = 0.26f, gain = 0.65f),
                ToneSpec(880.0, 1174.66, 260, 85, harmonic = 0.20f, gain = 0.54f)
            )
            SkillId.ROTACION_DE_MAZOS -> listOf(
                ToneSpec(329.63, 493.88, 220, 0, harmonic = 0.24f, gain = 0.58f, softWave = true),
                ToneSpec(493.88, 659.25, 250, 100, harmonic = 0.22f, gain = 0.55f, softWave = true),
                ToneSpec(659.25, 392.0, 220, 200, harmonic = 0.18f, gain = 0.45f, softWave = true)
            )
            SkillId.DIVIDE_Y_VENCERAS -> listOf(
                ToneSpec(523.25, 261.63, 190, 0, harmonic = 0.30f, gain = 0.65f),
                ToneSpec(659.25, 329.63, 210, 90, harmonic = 0.24f, gain = 0.52f)
            )
            SkillId.OJO_DE_SENU -> listOf(
                ToneSpec(698.46, 783.99, 280, 0, harmonic = 0.18f, gain = 0.55f, softWave = true),
                ToneSpec(1046.5, 987.77, 360, 95, harmonic = 0.14f, gain = 0.45f, softWave = true)
            )
            SkillId.BAJO_CERO -> listOf(
                ToneSpec(880.0, 1318.5, 240, 0, harmonic = 0.14f, gain = 0.52f),
                ToneSpec(1174.66, 1567.98, 310, 80, harmonic = 0.12f, gain = 0.46f)
            )
            SkillId.MALA_SELECCION -> listOf(
                ToneSpec(311.13, 261.63, 220, 0, harmonic = 0.34f, gain = 0.60f),
                ToneSpec(233.08, 185.0, 280, 110, harmonic = 0.30f, gain = 0.50f, softWave = true)
            )
            SkillId.COLOR_PROHIBIDO -> emptyList() // Replaced by dedicated 10-cue forbidden sequence below
            SkillId.MEZCLA_IMPERFECTA -> listOf(
                ToneSpec(392.0, 523.25, 130, 0, harmonic = 0.22f, gain = 0.54f),
                ToneSpec(493.88, 349.23, 130, 75, harmonic = 0.22f, gain = 0.52f),
                ToneSpec(587.33, 440.0, 180, 150, harmonic = 0.20f, gain = 0.48f)
            )
            SkillId.DALTONISMO_GLOBAL -> listOf(
                ToneSpec(440.0, 466.16, 280, 0, harmonic = 0.20f, gain = 0.50f, softWave = true),
                ToneSpec(659.25, 622.25, 320, 90, harmonic = 0.16f, gain = 0.45f, softWave = true)
            )
            SkillId.MALDICION_DEL_MENDIGO -> listOf(
                ToneSpec(220.0, 196.0, 280, 0, harmonic = 0.36f, gain = 0.58f, softWave = true),
                ToneSpec(174.61, 130.81, 340, 120, harmonic = 0.34f, gain = 0.54f, softWave = true)
            )
            SkillId.RULETA_RUSA -> listOf(
                ToneSpec(523.25, 392.0, 70, 0, harmonic = 0.40f, gain = 0.64f),
                ToneSpec(440.0, 329.63, 70, 95, harmonic = 0.40f, gain = 0.64f),
                ToneSpec(146.83, 82.41, 240, 200, harmonic = 0.32f, gain = 0.72f)
            )
            SkillId.EL_ULTIMO -> listOf(
                ToneSpec(587.33, 880.0, 150, 0, harmonic = 0.26f, gain = 0.66f),
                ToneSpec(783.99, 1046.5, 220, 95, harmonic = 0.24f, gain = 0.66f)
            )
            SkillId.QUIEN_DA_MAS -> listOf(
                ToneSpec(349.23, 523.25, 160, 0, harmonic = 0.26f, gain = 0.58f),
                ToneSpec(440.0, 659.25, 180, 80, harmonic = 0.24f, gain = 0.58f),
                ToneSpec(587.33, 783.99, 260, 165, harmonic = 0.22f, gain = 0.60f)
            )
            SkillId.LA_ULTIMA_MENTIRA -> listOf(
                ToneSpec(329.63, 311.13, 250, 0, harmonic = 0.28f, gain = 0.55f, softWave = true),
                ToneSpec(466.16, 440.0, 290, 110, harmonic = 0.22f, gain = 0.48f, softWave = true)
            )
            SkillId.JUICIO_FINAL -> listOf(
                ToneSpec(146.83, 146.83, 420, 0, harmonic = 0.40f, gain = 0.75f, softWave = true),
                ToneSpec(220.0, 220.0, 420, 80, harmonic = 0.34f, gain = 0.58f),
                ToneSpec(293.66, 261.63, 460, 160, harmonic = 0.28f, gain = 0.52f)
            )
            SkillId.DOMO_IMPENETRABLE -> listOf(
                ToneSpec(329.63, 659.25, 300, 0, harmonic = 0.22f, gain = 0.62f, softWave = true),
                ToneSpec(493.88, 987.77, 360, 85, harmonic = 0.20f, gain = 0.54f)
            )
            SkillId.GOLPE_EN_CADENA -> listOf(
                ToneSpec(220.0, 146.83, 160, 0, harmonic = 0.38f, gain = 0.70f),
                ToneSpec(261.63, 174.61, 160, 95, harmonic = 0.38f, gain = 0.72f),
                ToneSpec(329.63, 196.0, 220, 190, harmonic = 0.40f, gain = 0.76f)
            )
            SkillId.EL_MAS_AMADO -> listOf(
                ToneSpec(523.25, 659.25, 260, 0, harmonic = 0.20f, gain = 0.56f),
                ToneSpec(659.25, 783.99, 280, 90, harmonic = 0.18f, gain = 0.54f),
                ToneSpec(783.99, 1046.5, 360, 180, harmonic = 0.16f, gain = 0.52f)
            )
            SkillId.MALA_FORTUNA -> listOf(
                ToneSpec(233.08, 174.61, 280, 0, harmonic = 0.36f, gain = 0.64f, softWave = true),
                ToneSpec(185.0, 123.47, 360, 125, harmonic = 0.34f, gain = 0.58f, softWave = true)
            )
            SkillId.CADENAS_PERPETUAS -> listOf(
                ToneSpec(246.94, 146.83, 120, 0, harmonic = 0.44f, gain = 0.70f),
                ToneSpec(220.0, 110.0, 240, 125, harmonic = 0.46f, gain = 0.76f)
            )
            SkillId.EQUILIBRIO_PERFECTO -> listOf(
                ToneSpec(440.0, 440.0, 240, 0, harmonic = 0.22f, gain = 0.56f),
                ToneSpec(554.37, 554.37, 260, 75, harmonic = 0.18f, gain = 0.52f),
                ToneSpec(659.25, 659.25, 320, 150, harmonic = 0.16f, gain = 0.48f)
            )
            SkillId.EPIDEMIA -> listOf(
                ToneSpec(174.61, 155.56, 300, 0, harmonic = 0.38f, gain = 0.60f, softWave = true),
                ToneSpec(233.08, 185.0, 340, 110, harmonic = 0.34f, gain = 0.52f, softWave = true)
            )
            SkillId.SACRIFICIO -> listOf(
                ToneSpec(146.83, 110.0, 340, 0, harmonic = 0.42f, gain = 0.68f, softWave = true),
                ToneSpec(220.0, 164.81, 300, 95, harmonic = 0.36f, gain = 0.62f, softWave = true),
                ToneSpec(261.63, 196.0, 380, 185, harmonic = 0.30f, gain = 0.56f, softWave = true)
            )
        }
        playNotes(notes = notes, volume = vol)
    }

    // ---------------- SYNTHESIS ENGINE ----------------

    private data class ToneSpec(
        val freqStart: Double,
        val freqEnd: Double,
        val durationMs: Int,
        val delayMs: Int = 0,
        val harmonic: Float = 0.20f,
        val gain: Float = 0.6f,
        val softWave: Boolean = false
    )

    private fun playNotes(notes: List<ToneSpec>, volume: Float) {
        if (notes.isEmpty() || volume <= 0f) return
        scope.launch {
            runCatching {
                val totalMs = notes.maxOf { it.delayMs + it.durationMs } + 30
                val totalSamples = ((sampleRate * totalMs) / 1000).coerceIn(256, sampleRate * 2)
                val mix = FloatArray(totalSamples)

                for (n in notes) {
                    val startSample = (sampleRate * n.delayMs) / 1000
                    val count = (sampleRate * n.durationMs) / 1000
                    if (count <= 0) continue
                    var phase = 0.0
                    val attack = (count * (if (n.softWave) 0.16f else 0.05f)).coerceAtLeast(12f)
                    for (i in 0 until count) {
                        val idx = startSample + i
                        if (idx >= totalSamples) break
                        val u = i.toFloat() / count.toFloat()
                        val env = if (i < attack) {
                            i / attack
                        } else {
                            val d = (i - attack) / (count - attack).coerceAtLeast(1f)
                            exp((-d * (if (n.softWave) 2.9 else 4.2)).toDouble()).toFloat()
                        }
                        val freq = n.freqStart + (n.freqEnd - n.freqStart) * u
                        phase += (2.0 * PI * freq) / sampleRate
                        val fundamental = sin(phase)
                        val overtone = sin(phase * 2.0) * n.harmonic + sin(phase * 3.0) * (n.harmonic * 0.25f)
                        mix[idx] += ((fundamental + overtone).toFloat() * env * n.gain)
                    }
                }

                // Soft peak normalization so chords never clip or sound strident
                var peak = 0.001f
                for (s in mix) {
                    val a = kotlin.math.abs(s)
                    if (a > peak) peak = a
                }
                val norm = (0.72f / maxOf(1.0f, peak)) * volume
                val pcm = ShortArray(totalSamples) { i ->
                    (mix[i] * norm * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                activeTracks += track
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(totalMs.toLong() + 120L)
                activeTracks -= track
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    /**
     * Síntesis PCM dedicada para el chillido de águila:
     * contorno en 2 fases (ataque agudo y caída tensa con vibrato rápido y soplo filtrado).
     */
    private fun playEagleScreech(volume: Float) {
        scope.launch {
            runCatching {
                val totalMs = 740
                val totalSamples = ((sampleRate * totalMs) / 1000).coerceIn(1024, sampleRate * 2)
                val mix = FloatArray(totalSamples)
                val rng = kotlin.random.Random(System.nanoTime())
                var phase = 0.0
                var lp1 = 0f
                var lp2 = 0f

                for (i in 0 until totalSamples) {
                    val t = i.toFloat() / sampleRate.toFloat()
                    val u = i.toFloat() / totalSamples.toFloat()
                    // Classic eagle screech contour: sharp upward hook -> high piercing plateau -> descending cry
                    val baseFreq = when {
                        u < 0.10f -> 2050.0 + (2880.0 - 2050.0) * (u / 0.10f)
                        u < 0.36f -> 2880.0 - (2880.0 - 2480.0) * ((u - 0.10f) / 0.26f)
                        else -> 2480.0 - (2480.0 - 1290.0) * ((u - 0.36f) / 0.64f)
                    }
                    // Organic syrinx vibrato + subtle pitch rasp
                    val vibrato = sin(2.0 * PI * 31.0 * t) * (36.0 + 26.0 * u)
                    val flutter = sin(2.0 * PI * 112.0 * t) * 14.0
                    val freq = (baseFreq + vibrato + flutter).coerceAtLeast(800.0)
                    phase += (2.0 * PI * freq) / sampleRate

                    // Asymmetric envelope with quick attack and smooth tail so it never clips
                    val env = when {
                        u < 0.07f -> u / 0.07f
                        u < 0.28f -> 0.92f + 0.08f * sin(PI * ((u - 0.07f) / 0.21f)).toFloat()
                        else -> exp((-2.7 * ((u - 0.28f) / 0.72f)).toDouble()).toFloat() * 0.95f
                    }

                    // Filtered breath noise blended lightly for authentic raptor rasp
                    val white = rng.nextFloat() * 2f - 1f
                    lp1 += 0.24f * (white - lp1)
                    lp2 += 0.07f * (lp1 - lp2)
                    val bandAir = (lp1 - lp2) * 0.42f

                    // Warmer harmonic weighting (avoid harsh square-like piercing)
                    val voice = (
                        sin(phase) * 0.62 +
                            sin(phase * 2.0) * 0.22 +
                            sin(phase * 3.0) * 0.07
                        ).toFloat()
                    mix[i] = (voice + bandAir * 0.35f) * env
                }

                // Gentle low-pass smoothing to tame digital edge
                var prev = 0f
                for (i in mix.indices) {
                    prev += 0.46f * (mix[i] - prev)
                    mix[i] = prev
                }
                playNormalizedMix(mix, volume, totalMs)
            }
        }
    }

    /** Ráfaga aireada de aleteos de ave grande (ruido filtrado modulado por pulso de ala). */
    private fun playEagleWingBurst(
        durationMs: Int,
        volume: Float,
        flaps: Int,
        pitchFactor: Float,
        rising: Boolean,
        delayMs: Long = 0L
    ) {
        scope.launch {
            if (delayMs > 0L) delay(delayMs)
            runCatching {
                val totalSamples = ((sampleRate * durationMs) / 1000).coerceIn(512, sampleRate * 2)
                val mix = FloatArray(totalSamples)
                val rng = kotlin.random.Random(System.nanoTime())
                var lpA = 0f
                var lpB = 0f
                var subPhase = 0.0

                for (i in 0 until totalSamples) {
                    val u = i.toFloat() / totalSamples.toFloat()
                    val overallEnv = if (rising) {
                        (u * 1.4f).coerceAtMost(1f) * (1f - ((u - 0.72f).coerceAtLeast(0f) / 0.28f)).coerceIn(0f, 1f)
                    } else {
                        (1f - (u * 0.62f)).coerceIn(0.2f, 1f) * sin(PI * u).toFloat().coerceAtLeast(0f)
                    }
                    // Repeated wingbeat envelope
                    val beatPhase = (u * flaps) % 1f
                    val beatEnv = sin(PI * beatPhase).toFloat().let { it * it }
                    val alphaHi = (0.14f + 0.14f * beatEnv) * pitchFactor.coerceIn(0.6f, 1.4f)
                    val white = rng.nextFloat() * 2f - 1f
                    lpA += alphaHi.coerceIn(0.05f, 0.45f) * (white - lpA)
                    lpB += 0.03f * (lpA - lpB)
                    val whoosh = (lpA - lpB) * 1.65f

                    val thumpFreq = (95.0 + 42.0 * beatEnv) * pitchFactor
                    subPhase += (2.0 * PI * thumpFreq) / sampleRate
                    val airThump = sin(subPhase).toFloat() * 0.18f * beatEnv

                    mix[i] = (whoosh + airThump) * beatEnv * overallEnv
                }
                playNormalizedMix(mix, volume, durationMs)
            }
        }
    }

    private suspend fun playNormalizedMix(mix: FloatArray, volume: Float, totalMs: Int) {
        var peak = 0.001f
        for (s in mix) {
            val a = kotlin.math.abs(s)
            if (a > peak) peak = a
        }
        val norm = (0.70f / maxOf(0.85f, peak)) * volume
        val pcm = ShortArray(mix.size) { i ->
            (mix[i] * norm * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        activeTracks += track
        track.write(pcm, 0, pcm.size)
        track.play()
        delay(totalMs.toLong() + 120L)
        activeTracks -= track
        runCatching { track.stop() }
        runCatching { track.release() }
    }

    // ---------------- MEZCLA IMPERFECTA ----------------

    /** 1. Todas las manos convergen simultáneamente al centro. */
    fun playMezclaGather(eventKey: String? = null) {
        if (!canPlay("mezcla_gather", 320L, eventKey)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        playEagleWingBurst(durationMs = 460, volume = vol * 0.9f, flaps = 2, pitchFactor = 1.15f, rising = true)
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 293.66, freqEnd = 440.0, durationMs = 280, delayMs = 40, harmonic = 0.24f, gain = 0.52f, softWave = true),
                ToneSpec(freqStart = 349.23, freqEnd = 523.25, durationMs = 240, delayMs = 150, harmonic = 0.20f, gain = 0.45f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 2. Ráfaga mágica de cartas barajándose en el centro. */
    fun playMezclaShuffle(eventKey: String? = null) {
        if (!canPlay("mezcla_shuffle", 450L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        playEagleWingBurst(durationMs = 820, volume = vol * 0.78f, flaps = 5, pitchFactor = 1.32f, rising = true)
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 440.0, freqEnd = 493.88, durationMs = 110, delayMs = 0, harmonic = 0.22f, gain = 0.42f, softWave = true),
                ToneSpec(freqStart = 523.25, freqEnd = 587.33, durationMs = 110, delayMs = 180, harmonic = 0.22f, gain = 0.44f, softWave = true),
                ToneSpec(freqStart = 493.88, freqEnd = 659.25, durationMs = 120, delayMs = 360, harmonic = 0.24f, gain = 0.46f, softWave = true),
                ToneSpec(freqStart = 587.33, freqEnd = 783.99, durationMs = 160, delayMs = 540, harmonic = 0.26f, gain = 0.52f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 3. Redistribución aleatoria desde el centro hacia cada asiento. */
    fun playMezclaRedistribute(eventKey: String? = null) {
        if (!canPlay("mezcla_redist", 350L, eventKey)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        playEagleWingBurst(durationMs = 520, volume = vol * 0.85f, flaps = 3, pitchFactor = 1.05f, rising = false)
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 659.25, freqEnd = 523.25, durationMs = 200, delayMs = 0, harmonic = 0.20f, gain = 0.54f),
                ToneSpec(freqStart = 587.33, freqEnd = 783.99, durationMs = 260, delayMs = 140, harmonic = 0.24f, gain = 0.58f)
            ),
            volume = vol
        )
    }

    // ---------------- BAJO CERO ----------------

    /** Congelación glacial: ráfaga helada + cristales agudos al impactar al afectado. */
    fun playBajoCeroFreeze(eventKey: String? = null) {
        if (!canPlay("bajo_cero_freeze", 450L, eventKey)) return
        val vol = effectiveVolume(0.42f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 1174.66, freqEnd = 1760.0, durationMs = 260, delayMs = 0, harmonic = 0.14f, gain = 0.58f, softWave = true),
                ToneSpec(freqStart = 1567.98, freqEnd = 2093.0, durationMs = 310, delayMs = 150, harmonic = 0.12f, gain = 0.52f),
                ToneSpec(freqStart = 880.0, freqEnd = 523.25, durationMs = 380, delayMs = 360, harmonic = 0.18f, gain = 0.46f, softWave = true),
                ToneSpec(freqStart = 1396.91, freqEnd = 1975.53, durationMs = 280, delayMs = 420, harmonic = 0.10f, gain = 0.48f)
            ),
            volume = vol
        )
    }

    /** Sonido cristalino de hielo quebrándose y liberando al personaje al terminar Bajo Cero. */
    fun playBajoCeroThaw(eventKey: String? = null) {
        if (!canPlay("bajo_cero_thaw", 500L, eventKey)) return
        val vol = effectiveVolume(0.40f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                // Grieta inicial fina y aguda
                ToneSpec(freqStart = 2140.0, freqEnd = 1480.0, durationMs = 46, delayMs = 0, harmonic = 0.28f, gain = 0.68f),
                ToneSpec(freqStart = 1860.0, freqEnd = 1220.0, durationMs = 38, delayMs = 70, harmonic = 0.30f, gain = 0.60f),
                // Ruptura escalonada de escarcha
                ToneSpec(freqStart = 2420.0, freqEnd = 980.0, durationMs = 78, delayMs = 140, harmonic = 0.34f, gain = 0.72f),
                // Chispas de fragmentos cayendo y brisa de liberación
                ToneSpec(freqStart = 1660.0, freqEnd = 2280.0, durationMs = 110, delayMs = 210, harmonic = 0.14f, gain = 0.36f, softWave = true),
                ToneSpec(freqStart = 1320.0, freqEnd = 1760.0, durationMs = 140, delayMs = 270, harmonic = 0.12f, gain = 0.32f, softWave = true),
                ToneSpec(freqStart = 587.33, freqEnd = 880.0, durationMs = 260, delayMs = 260, harmonic = 0.16f, gain = 0.34f, softWave = true)
            ),
            volume = vol
        )
    }

    // ---------------- DALTONISMO GLOBAL ----------------

    /** 1. Aparición de la rueda cromática de los 4 colores. */
    fun playDaltonismoAppear(eventKey: String? = null) {
        if (!canPlay("dalt_appear", 400L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 392.0, freqEnd = 493.88, durationMs = 180, delayMs = 0, harmonic = 0.25f, gain = 0.55f),
                ToneSpec(freqStart = 493.88, freqEnd = 587.33, durationMs = 180, delayMs = 70, harmonic = 0.22f, gain = 0.50f),
                ToneSpec(freqStart = 587.33, freqEnd = 739.99, durationMs = 220, delayMs = 140, harmonic = 0.20f, gain = 0.45f)
            ),
            volume = vol
        )
    }

    /** 2. Giro acelerado antes de fundirse los pigmentos. */
    fun playDaltonismoSpin(eventKey: String? = null) {
        if (!canPlay("dalt_spin", 450L, eventKey)) return
        val vol = effectiveVolume(0.30f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 329.63, freqEnd = 659.25, durationMs = 520, delayMs = 0, harmonic = 0.30f, gain = 0.55f, softWave = true),
                ToneSpec(freqStart = 493.88, freqEnd = 987.77, durationMs = 520, delayMs = 40, harmonic = 0.20f, gain = 0.36f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 3. Fusión orgánica de pintura mezclada. */
    fun playDaltonismoMix(eventKey: String? = null) {
        if (!canPlay("dalt_mix", 450L, eventKey)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        playEagleWingBurst(durationMs = 420, volume = vol * 0.72f, flaps = 2, pitchFactor = 0.88f, rising = false)
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 523.25, freqEnd = 349.23, durationMs = 360, delayMs = 0, harmonic = 0.28f, gain = 0.58f, softWave = true),
                ToneSpec(freqStart = 783.99, freqEnd = 466.16, durationMs = 340, delayMs = 60, harmonic = 0.18f, gain = 0.42f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 4. Restauración de los colores reales cuando expira Daltonismo Global. */
    fun playDaltonismoEnd(eventKey: String? = null) {
        if (!canPlay("dalt_end", 600L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 440.0, freqEnd = 523.25, durationMs = 190, delayMs = 0, harmonic = 0.18f, gain = 0.52f),
                ToneSpec(freqStart = 554.37, freqEnd = 659.25, durationMs = 200, delayMs = 95, harmonic = 0.18f, gain = 0.54f),
                ToneSpec(freqStart = 659.25, freqEnd = 880.0, durationMs = 300, delayMs = 190, harmonic = 0.22f, gain = 0.58f)
            ),
            volume = vol
        )
    }

    // ---------------- TRANSICIÓN DE ALMA (TURNO) ----------------

    /** Transición visual silenciosa: se eliminó el sonido agudo de cambio de turno. */
    fun playSoulAppear(eventKey: String? = null) { /* Intencionalmente silencioso */ }

    /** Transición visual silenciosa: se eliminó el sonido agudo de cambio de turno. */
    fun playSoulTravel(eventKey: String? = null) { /* Intencionalmente silencioso */ }

    /** Transición visual silenciosa: se eliminó el sonido agudo de cambio de turno. */
    fun playSoulTransfer(eventKey: String? = null) { /* Intencionalmente silencioso */ }

    // ---------------- BAJO CERO (CARGA Y LANZAMIENTO) ----------------

    fun playBajoCeroCharge(eventKey: String? = null) {
        if (!canPlay("bajo_cero_charge", 450L, eventKey)) return
        val vol = effectiveVolume(0.32f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 392.0, freqEnd = 784.0, durationMs = 260, delayMs = 0, harmonic = 0.24f, gain = 0.48f, softWave = true),
                ToneSpec(freqStart = 1174.66, freqEnd = 1760.0, durationMs = 220, delayMs = 110, harmonic = 0.16f, gain = 0.34f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playBajoCeroLaunch(eventKey: String? = null) {
        if (!canPlay("bajo_cero_launch", 400L, eventKey)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        playEagleWingBurst(durationMs = 280, volume = vol * 0.72f, flaps = 1, pitchFactor = 1.45f, rising = false)
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 1660.0, freqEnd = 620.0, durationMs = 210, delayMs = 0, harmonic = 0.28f, gain = 0.62f)
            ),
            volume = vol
        )
    }

    // ---------------- EPIDEMIA (CADENA DE IMPACTOS) ----------------

    fun playEpidemiaPulse(eventKey: String? = null) {
        if (!canPlay("epidemia_pulse", 400L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 196.0, freqEnd = 146.83, durationMs = 240, delayMs = 0, harmonic = 0.32f, gain = 0.60f, softWave = true),
                ToneSpec(freqStart = 293.66, freqEnd = 220.0, durationMs = 260, delayMs = 90, harmonic = 0.22f, gain = 0.44f, softWave = true)
            ),
            volume = vol
        )
    }

    fun playEpidemiaChainHit(stepIndex: Int, eventKey: String? = null) {
        if (!canPlay("epidemia_hit_$stepIndex", 120L, eventKey)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        val pitchScale = 1.0 + (stepIndex.coerceAtMost(6) * 0.08)
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 260.0 * pitchScale, freqEnd = 135.0 * pitchScale, durationMs = 150, delayMs = 0, harmonic = 0.36f, gain = 0.70f),
                ToneSpec(freqStart = 520.0 * pitchScale, freqEnd = 340.0 * pitchScale, durationMs = 110, delayMs = 30, harmonic = 0.18f, gain = 0.36f)
            ),
            volume = vol
        )
    }

    fun playEpidemiaBlocked(stepIndex: Int, eventKey: String? = null) {
        if (!canPlay("epidemia_block_$stepIndex", 120L, eventKey)) return
        val vol = effectiveVolume(0.30f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 880.0, freqEnd = 1318.5, durationMs = 140, delayMs = 0, harmonic = 0.16f, gain = 0.46f, softWave = true)
            ),
            volume = vol
        )
    }

    // ---------------- IDENTIDAD SONORA DE FANTASÍA OSCURA ----------------

    @Volatile
    private var ambientTrack: AudioTrack? = null

    /** Cancelación, deselección o error táctil: pulso grave descendente suave. */
    fun playCancelCue(eventKey: String? = null) {
        if (!canPlay("ui_cancel", 110L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 246.94, freqEnd = 185.0, durationMs = 115, delayMs = 0, harmonic = 0.22f, gain = 0.62f, softWave = true),
                ToneSpec(freqStart = 185.0, freqEnd = 138.59, durationMs = 140, delayMs = 55, harmonic = 0.16f, gain = 0.50f, softWave = true)
            ),
            volume = vol
        )
    }

    /** Cambio de turno discreto: susurro arcano equilibrado, cálido y nunca estridente. */
    fun playTurnPassCue(eventKey: String? = null) {
        if (!canPlay("turn_pass", 260L, eventKey)) return
        val vol = effectiveVolume(0.24f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 293.66, freqEnd = 349.23, durationMs = 150, delayMs = 0, harmonic = 0.18f, gain = 0.48f, softWave = true),
                ToneSpec(freqStart = 440.0, freqEnd = 493.88, durationMs = 170, delayMs = 55, harmonic = 0.14f, gain = 0.34f, softWave = true)
            ),
            volume = vol
        )
    }

    /** Derrota solemne: acorde menor descendente de fantasía oscura distinto a la victoria. */
    fun playDefeatCue(eventKey: String? = null) {
        if (!canPlay("match_defeat", 1200L, eventKey)) return
        val vol = effectiveVolume(0.56f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 293.66, freqEnd = 277.18, durationMs = 380, delayMs = 0, harmonic = 0.30f, gain = 0.65f, softWave = true),
                ToneSpec(freqStart = 220.0, freqEnd = 196.0, durationMs = 460, delayMs = 160, harmonic = 0.28f, gain = 0.60f, softWave = true),
                ToneSpec(freqStart = 146.83, freqEnd = 110.0, durationMs = 680, delayMs = 320, harmonic = 0.34f, gain = 0.68f, softWave = true)
            ),
            volume = vol
        )
    }

    /** Bloqueo de escudo/Domo: resonancia cristalina metálica diferenciada de la activación. */
    fun playShieldBlockCue(eventKey: String? = null) {
        if (!canPlay("shield_block", 220L, eventKey)) return
        val vol = effectiveVolume(0.46f)
        if (vol <= 0f) return
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 783.99, freqEnd = 1046.50, durationMs = 160, delayMs = 0, harmonic = 0.32f, gain = 0.62f),
                ToneSpec(freqStart = 1318.51, freqEnd = 1174.66, durationMs = 290, delayMs = 28, harmonic = 0.22f, gain = 0.48f, softWave = true),
                ToneSpec(freqStart = 392.0, freqEnd = 293.66, durationMs = 190, delayMs = 0, harmonic = 0.26f, gain = 0.40f)
            ),
            volume = vol
        )
    }

    /** Clic sutil de interfaz medieval (ajustes, pestañas y confirmación ligera). */
    fun playUiTapCue(eventKey: String? = null) {
        if (!canPlay("ui_tap", 90L, eventKey)) return
        val vol = effectiveVolume(0.22f)
        if (vol <= 0f) return
        val jitter = 0.96 + (kotlin.random.Random.nextDouble() * 0.08)
        playNotes(
            notes = listOf(
                ToneSpec(freqStart = 520.0 * jitter, freqEnd = 360.0 * jitter, durationMs = 55, delayMs = 0, harmonic = 0.14f, gain = 0.55f, softWave = true)
            ),
            volume = vol
        )
    }

    /**
     * Ambiente continuo de taberna oscura (dron grave armónico sin saltos de bucle),
     * controlado estrictamente por `musicVolume` e independiente de `sfxVolume`.
     */
    fun startAmbient(volume: Float) {
        val targetVol = volume.coerceIn(0f, 0.35f)
        val existing = ambientTrack
        if (existing != null) {
            runCatching { existing.setVolume(targetVol) }
            return
        }
        scope.launch {
            runCatching {
                val ambRate = 16000
                val seconds = 4
                val count = ambRate * seconds
                val pcm = ShortArray(count) { i ->
                    val t = i.toDouble() / ambRate.toDouble()
                    val w1 = sin(2.0 * PI * 73.42 * t) * 0.46    // D2 drone
                    val w2 = sin(2.0 * PI * 110.00 * t) * 0.28   // A2 fifth
                    val w3 = sin(2.0 * PI * 146.83 * t) * 0.14   // D3 soft harmonic
                    val swell = 0.72 + 0.28 * sin(2.0 * PI * (t / seconds.toDouble()))
                    val sample = (w1 + w2 + w3) * swell * 0.45
                    (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(ambRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setLoopPoints(0, pcm.size, -1)
                track.setVolume(targetVol)
                val previous = ambientTrack
                if (previous != null) {
                    runCatching { track.release() }
                } else {
                    ambientTrack = track
                    track.play()
                }
            }
        }
    }

    fun stopAmbient() {
        val track = ambientTrack ?: return
        ambientTrack = null
        runCatching { track.stop() }
        runCatching { track.release() }
    }

    fun stopAll() {
        val snapshot = activeTracks.toList()
        activeTracks.clear()
        snapshot.forEach { t ->
            runCatching { t.stop() }
            runCatching { t.release() }
        }
    }

    // ---------------- COLOR PROHIBIDO (10 CUES DEDICADOS) ----------------

    /** 1. Inicio de activación de Color Prohibido. */
    fun playForbiddenStart(eventKey: String? = null) {
        if (!canPlay("forb_start", 350L, eventKey)) return
        val vol = effectiveVolume(0.38f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(130.81, 110.0, 260, 0, harmonic = 0.36f, gain = 0.65f, softWave = true),
                ToneSpec(196.0, 164.81, 220, 45, harmonic = 0.24f, gain = 0.42f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 2. Invocación grave de magia prohibida. */
    fun playForbiddenInvoke(eventKey: String? = null) {
        if (!canPlay("forb_invoke", 350L, eventKey)) return
        val vol = effectiveVolume(0.46f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(82.41, 73.42, 540, 0, harmonic = 0.44f, gain = 0.78f, softWave = true),
                ToneSpec(123.47, 110.0, 480, 60, harmonic = 0.32f, gain = 0.50f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 3. Aparición cristalina de las runas del círculo mágico. */
    fun playForbiddenRunes(eventKey: String? = null) {
        if (!canPlay("forb_runes", 280L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(587.33, 622.25, 160, 0, harmonic = 0.20f, gain = 0.48f),
                ToneSpec(880.0, 932.33, 180, 95, harmonic = 0.16f, gain = 0.44f),
                ToneSpec(1174.66, 1244.51, 210, 185, harmonic = 0.14f, gain = 0.40f)
            ),
            volume = vol
        )
    }

    /** 4. Acumulación creciente de energía en el núcleo. */
    fun playForbiddenCharge(eventKey: String? = null) {
        if (!canPlay("forb_charge", 320L, eventKey)) return
        val vol = effectiveVolume(0.40f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(146.83, 293.66, 360, 0, harmonic = 0.36f, gain = 0.62f, softWave = true),
                ToneSpec(220.0, 440.0, 320, 45, harmonic = 0.28f, gain = 0.48f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 5. Manifestación del color real prohibido con timbre característico. */
    fun playForbiddenManifestColor(color: CardColor, eventKey: String? = null) {
        if (!canPlay("forb_color", 320L, eventKey)) return
        val vol = effectiveVolume(0.44f)
        if (vol <= 0f) return
        val (f1, f2, harm) = when (color) {
            CardColor.ROJO -> Triple(349.23, 261.63, 0.40f)
            CardColor.AZUL -> Triple(493.88, 392.0, 0.20f)
            CardColor.VERDE -> Triple(392.0, 329.63, 0.26f)
            CardColor.AMARILLO -> Triple(587.33, 440.0, 0.22f)
            CardColor.NEGRO -> Triple(220.0, 164.81, 0.38f)
        }
        playNotes(
            listOf(
                ToneSpec(f1, f2, 340, 0, harmonic = harm, gain = 0.72f),
                ToneSpec(f1 * 1.5, f2 * 1.5, 290, 55, harmonic = harm * 0.65f, gain = 0.46f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 6. Activación del sello mágico de prohibición sobre el núcleo. */
    fun playForbiddenSealGlyph(eventKey: String? = null) {
        if (!canPlay("forb_glyph", 320L, eventKey)) return
        val vol = effectiveVolume(0.50f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(110.0, 55.0, 260, 0, harmonic = 0.42f, gain = 0.90f, softWave = true),
                ToneSpec(311.13, 246.94, 340, 25, harmonic = 0.34f, gain = 0.56f),
                ToneSpec(622.25, 493.88, 280, 55, harmonic = 0.22f, gain = 0.38f)
            ),
            volume = vol
        )
    }

    /** 7. Propagación de la onda elíptica sobre la mesa. */
    fun playForbiddenWavePropagate(eventKey: String? = null) {
        if (!canPlay("forb_wave", 350L, eventKey)) return
        val vol = effectiveVolume(0.36f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(196.0, 98.0, 420, 0, harmonic = 0.32f, gain = 0.66f, softWave = true),
                ToneSpec(392.0, 220.0, 360, 75, harmonic = 0.24f, gain = 0.44f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 8. Aplicación del sello sobre las cartas afectadas. */
    fun playForbiddenSealApply(eventKey: String? = null) {
        if (!canPlay("forb_apply", 320L, eventKey)) return
        val vol = effectiveVolume(0.34f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(466.16, 369.99, 190, 0, harmonic = 0.26f, gain = 0.56f),
                ToneSpec(293.66, 233.08, 240, 70, harmonic = 0.28f, gain = 0.48f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 9. Impacto grave de resolución cuando el círculo se contrae y sella. */
    fun playForbiddenResolve(eventKey: String? = null) {
        if (!canPlay("forb_resolve", 400L, eventKey)) return
        val vol = effectiveVolume(0.52f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(164.81, 329.63, 180, 0, harmonic = 0.30f, gain = 0.52f, softWave = true),
                ToneSpec(98.0, 49.0, 360, 140, harmonic = 0.44f, gain = 0.92f, softWave = true),
                ToneSpec(246.94, 196.0, 440, 160, harmonic = 0.26f, gain = 0.50f, softWave = true)
            ),
            volume = vol
        )
    }

    /** 10. Desvanecimiento ambiental suave hacia el sello de mesa. */
    fun playForbiddenFade(eventKey: String? = null) {
        if (!canPlay("forb_fade", 350L, eventKey)) return
        val vol = effectiveVolume(0.24f)
        if (vol <= 0f) return
        playNotes(
            listOf(
                ToneSpec(293.66, 146.83, 460, 0, harmonic = 0.18f, gain = 0.46f, softWave = true)
            ),
            volume = vol
        )
    }

    fun release() {
        stopAmbient()
        stopAll()
        scope.cancel()
    }
}
