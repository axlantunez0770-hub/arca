package com.example.arcana.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.R
import com.example.arcana.data.AudioSettings
import com.example.arcana.data.SkillId

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class ArcanaSfx {
    SHUFFLE,
    DEAL,
    DRAW,
    PLAY_CARD,
    TABLE_HIT,
    DISCARD,
    SWAP,
    PENALTY,
    SKILL_ACTIVATE,
    SKILL_REVEAL,
    SELECT,
    CONFIRM,
    COLOR_CHANGE,
    REVERSE,
    EFFECT_EXPIRE,
    DOME_SHIELD,
    COMPLETE,
    ROULETTE_CLICK,
    ROULETTE_SPIN,
    ROULETTE_BANG,
    VICTORY,
    // Unified dark-fantasy renewal cues
    CANCEL,
    TURN_PASS,
    DEFEAT,
    SHIELD_BLOCK,
    UI_TAP
}

/**
 * Política pura de mezcla, enfriamiento y jerarquía sonora (testeable en JVM sin Context).
 */
object ArcanaAudioPolicy {
    fun minGapMs(sfx: ArcanaSfx): Long = when (sfx) {
        ArcanaSfx.DEAL -> 65L
        ArcanaSfx.UI_TAP -> 90L
        ArcanaSfx.SKILL_ACTIVATE -> 650L
        ArcanaSfx.SHUFFLE -> 800L
        ArcanaSfx.ROULETTE_BANG -> 500L
        ArcanaSfx.TURN_PASS -> 260L
        ArcanaSfx.SHIELD_BLOCK -> 220L
        ArcanaSfx.VICTORY, ArcanaSfx.DEFEAT -> 1200L
        else -> 110L
    }

    fun gainMultiplier(sfx: ArcanaSfx): Float = when (sfx) {
        ArcanaSfx.SELECT -> 0.44f
        ArcanaSfx.UI_TAP -> 0.40f
        ArcanaSfx.TURN_PASS -> 0.52f
        ArcanaSfx.CANCEL -> 0.62f
        ArcanaSfx.VICTORY, ArcanaSfx.DEFEAT, ArcanaSfx.ROULETTE_BANG, ArcanaSfx.SKILL_ACTIVATE -> 0.96f
        ArcanaSfx.SHIELD_BLOCK -> 0.88f
        else -> 0.84f
    }

    fun effectiveSfxVolume(settings: AudioSettings, sfx: ArcanaSfx): Float {
        val master = settings.masterVolume.coerceIn(0f, 1f)
        val sfxVol = settings.sfxVolume.coerceIn(0f, 1f)
        if (settings.muted || master <= 0.01f || sfxVol <= 0.01f) return 0f
        return (master * sfxVol * gainMultiplier(sfx)).coerceIn(0f, 1f)
    }

    fun effectiveAmbientVolume(settings: AudioSettings): Float {
        val master = settings.masterVolume.coerceIn(0f, 1f)
        val musicVol = settings.musicVolume.coerceIn(0f, 1f)
        if (settings.muted || master <= 0.01f || musicVol <= 0.01f) return 0f
        return (master * musicVol * 0.24f).coerceIn(0f, 0.35f)
    }
}

/**
 * Motor de audio renovado de ARCANA:
 * - SoundPool de 10 canales para evitar recortes durante jugadas rápidas o castigos en cadena.
 * - Precarga y disparo de MediaPlayer (MP3 largos) en `Dispatchers.IO` para CERO bloqueos en el hilo UI.
 * - Variación orgánica de tono/timbre en acciones repetidas (barajar, robar, jugar, clic).
 * - Cobertura completa de fantasía oscura vía `ArcanaSkillAudio` (cancelación, cambio de turno, derrota,
 *   bloqueo de escudo, UI y ambiente sutil de taberna controlado por `musicVolume`).
 * - Respeta silencio, volumen maestro, volumen SFX y volumen de música de forma independiente.
 */
class ArcanaAudio(context: Context) {

    private val appContext = context.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundPool: SoundPool
    private val soundMap = ConcurrentHashMap<ArcanaSfx, Int>()
    private val mediaPlayers = ConcurrentHashMap<ArcanaSfx, MediaPlayer>()
    private val lastPlayedMs = ConcurrentHashMap<ArcanaSfx, Long>()

    @Volatile
    private var lastAnySoundMs = 0L

    @Volatile
    private var released = false

    @Volatile
    var settings: AudioSettings = AudioSettings()
        set(value) {
            field = value
            syncAmbient()
        }

    /** Estándar de audio temático sincronizado para habilidades, ambiente y nuevos cues de fantasía oscura. */
    val skillAudio = ArcanaSkillAudio { settings }

