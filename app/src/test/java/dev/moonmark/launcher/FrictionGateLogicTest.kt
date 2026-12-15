package dev.moonmark.launcher

import dev.moonmark.launcher.domain.FrictionEvaluation
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FrictionGateLogicTest {

    @Test
    fun nonEssentialsModeGuardsOnlyUnpinnedApps() {
        val settings = LauncherSettings(
            frictionMode = FrictionMode.NON_ESSENTIALS,
            pinnedComponents = listOf("com.phone/.Dialer")
        )
        assertFalse(FrictionGateLogic.shouldRequireFriction("com.phone/.Dialer", settings))
        assertTrue(FrictionGateLogic.shouldRequireFriction("com.social/.Feed", settings))
    }

    @Test
    fun selectedOnlyModeGuardsExplicitSetOnly() {
        val settings = LauncherSettings(
            frictionMode = FrictionMode.SELECTED_ONLY,
            pinnedComponents = listOf("com.phone/.Dialer"),
            guardedComponents = setOf("com.social/.Feed")
        )
        assertFalse(FrictionGateLogic.shouldRequireFriction("com.phone/.Dialer", settings))
        assertFalse(FrictionGateLogic.shouldRequireFriction("com.notes/.App", settings))
        assertTrue(FrictionGateLogic.shouldRequireFriction("com.social/.Feed", settings))
    }

    @Test
    fun offModeNeverRequiresFriction() {
        val settings = LauncherSettings(
            frictionMode = FrictionMode.OFF,
            guardedComponents = setOf("com.social/.Feed")
        )
        assertFalse(FrictionGateLogic.shouldRequireFriction("com.social/.Feed", settings))
    }

    @Test
    fun generatedCodeRespectsLengthAndAvoidsAdjacentDuplicates() {
        val code = FrictionGateLogic.generateCode(length = 6, random = Random(42))
        assertEquals(6, code.length)
        assertTrue(code.all { it.isDigit() })
        for (i in 1 until code.length) {
            assertNotEquals(code[i - 1], code[i])
        }
        assertEquals(4, FrictionGateLogic.generateCode(length = 1, random = Random(1)).length)
        assertEquals(8, FrictionGateLogic.generateCode(length = 12, random = Random(1)).length)
    }

    @Test
    fun evaluateInputDetectsProgressMatchAndMismatch() {
        assertEquals(FrictionEvaluation.IN_PROGRESS, FrictionGateLogic.evaluateInput("7394", ""))
        assertEquals(FrictionEvaluation.IN_PROGRESS, FrictionGateLogic.evaluateInput("7394", "73"))
        assertEquals(FrictionEvaluation.MATCHED, FrictionGateLogic.evaluateInput("7394", "7394"))
        assertEquals(FrictionEvaluation.MISMATCHED, FrictionGateLogic.evaluateInput("7394", "74"))
    }
}
