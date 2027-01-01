package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.PreviewPhase
import com.example.arcana.engine.SkillPreviewEngine
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaSkillPreviewAndTextsTest {

    @Test
    fun all24ImplementedSkillsProduceOrdered10StepScenarios() {
        val implemented = SkillLibrary.officialSlots().filter { !it.isReserved }
        assertEquals(24, implemented.size)

        val expectedPhases = PreviewPhase.entries
        assertEquals(10, expectedPhases.size)

        implemented.forEach { slot ->
            val scenario = SkillPreviewEngine.buildScenario(slot, GamePaceMode.NORMAL)
            assertFalse("La habilidad #${slot.slotNumber} no debe ser pendiente", scenario.isPending)
            assertEquals("La habilidad #${slot.slotNumber} debe tener 10 pasos", 10, scenario.steps.size)
            assertEquals(
                "Orden cronológico exacto para #${slot.slotNumber}",
                expectedPhases,
                scenario.steps.map { it.phase }
            )
            scenario.steps.forEach { step ->
                assertTrue("Título vacío en #${slot.slotNumber} paso ${step.phase}", step.title.isNotBlank())
                assertTrue("Texto vacío en #${slot.slotNumber} paso ${step.phase}", step.caption.isNotBlank())
                assertTrue("Duración inválida en #${slot.slotNumber}", step.durationMs >= 700L)
                // Ningún paso debe exponer la bala antes del disparo en Ruleta Rusa
                if (slot.skillId == SkillId.RULETA_RUSA && step.phase.stepNumber <= 6) {
                    assertFalse(
                        "La bala de Ruleta Rusa no debe revelarse en fase ${step.phase.stepNumber}",
                        step.rouletteBulletRevealed
                    )
                }
            }
        }
    }

    @Test
    fun all8ReservedSlotsReportPendingWithoutFakeDemo() {
        val reserved = SkillLibrary.officialSlots().filter { it.isReserved }
        assertEquals(8, reserved.size)

        reserved.forEach { slot ->
            val scenario = SkillPreviewEngine.buildScenario(slot, GamePaceMode.TRANQUILO)
            assertTrue("El espacio reservado #${slot.slotNumber} debe ser pendiente", scenario.isPending)
            assertTrue("No debe fingir pasos para el espacio #${slot.slotNumber}", scenario.steps.isEmpty())
            assertTrue(scenario.guide.important.contains("No se inventa"))
        }
    }

    @Test
    fun previewDurationRespectsConfiguredPaceMode() {
        val slot = SkillLibrary.byId(SkillId.OJO_DE_SENU)
        val tranquilo = SkillPreviewEngine.buildScenario(slot, GamePaceMode.TRANQUILO).steps.sumOf { it.durationMs }
        val normal = SkillPreviewEngine.buildScenario(slot, GamePaceMode.NORMAL).steps.sumOf { it.durationMs }
        val rapido = SkillPreviewEngine.buildScenario(slot, GamePaceMode.RAPIDO).steps.sumOf { it.durationMs }

        assertTrue("TRANQUILO ($tranquilo) debe ser más pausado que NORMAL ($normal)", tranquilo > normal)
        assertTrue("NORMAL ($normal) debe ser más pausado que RAPIDO ($rapido)", normal > rapido)
    }

    @Test
    fun previewSimulationNeverMutatesRealMatchState() {
        val realPlayers = listOf(
            Player("real_0", "Ana", PlayerType.HUMAN),
            Player("real_1", "Luis", PlayerType.BOT, BotDifficulty.MEDIO)
        )
        val selected16 = SkillLibrary.officialSlots().take(16).map { it.slotNumber }
        val realMatch = ArcanaGameEngine.startNewGame(
            playersInput = realPlayers,
            selectedSkillSlots = selected16,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(42)
        )
        val snapshotHands = realMatch.players.map { it.hand.map { c -> c.id } }
        val snapshotDrawCount = realMatch.drawPile.size
        val snapshotTurn = realMatch.turnNumber
        val snapshotEffects = realMatch.activeEffects.size

        // Ejecutar todas las demostraciones
        SkillLibrary.officialSlots().forEach { slot ->
            SkillPreviewEngine.buildScenario(slot, GamePaceMode.NORMAL)
        }

        // La partida real debe permanecer 100% intacta
        assertEquals(snapshotHands, realMatch.players.map { it.hand.map { c -> c.id } })
        assertEquals(snapshotDrawCount, realMatch.drawPile.size)
        assertEquals(snapshotTurn, realMatch.turnNumber)
        assertEquals(snapshotEffects, realMatch.activeEffects.size)
    }

    @Test
    fun standardizedPlainTextsHaveRequiredFieldsNoJargonAndKeepOfficialNumbers() {
        val bannedTerms = listOf(
            "resolución",
            "activación condicional",
            "procesamiento",
            "ejecución",
            "unidireccional",
            "secuenciales",
            "unitarios"
        )
        val implemented = SkillLibrary.officialSlots().filter { !it.isReserved }
        implemented.forEach { slot ->
            val guide = SkillLibrary.plainGuideFor(slot)
            assertEquals(slot.name, guide.name)
            assertTrue("¿QUÉ HACE? vacío en ${slot.name}", guide.whatItDoes.isNotBlank())
            assertTrue("¿CÓMO SE USA? vacío en ${slot.name}", guide.howToUse.isNotBlank())

            val combined = SkillLibrary.formatPlainGuide(guide).lowercase()
            bannedTerms.forEach { term ->
                assertFalse("La habilidad ${slot.name} contiene término técnico prohibido: $term", combined.contains(term))
            }
        }

        // Verificar cantidades oficiales críticas intactas
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.VINCULO_DE_SANGRE))).contains("10"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.BAJO_CERO))).contains("4 turnos propios"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.RULETA_RUSA))).contains("6 espacios"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.RULETA_RUSA))).contains("8 cartas"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.EL_ULTIMO))).contains("5"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.LA_ULTIMA_MENTIRA))).contains("10 cartas"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.LA_ULTIMA_MENTIRA))).contains("2 cartas"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.DOMO_IMPENETRABLE))).contains("6"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.EPIDEMIA))).contains("10"))
        assertTrue(SkillLibrary.formatPlainGuide(SkillLibrary.plainGuideFor(SkillLibrary.byId(SkillId.EL_MAS_AMADO))).contains("pendiente"))
    }
}