    private val vibrator: Vibrator? = run {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(attrs)
            .build()

        // Short crisp foley loaded asynchronously by SoundPool (zero main-thread blocking)
        soundMap[ArcanaSfx.DEAL] = soundPool.load(appContext, R.raw.sfx_card_deal, 1)
        soundMap[ArcanaSfx.DRAW] = soundPool.load(appContext, R.raw.sfx_card_draw, 1)
        soundMap[ArcanaSfx.PLAY_CARD] = soundPool.load(appContext, R.raw.sfx_card_play, 1)
        soundMap[ArcanaSfx.TABLE_HIT] = soundPool.load(appContext, R.raw.sfx_card_table, 1)
        soundMap[ArcanaSfx.DISCARD] = soundPool.load(appContext, R.raw.sfx_card_discard, 1)
        soundMap[ArcanaSfx.SWAP] = soundPool.load(appContext, R.raw.sfx_card_swap, 1)
        soundMap[ArcanaSfx.PENALTY] = soundPool.load(appContext, R.raw.sfx_penalty, 1)
        soundMap[ArcanaSfx.SKILL_REVEAL] = soundPool.load(appContext, R.raw.sfx_skill_reveal, 1)
        soundMap[ArcanaSfx.SELECT] = soundPool.load(appContext, R.raw.sfx_select, 1)
        soundMap[ArcanaSfx.CONFIRM] = soundPool.load(appContext, R.raw.sfx_confirm, 1)
        soundMap[ArcanaSfx.COLOR_CHANGE] = soundPool.load(appContext, R.raw.sfx_color_change, 1)
        soundMap[ArcanaSfx.REVERSE] = soundPool.load(appContext, R.raw.sfx_reverse, 1)
        soundMap[ArcanaSfx.EFFECT_EXPIRE] = soundPool.load(appContext, R.raw.sfx_effect_expire, 1)
        soundMap[ArcanaSfx.DOME_SHIELD] = soundPool.load(appContext, R.raw.sfx_dome_shield, 1)
        soundMap[ArcanaSfx.COMPLETE] = soundPool.load(appContext, R.raw.sfx_complete, 1)
        soundMap[ArcanaSfx.ROULETTE_CLICK] = soundPool.load(appContext, R.raw.sfx_roulette_click, 1)
        soundMap[ArcanaSfx.ROULETTE_SPIN] = soundPool.load(appContext, R.raw.sfx_roulette_spin, 1)
        soundMap[ArcanaSfx.VICTORY] = soundPool.load(appContext, R.raw.sfx_victory, 1)

        // Preload heavy MP3 assets strictly on Dispatchers.IO so startup & turns never stall
        ioScope.launch {
            preloadMediaPlayer(ArcanaSfx.SKILL_ACTIVATE, R.raw.sfx_skill_activate)
            preloadMediaPlayer(ArcanaSfx.SHUFFLE, R.raw.sfx_card_shuffle)
            preloadMediaPlayer(ArcanaSfx.ROULETTE_BANG, R.raw.sfx_roulette_bang)
        }
    }

    private fun preloadMediaPlayer(sfx: ArcanaSfx, resId: Int) {
        if (released) return
        var player: MediaPlayer? = null
        runCatching {
            val afd = appContext.resources.openRawResourceFd(resId) ?: return
            afd.use {
                val mp = MediaPlayer()
                player = mp
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                mp.prepare()
                if (released) {
                    runCatching { mp.release() }
                } else {
                    mediaPlayers[sfx] = mp
                }
            }
        }.onFailure {
            runCatching { player?.release() }
        }
    }

    fun play(sfx: ArcanaSfx) {
        if (released) return
        val vol = ArcanaAudioPolicy.effectiveSfxVolume(settings, sfx)
        if (vol <= 0f) return
        val now = System.currentTimeMillis()
        val minGap = ArcanaAudioPolicy.minGapMs(sfx)
        val prev = lastPlayedMs[sfx] ?: 0L
        if (now - prev < minGap) return
        if ((sfx == ArcanaSfx.SELECT || sfx == ArcanaSfx.UI_TAP) && now - lastAnySoundMs < 95L) return
        lastPlayedMs[sfx] = now
        lastAnySoundMs = now

        when (sfx) {
            ArcanaSfx.CANCEL -> {
                skillAudio.playCancelCue()
                vibrate(14L)
                return
            }
            ArcanaSfx.TURN_PASS -> {
                skillAudio.playTurnPassCue()
                return
            }
            ArcanaSfx.DEFEAT -> {
                skillAudio.playDefeatCue()
                vibrate(70L)
                return
            }
            ArcanaSfx.SHIELD_BLOCK -> {
                skillAudio.playShieldBlockCue()
                vibrate(32L)
                return
            }
            ArcanaSfx.UI_TAP -> {
                skillAudio.playUiTapCue()
                return
            }
            else -> Unit
        }

        val mp = mediaPlayers[sfx]
        if (mp != null) {
            ioScope.launch {
                if (released) return@launch
                runCatching {
                    synchronized(mp) {
                        if (mp.isPlaying) mp.pause()
                        mp.seekTo(0)
                        mp.setVolume(vol, vol)
                        mp.start()
                    }
                }
            }
        } else {
            val sampleId = soundMap[sfx] ?: return
            if (sampleId == 0) return
            val pitchJitter = when (sfx) {
                ArcanaSfx.DEAL, ArcanaSfx.DRAW, ArcanaSfx.PLAY_CARD, ArcanaSfx.TABLE_HIT, ArcanaSfx.DISCARD ->
                    0.94f + (Math.random().toFloat() * 0.12f)
                ArcanaSfx.SELECT, ArcanaSfx.CONFIRM ->
                    0.97f + (Math.random().toFloat() * 0.06f)
                else -> 1.0f
            }
            soundPool.play(sampleId, vol, vol, 1, 0, pitchJitter)
        }

        when (sfx) {
            ArcanaSfx.ROULETTE_BANG, ArcanaSfx.PENALTY -> vibrate(85L)
            ArcanaSfx.SKILL_ACTIVATE, ArcanaSfx.DOME_SHIELD, ArcanaSfx.VICTORY -> vibrate(40L)
            ArcanaSfx.PLAY_CARD, ArcanaSfx.ROULETTE_CLICK, ArcanaSfx.ROULETTE_SPIN, ArcanaSfx.REVERSE -> vibrate(16L)
            else -> Unit
        }
    }

