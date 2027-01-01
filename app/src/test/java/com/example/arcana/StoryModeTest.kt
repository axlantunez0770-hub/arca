package com.example.arcana

import androidx.compose.ui.graphics.Color
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.story.StoryChapterCatalog
import com.example.arcana.story.StoryCharacterProfiles
import com.example.arcana.story.StoryContinuityLedger
import com.example.arcana.story.StoryPalette
import com.example.arcana.story.StoryProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryModeTest {

    @Test
    fun all_28_characters_have_complete_combat_dossiers() {
        assertEquals(28, ArcanaCharacters.ALL.size)
        assertEquals(ArcanaCharacters.ALL.size, StoryCharacterProfiles.ALL.size)

        for (character in ArcanaCharacters.ALL) {
            val profile = StoryCharacterProfiles.get(character.id)
            assertNotNull("Missing dossier for ${character.id}", profile)
            profile!!
            assertTrue("Empty primaryPower for ${character.id}", profile.primaryPower.isNotBlank())
            assertTrue("Empty secondaryAbility for ${character.id}", profile.secondaryAbility.isNotBlank())
            assertTrue("Empty signatureTechnique for ${character.id}", profile.signatureTechnique.isNotBlank())
            assertTrue("Empty ultimateTechnique for ${character.id}", profile.ultimateTechnique.isNotBlank())
            assertTrue("Empty weakness for ${character.id}", profile.weakness.isNotBlank())
            assertTrue("Empty combatStyle for ${character.id}", profile.combatStyle.isNotBlank())
            assertTrue("Empty personalityInCombat for ${character.id}", profile.personalityInCombat.isNotBlank())
            assertTrue("Empty motivation for ${character.id}", profile.motivation.isNotBlank())
            assertTrue("No relationships for ${character.id}", profile.relationships.isNotEmpty())
            assertTrue("Invalid chapter for ${character.id}", profile.firstAppearanceChapter in 1..4)
            assertTrue("Empty currentLocation for ${character.id}", profile.currentLocation.isNotBlank())
            assertTrue("Empty narrativeStatus for ${character.id}", profile.narrativeStatus.isNotBlank())
            assertTrue("Empty secretiveNote for ${character.id}", profile.secretiveNote.isNotBlank())
        }
    }

    @Test
    fun released_chapters_load_lazily_with_unique_ids_and_valid_characters() {
        val validIds = ArcanaCharacters.ALL.map { it.id }.toSet()
        val seenSceneIds = mutableSetOf<String>()
        val seenPanelIds = mutableSetOf<String>()

        val released = StoryChapterCatalog.SUMMARIES.filter { it.isReleased }
        assertEquals(4, released.size)

        for (summary in released) {
            val content = StoryChapterCatalog.loadChapterContent(summary.id)
            assertNotNull("Chapter ${summary.id} should load content", content)
            content!!
            assertTrue("Opening quote missing for ${summary.id}", content.openingQuote.isNotBlank())
            assertTrue("Ending hook missing for ${summary.id}", content.endingHook.isNotBlank())
            assertEquals("Scene count mismatch for ${summary.id}", summary.sceneCount, content.scenes.size)

            for (scene in content.scenes) {
                assertTrue("Duplicate scene id: ${scene.id}", seenSceneIds.add(scene.id))
                assertTrue("Scene ${scene.id} has no panels", scene.panels.isNotEmpty())
                for (panel in scene.panels) {
                    assertTrue("Duplicate panel id: ${panel.id}", seenPanelIds.add(panel.id))
                    panel.characterId?.let { cid ->
                        assertTrue("Invalid primary characterId '$cid' in ${panel.id}", cid in validIds)
                    }
                    panel.secondaryCharacterId?.let { cid ->
                        assertTrue("Invalid secondary characterId '$cid' in ${panel.id}", cid in validIds)
                    }
                    for (speech in panel.speeches) {
                        speech.speakerId?.let { sid ->
                            assertTrue("Invalid speakerId '$sid' in ${panel.id}", sid in validIds)
                        }
                        assertTrue("Blank speech text in ${panel.id}", speech.text.isNotBlank())
                    }
                }
            }
        }

        // Teaser chapters must NOT leak content yet
        assertNull(StoryChapterCatalog.loadChapterContent("ch_05"))
        assertNull(StoryChapterCatalog.loadChapterContent("ch_06"))
    }

    @Test
    fun chapter_unlock_progression_gates_sequentially_and_locks_teasers() {
        val ch1 = StoryChapterCatalog.summaryById("ch_01")!!
        val ch2 = StoryChapterCatalog.summaryById("ch_02")!!
        val ch3 = StoryChapterCatalog.summaryById("ch_03")!!
        val ch5 = StoryChapterCatalog.summaryById("ch_05")!!

        val initial = StoryProgress()
        assertTrue(initial.isChapterUnlocked(ch1))
        assertFalse(initial.isChapterUnlocked(ch2))
        assertFalse(initial.isChapterUnlocked(ch3))
        assertFalse(initial.isChapterUnlocked(ch5))

        val afterCh1 = initial.copy(completedChapterIds = setOf("ch_01"))
        assertTrue(afterCh1.isChapterUnlocked(ch2))
        assertFalse(afterCh1.isChapterUnlocked(ch3))
        assertFalse(afterCh1.isChapterUnlocked(ch5))

        val afterAll = initial.copy(
            completedChapterIds = setOf("ch_01", "ch_02", "ch_03", "ch_04"),
            unlockedChapterIds = setOf("ch_01", "ch_02", "ch_03", "ch_04", "ch_05")
        )
        assertFalse("Unreleased teaser ch_05 must stay locked", afterAll.isChapterUnlocked(ch5))
    }

    @Test
    fun continuity_ledger_reveals_progressively_without_spoilers() {
        assertEquals(0, StoryContinuityLedger.unlockedEntries(emptySet()).size)
        val afterCh1 = StoryContinuityLedger.unlockedEntries(setOf("ch_01"))
        assertTrue(afterCh1.isNotEmpty())
        assertTrue(afterCh1.all { it.chapterUnlocked <= 1 })

        val afterCh2 = StoryContinuityLedger.unlockedEntries(setOf("ch_01", "ch_02"))
        assertTrue(afterCh2.size > afterCh1.size)
        assertTrue(afterCh2.all { it.chapterUnlocked <= 2 })

        val afterAll = StoryContinuityLedger.unlockedEntries(setOf("ch_01", "ch_02", "ch_03", "ch_04"))
        assertEquals(StoryContinuityLedger.ALL_ENTRIES.size, afterAll.size)

        val validIds = ArcanaCharacters.ALL.map { it.id }.toSet()
        for (entry in StoryContinuityLedger.ALL_ENTRIES) {
            for (cid in entry.relatedCharacterIds) {
                assertTrue("Invalid relatedCharacterId '$cid' in ${entry.id}", cid in validIds)
            }
        }
    }

    @Test
    fun palette_desaturation_reduces_chroma_and_stays_in_unit_bounds() {
        val brightNeon = Color(1f, 0.1f, 0.9f, 1f)
        val muted = StoryPalette.desaturateForManga(brightNeon, 0.65f)
        val origSpread = maxOf(brightNeon.red, brightNeon.green, brightNeon.blue) -
            minOf(brightNeon.red, brightNeon.green, brightNeon.blue)
        val mutedSpread = maxOf(muted.red, muted.green, muted.blue) -
            minOf(muted.red, muted.green, muted.blue)

        assertTrue("Desaturated color should have lower chroma spread", mutedSpread < origSpread)
        assertTrue(muted.red in 0f..1f && muted.green in 0f..1f && muted.blue in 0f..1f)
        assertEquals(1f, muted.alpha, 0.001f)
    }
}
