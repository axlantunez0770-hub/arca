package com.example.arcana.data

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Persistencia segura de ajustes de velocidad, audio y personalizaciones de habilidades
 * en SharedPreferences (sin alterar el esquema de Room ni arriesgar partidas guardadas).
 */
class GameSettingsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(GameSettings::class.java)

    @Volatile
    private var cached: GameSettings? = null

    fun load(): GameSettings {
        cached?.let { return it }
        val raw = prefs.getString(KEY_SETTINGS, null)
        val loaded = if (raw == null) {
            GameSettings.DEFAULT
        } else {
            runCatching { adapter.fromJson(raw) ?: GameSettings.DEFAULT }
                .getOrDefault(GameSettings.DEFAULT)
        }
        cached = loaded
        return loaded
    }

    fun save(settings: GameSettings) {
        cached = settings
        runCatching {
            prefs.edit().putString(KEY_SETTINGS, adapter.toJson(settings)).apply()
        }
    }

    fun reset(): GameSettings {
        cached = GameSettings.DEFAULT
        prefs.edit().remove(KEY_SETTINGS).apply()
        return GameSettings.DEFAULT
    }

    companion object {
        private const val PREFS_NAME = "arcana_settings_prefs"
        private const val KEY_SETTINGS = "game_settings_json"
    }
}
