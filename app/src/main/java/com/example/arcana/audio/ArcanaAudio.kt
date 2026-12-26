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
    VICTORY
}

/**
 * Motor de audio real basado en SoundPool.
 * Precarga 21 archivos de audio reales CC0 1.0 Public Domain descargados de OpenGameArt
 * (Kenney Casino Audio, Kenney Interface Sounds, RPG Sound Pack y CompleteTask).
 * Controla volumen independiente, silencio y evita saturación por sonidos repetidos.
 */
class ArcanaAudio(context: Context) {

    private val appContext = context.applicationContext
    private val soundPool: SoundPool
    private val soundMap = mutableMapOf<ArcanaSfx, Int>()
    private val mediaPlayers = mutableMapOf<ArcanaSfx, MediaPlayer>()
    private val lastPlayedMs = mutableMapOf<ArcanaSfx, Long>()
    private var lastAnySoundMs = 0L

    @Volatile
    var settings: AudioSettings = AudioSettings()

    /** Estándar de audio temático sincronizado para animaciones de habilidades y ruedas de color. */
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
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()

        // Preload real audio assets from res/raw/ (short crisp effects in SoundPool)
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

        // Preload user's custom high-fidelity MP3s via MediaPlayer so full duration plays cleanly
        preloadMediaPlayer(ArcanaSfx.SKILL_ACTIVATE, R.raw.sfx_skill_activate)
        preloadMediaPlayer(ArcanaSfx.SHUFFLE, R.raw.sfx_card_shuffle)
        preloadMediaPlayer(ArcanaSfx.ROULETTE_BANG, R.raw.sfx_roulette_bang)
    }

    private fun preloadMediaPlayer(sfx: ArcanaSfx, resId: Int) {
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
                mediaPlayers[sfx] = mp
            }
        }.onFailure {
            runCatching { player?.release() }
        }
    }

    fun play(sfx: ArcanaSfx) {
        val effectiveMaster = settings.masterVolume.coerceIn(0f, 1f)
        if (settings.muted || settings.sfxVolume <= 0.01f || effectiveMaster <= 0.01f) return
        val now = System.currentTimeMillis()
        // Reserve audio for meaningful actions; throttle rapid repeats & dedupe skill cue
        val minGap = when (sfx) {
            ArcanaSfx.DEAL -> 65L
            ArcanaSfx.SKILL_ACTIVATE -> 650L
            ArcanaSfx.SHUFFLE -> 800L
            ArcanaSfx.ROULETTE_BANG -> 500L
            else -> 110L
        }
        if (now - (lastPlayedMs[sfx] ?: 0L) < minGap) return
        if (sfx == ArcanaSfx.SELECT && now - lastAnySoundMs < 130L) return

        val baseVol = settings.sfxVolume.coerceIn(0f, 1f) * effectiveMaster
        val vol = when (sfx) {
            ArcanaSfx.SELECT -> (baseVol * 0.45f).coerceIn(0f, 1f)
            ArcanaSfx.VICTORY, ArcanaSfx.ROULETTE_BANG, ArcanaSfx.SKILL_ACTIVATE -> baseVol
            else -> (baseVol * 0.85f).coerceIn(0f, 1f)
        }

        val mp = mediaPlayers[sfx]
        if (mp != null) {
            lastPlayedMs[sfx] = now
            lastAnySoundMs = now
            runCatching {
                if (mp.isPlaying) mp.pause()
                mp.seekTo(0)
                mp.setVolume(vol, vol)
                mp.start()
            }
        } else {
            val sampleId = soundMap[sfx] ?: return
            if (sampleId == 0) return
            lastPlayedMs[sfx] = now
            lastAnySoundMs = now
            val pitchJitter = when (sfx) {
                ArcanaSfx.DEAL, ArcanaSfx.DRAW, ArcanaSfx.PLAY_CARD -> 0.96f + (Math.random().toFloat() * 0.08f)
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

    fun sfxForSkill(skillId: SkillId): ArcanaSfx = when (skillId) {
        SkillId.DOMO_IMPENETRABLE -> ArcanaSfx.DOME_SHIELD
        SkillId.ROTACION_DE_MAZOS, SkillId.EQUILIBRIO_PERFECTO -> ArcanaSfx.REVERSE
        SkillId.MEZCLA_IMPERFECTA -> ArcanaSfx.SHUFFLE
        SkillId.BUSQUEDA_COLORIDA, SkillId.COLOR_PROHIBIDO, SkillId.DALTONISMO_GLOBAL -> ArcanaSfx.COLOR_CHANGE
        SkillId.RULETA_RUSA -> ArcanaSfx.ROULETTE_SPIN
        SkillId.BAJO_CERO, SkillId.MALA_FORTUNA, SkillId.MALDICION_DEL_MENDIGO,
        SkillId.GOLPE_EN_CADENA, SkillId.EL_ULTIMO, SkillId.MALA_SELECCION,
        SkillId.CADENAS_PERPETUAS, SkillId.EPIDEMIA -> ArcanaSfx.PENALTY
        SkillId.OJO_DE_SENU, SkillId.LA_ULTIMA_MENTIRA -> ArcanaSfx.SKILL_REVEAL
        else -> ArcanaSfx.SKILL_ACTIVATE
    }

    fun stopAllSfx() {
        runCatching { soundPool.autoPause() }
        skillAudio.stopAll()
        mediaPlayers.values.forEach { mp ->
            runCatching {
                if (mp.isPlaying) {
                    mp.pause()
                    mp.seekTo(0)
                }
            }
        }
    }

    fun release() {
        stopAllSfx()
        skillAudio.release()
        runCatching { soundPool.release() }
        mediaPlayers.values.forEach { runCatching { it.release() } }
        mediaPlayers.clear()
    }

    fun vibrateTurnReminder() {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(45L, 95))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(45L)
            }
        }
    }

    private fun vibrate(ms: Long) {
        runCatching {
            val v = vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        }
    }
}
