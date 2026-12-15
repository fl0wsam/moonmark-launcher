package dev.moonmark.launcher

import dev.moonmark.launcher.domain.AppFilterLogic
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.ChecklistCodec
import dev.moonmark.launcher.model.ChecklistItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFilterAndChecklistTest {

    private val fixtures = listOf(
        AppEntry("com.spotify.music", ".Main", "Spotify"),
        AppEntry("com.android.settings", ".Settings", "Settings"),
        AppEntry("com.calc.pro", ".Main", "Super Calc"),
        AppEntry("com.num.app", ".Main", "1Password"),
        AppEntry("com.android.camera", ".Cam", "Camera"),
        AppEntry("com.android.dialer", ".Dialer", "Phone")
    )

    @Test
    fun filterExcludesHiddenAndPrioritizesPrefixMatches() {
        val result = AppFilterLogic.filterAndRank(
            apps = fixtures,
            query = "ca",
            hiddenComponents = setOf("com.android.settings/.Settings")
        )
        assertEquals(listOf("Camera", "Super Calc"), result.map { it.label })
    }

    @Test
    fun groupBySectionPlacesHashLast() {
        val sorted = AppFilterLogic.filterAndRank(fixtures, "", emptySet())
        val sections = AppFilterLogic.groupBySection(sorted)
        assertEquals(listOf('C', 'P', 'S', '#'), sections.map { it.letter })
    }

    @Test
    fun smartDefaultEssentialsPrefersCoreUtilities() {
        val defaults = AppFilterLogic.pickSmartDefaultEssentials(fixtures, limit = 4)
        assertTrue("com.android.dialer/.Dialer" in defaults)
        assertTrue("com.android.camera/.Cam" in defaults)
        assertTrue("com.android.settings/.Settings" in defaults)
    }

    @Test
    fun checklistCodecRoundTripsSpecialCharacters() {
        val original = listOf(
            ChecklistItem("id-1", "Buy\tcoffee & milk\nnow", completed = false, createdAt = 100L),
            ChecklistItem("id-2", "C:\\path\\to\\note", completed = true, createdAt = 200L)
        )
        val encoded = ChecklistCodec.encode(original)
        val decoded = ChecklistCodec.decode(encoded)
        assertEquals(original, decoded)
    }
}
