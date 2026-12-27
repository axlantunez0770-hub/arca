package com.example.arcana.data

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Persistencia segura de ajustes de velocidad, audio, personalizaciones de habilidades
 * y perfil de cuenta local en SharedPreferences (sin alterar el esquema de Room ni
 * arriesgar partidas guardadas).
 */
class GameSettingsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val settingsAdapter = moshi.adapter(GameSettings::class.java)
    private val profileAdapter = moshi.adapter(AccountProfile::class.java)
    private val careerAdapter = moshi.adapter(AccountCareerStats::class.java)

    fun load(): GameSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return GameSettings.DEFAULT
        return runCatching { settingsAdapter.fromJson(raw) ?: GameSettings.DEFAULT }
            .getOrDefault(GameSettings.DEFAULT)
    }

    fun save(settings: GameSettings) {
        runCatching {
            prefs.edit().putString(KEY_SETTINGS, settingsAdapter.toJson(settings)).apply()
        }
    }

    fun reset(): GameSettings {
        prefs.edit().remove(KEY_SETTINGS).apply()
        return GameSettings.DEFAULT
    }

    /** Carga el perfil persistente del usuario sin sobrescribir su nombre con valores aleatorios. */
    fun loadAccountProfile(): AccountProfile? {
        val raw = prefs.getString(KEY_ACCOUNT_PROFILE, null) ?: return null
        return runCatching { profileAdapter.fromJson(raw) }.getOrNull()
    }

    /** Guarda el perfil persistente del usuario localmente (sobrevive reinicios y actualizaciones). */
    fun saveAccountProfile(profile: AccountProfile) {
        val clean = profile.copy(
            displayName = profile.displayName.trim().take(24),
            avatarColorIndex = profile.avatarColorIndex.coerceIn(0, 7),
            portraitIndex = profile.portraitIndex.coerceIn(0, 7),
            sfxVolume = profile.sfxVolume.coerceIn(0f, 1f),
            updatedAtMs = if (profile.updatedAtMs > 0L) profile.updatedAtMs else System.currentTimeMillis()
        )
        runCatching {
            prefs.edit().putString(KEY_ACCOUNT_PROFILE, profileAdapter.toJson(clean)).apply()
        }
    }

    /** Carga las estadísticas históricas acumuladas de la cuenta online. */
    fun loadCareerStats(): AccountCareerStats {
        val raw = prefs.getString(KEY_CAREER_STATS, null) ?: return AccountCareerStats()
        return runCatching { careerAdapter.fromJson(raw) ?: AccountCareerStats() }
            .getOrDefault(AccountCareerStats())
    }

    /** Persiste las estadísticas históricas acumuladas de la cuenta online. */
    fun saveCareerStats(stats: AccountCareerStats) {
        runCatching {
            prefs.edit().putString(KEY_CAREER_STATS, careerAdapter.toJson(stats)).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "arcana_settings_prefs"
        private const val KEY_SETTINGS = "game_settings_json"
        private const val KEY_ACCOUNT_PROFILE = "account_profile_json"
        private const val KEY_CAREER_STATS = "account_career_stats_json"
    }
}
