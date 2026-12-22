package dev.moonmark.launcher.domain

import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.LauncherSettings
import kotlin.random.Random

enum class FrictionEvaluation {
    IN_PROGRESS,
    MATCHED,
    MISMATCHED
}

object FrictionGateLogic {

    fun dailyLimitMinutesFor(
        componentKey: String,
        settings: LauncherSettings
    ): Int {
        val exact = settings.appDailyLimitsMinutes[componentKey] ?: 0
        if (exact > 0) return exact
        val pkg = componentKey.substringBefore('/')
        return settings.appDailyLimitsMinutes[pkg] ?: 0
    }

    fun isDailyLimitExceeded(
        componentKey: String,
        settings: LauncherSettings,
        packageUsageMinutesToday: Map<String, Long> = emptyMap()
    ): Boolean {
        val limitMin = dailyLimitMinutesFor(componentKey, settings)
        if (limitMin <= 0) return false
        val pkg = componentKey.substringBefore('/')
        val usedMin = packageUsageMinutesToday[pkg] ?: 0L
        return usedMin >= limitMin.toLong()
    }

    fun effectiveChallengeParams(
        baseCodeLength: Int,
        baseCooldownSeconds: Int,
        limitExceeded: Boolean
    ): Pair<Int, Int> {
        return if (limitExceeded) {
            maxOf(baseCodeLength, 6).coerceIn(4, 8) to maxOf(baseCooldownSeconds, 5).coerceIn(0, 10)
        } else {
            baseCodeLength.coerceIn(4, 8) to baseCooldownSeconds.coerceIn(0, 10)
        }
    }

    fun shouldRequireFriction(
        componentKey: String,
        settings: LauncherSettings,
        focusLockActive: Boolean = false,
        effectiveModeOverride: FrictionMode? = null,
        packageUsageMinutesToday: Map<String, Long> = emptyMap()
    ): Boolean {
        if (isDailyLimitExceeded(componentKey, settings, packageUsageMinutesToday)) {
            return true
        }
        if (focusLockActive && componentKey !in settings.pinnedComponents) {
            return true
        }
        val mode = effectiveModeOverride ?: settings.frictionMode
        return when (mode) {
            FrictionMode.OFF -> false
            FrictionMode.NON_ESSENTIALS -> componentKey !in settings.pinnedComponents
            FrictionMode.SELECTED_ONLY -> componentKey in settings.guardedComponents
        }
    }

    /**
     * Generates a random numeric friction code of [length] (clamped 4..8) avoiding
     * trivial repeated digits (e.g. 1111) or immediate adjacent repeats when possible.
     */
    fun generateCode(length: Int, random: Random = Random.Default): String {
        val safeLength = length.coerceIn(4, 8)
        val sb = StringBuilder(safeLength)
        var lastDigit = -1
        repeat(safeLength) {
            var digit = random.nextInt(0, 10)
            if (digit == lastDigit) {
                digit = (digit + 1 + random.nextInt(0, 9)) % 10
            }
            sb.append(digit)
            lastDigit = digit
        }
        return sb.toString()
    }

    fun evaluateInput(expected: String, currentInput: String): FrictionEvaluation {
        if (currentInput.isEmpty()) return FrictionEvaluation.IN_PROGRESS
        if (!expected.startsWith(currentInput)) return FrictionEvaluation.MISMATCHED
        return if (currentInput.length == expected.length) {
            FrictionEvaluation.MATCHED
        } else {
            FrictionEvaluation.IN_PROGRESS
        }
    }
}
