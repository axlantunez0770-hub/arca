package com.example.arcana.story

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Almacenamiento independiente del progreso del Modo Historia y sus preferencias de audio.
 * Jamás toca Room, Firebase ni el estado de partidas locales/Online.
 */
class StoryProgressRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(StoryProgress::class.java)

    fun load(): StoryProgress {
        val raw = prefs.getString(KEY_PROGRESS, null) ?: return StoryProgress()
        return runCatching { adapter.fromJson(raw) ?: StoryProgress() }
            .getOrDefault(StoryProgress())
            .let { loaded ->
                if ("ch_01" in loaded.unlockedChapterIds) loaded
                else loaded.copy(unlockedChapterIds = loaded.unlockedChapterIds + "ch_01")
            }
    }

    fun save(progress: StoryProgress) {
        runCatching {
            prefs.edit().putString(KEY_PROGRESS, adapter.toJson(progress)).apply()
        }
    }

    fun resetProgressOnly(): StoryProgress {
        val current = load()
        val reset = StoryProgress(audioSettings = current.audioSettings)
        save(reset)
        return reset
    }

    companion object {
        private const val PREFS_NAME = "arcana_story_progress_prefs"
        private const val KEY_PROGRESS = "story_progress_v2"
    }
}
