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

    fun load(): GameSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return GameSettings.DEFAULT
        return runCatching { adapter.fromJson(raw) ?: GameSettings.DEFAULT }
            .getOrDefault(GameSettings.DEFAULT)
    }

    fun save(settings: GameSettings) {
        runCatching {
            prefs.edit().putString(KEY_SETTINGS, adapter.toJson(settings)).apply()
        }
    }

    fun reset(): GameSettings {
        prefs.edit().remove(KEY_SETTINGS).apply()
        return GameSettings.DEFAULT
    }

    companion object {
        private const val PREFS_NAME = "arcana_settings_prefs"
        private const val KEY_SETTINGS = "game_settings_json"
    }
}
