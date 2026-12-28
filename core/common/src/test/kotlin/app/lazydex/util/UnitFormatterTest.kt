package app.lazydex.util

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitFormatterTest {

    @Test
    fun `pluralizes regular units`() {
        assertEquals("Chapters", pluralizeUnit("Chapter"))
        assertEquals("Episodes", pluralizeUnit("Episode"))
        assertEquals("Movies", pluralizeUnit("Movie"))
        assertEquals("Hours", pluralizeUnit("Hour"))
        assertEquals("Volumes", pluralizeUnit("Volume"))
        assertEquals("Pages", pluralizeUnit("Page"))
        assertEquals("Days", pluralizeUnit("Day"))
    }

    @Test
    fun `pluralizes sibilant and consonant-y units`() {
        assertEquals("Entries", pluralizeUnit("Entry"))
        assertEquals("Stories", pluralizeUnit("Story"))
        assertEquals("Boxes", pluralizeUnit("Box"))
        assertEquals("Batches", pluralizeUnit("Batch"))
        assertEquals("Wishes", pluralizeUnit("Wish"))
        assertEquals("Quizzes", pluralizeUnit("Quiz"))
    }

    @Test
    fun `preserves invariant, already-plural, empty, and casing`() {
        assertEquals("Series", pluralizeUnit("Series"))
        assertEquals("Chapters", pluralizeUnit("Chapters"))
        assertEquals("", pluralizeUnit(""))
        assertEquals("", pluralizeUnit("   "))
        assertEquals("entries", pluralizeUnit("  entry  "))
        assertEquals("ENTRIES", pluralizeUnit("ENTRY"))
        assertEquals("BOXES", pluralizeUnit("BOX"))
        assertEquals("CHAPTERS", pluralizeUnit("CHAPTER"))
    }
}
