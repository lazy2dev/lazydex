package app.lazydex.ui.settings

import app.lazydex.domain.model.TypeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManageTypesHelpersTest {

    @Test
    fun formatTypeSubtitle_handlesSingularPluralAndDefaults() {
        assertEquals("Chapter • 0 items • Built-in", formatTypeSubtitle("Chapter", 0, isBuiltIn = true))
        assertEquals("Chapter • 1 item • Built-in", formatTypeSubtitle("Chapter", 1, isBuiltIn = true))
        assertEquals("Episode • 12 items", formatTypeSubtitle("Episode", 12, isBuiltIn = false))
        assertEquals("Item • 1 item", formatTypeSubtitle("  ", 1, isBuiltIn = false))
        assertEquals("Item • 2 items", formatTypeSubtitle(null, 2, isBuiltIn = false))
    }

    @Test
    fun hasTypeEditChanged_createModeAlwaysTrue() {
        assertTrue(hasTypeEditChanged(null, "Podcast", "Episode", "Listen", "headphones"))
    }

    @Test
    fun hasTypeEditChanged_normalizesWhitespaceDefaultsAndIconCase() {
        val existing = TypeConfig(
            id = "CUSTOM",
            name = "Podcast",
            unitName = "Item",
            actionVerb = "Track",
            icon = "headphones",
        )
        assertFalse(hasTypeEditChanged(existing, "  Podcast  ", "", "   ", "HEADPHONES"))
        assertTrue(hasTypeEditChanged(existing, "Audio", "Item", "Track", "headphones"))
        assertTrue(hasTypeEditChanged(existing, "Podcast", "Episode", "Track", "headphones"))
        assertTrue(hasTypeEditChanged(existing, "Podcast", "Item", "Listen", "headphones"))
        assertTrue(hasTypeEditChanged(existing, "Podcast", "Item", "Track", "star"))
    }

    @Test
    fun computeReorderedIds_guardsNoOpAndOutOfBounds() {
        val types = listOf(
            TypeConfig(id = "NOVEL", name = "Novel"),
            TypeConfig(id = "MANGA", name = "Manga"),
            TypeConfig(id = "ANIME", name = "Anime"),
        )
        assertNull(computeReorderedIds(types, 1, 1))
        assertNull(computeReorderedIds(types, -1, 1))
        assertNull(computeReorderedIds(types, 0, 5))
        assertEquals(listOf("MANGA", "NOVEL", "ANIME"), computeReorderedIds(types, 0, 1))
        assertEquals(listOf("NOVEL", "ANIME", "MANGA"), computeReorderedIds(types, 2, 1))
    }
}