    fun syncAmbient() {
        if (released) return
        val ambVol = ArcanaAudioPolicy.effectiveAmbientVolume(settings)
        if (ambVol <= 0.005f) {
            skillAudio.stopAmbient()
        } else {
            skillAudio.startAmbient(ambVol)
        }
    }

    fun sfxForSkill(skillId: SkillId): ArcanaSfx = when (skillId) {
        SkillId.DOMO_IMPENETRABLE -> ArcanaSfx.DOME_SHIELD
        SkillId.ROTACION_DE_MAZOS, SkillId.EQUILIBRIO_PERFECTO -> ArcanaSfx.REVERSE
        SkillId.MEZCLA_IMPERFECTA -> ArcanaSfx.SHUFFLE
        SkillId.BUSQUEDA_COLORIDA, SkillId.COLOR_PROHIBIDO, SkillId.DALTONISMO_GLOBAL -> ArcanaSfx.COLOR_CHANGE
        SkillId.RULETA_RUSA -> ArcanaSfx.ROULETTE_SPIN
        SkillId.BAJO_CERO, SkillId.MALA_FORTUNA, SkillId.MALDICION_DEL_MENDIGO,
        SkillId.GOLPE_EN_CADENA, SkillId.EL_ULTIMO, SkillId.MALA_SELECCION,
        SkillId.CADENAS_PERPETUAS, SkillId.EPIDEMIA, SkillId.SACRIFICIO -> ArcanaSfx.PENALTY
        SkillId.OJO_DE_SENU, SkillId.LA_ULTIMA_MENTIRA -> ArcanaSfx.SKILL_REVEAL
        else -> ArcanaSfx.SKILL_ACTIVATE
    }

    fun stopAllSfx() {
        runCatching { soundPool.autoPause() }
        skillAudio.stopAll()
        ioScope.launch {
            mediaPlayers.values.forEach { mp ->
                runCatching {
                    synchronized(mp) {
                        if (mp.isPlaying) {
                            mp.pause()
                            mp.seekTo(0)
                        }
                    }
                }
            }
        }
    }

    fun release() {
        released = true
        runCatching { soundPool.autoPause() }
        skillAudio.release()
        runCatching { soundPool.release() }
        mediaPlayers.values.forEach { mp ->
            runCatching {
                synchronized(mp) {
                    if (mp.isPlaying) mp.stop()
                    mp.release()
                }
            }
        }
        mediaPlayers.clear()
        ioScope.cancel()
    }

    private val hapticDedup = HapticEventDeduplicator()

    fun hasVibratorSupport(): Boolean = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)

    fun vibrateEvent(event: ArcanaHapticEvent, eventKey: String? = null) {
        if (eventKey != null && !hapticDedup.shouldEmit(eventKey)) return
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (event.timingsMs.size <= 2) {
                    VibrationEffect.createOneShot(
                        event.timingsMs.last().coerceIn(20L, 120L),
                        event.amplitudes.last().coerceIn(1, 255)
                    )
                } else {
                    VibrationEffect.createWaveform(event.timingsMs, event.amplitudes, -1)
                }
                v.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                if (event.timingsMs.size <= 2) {
                    v.vibrate(event.timingsMs.last().coerceIn(20L, 120L))
                } else {
                    v.vibrate(event.timingsMs, -1)
                }
            }
        }
    }

    fun vibrateTurnReminder() {
        vibrateEvent(ArcanaHapticEvent.TURN_REMINDER)
    }

    private fun vibrate(ms: Long) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        }
    }
}
