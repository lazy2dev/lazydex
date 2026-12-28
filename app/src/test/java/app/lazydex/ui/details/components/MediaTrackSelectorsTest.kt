package app.lazydex.ui.details.components

import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.TypeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaTrackSelectorsTest {

    @Test
    fun `scoreToWheelIndex maps null and zero to 0`() {
        assertEquals(0, scoreToWheelIndex(null))
        assertEquals(0, scoreToWheelIndex(0.0))
        assertEquals(0, scoreToWheelIndex(-1.0))
    }

    @Test
    fun `scoreToWheelIndex starts at 1_0 star and clamps bounds`() {
        assertEquals(1, scoreToWheelIndex(0.1))
        assertEquals(1, scoreToWheelIndex(1.0))
        assertEquals(33, scoreToWheelIndex(4.2))
        assertEquals(41, scoreToWheelIndex(5.0))
        assertEquals(41, scoreToWheelIndex(9.9))
    }

    @Test
    fun `wheelIndexToScore maps 0 to null and 1-41 to 1_0-5_0`() {
        assertNull(wheelIndexToScore(0))
        assertNull(wheelIndexToScore(-5))
        assertEquals(1.0, wheelIndexToScore(1)!!, 1e-6)
        assertEquals(4.2, wheelIndexToScore(33)!!, 1e-6)
        assertEquals(5.0, wheelIndexToScore(41)!!, 1e-6)
        assertEquals(5.0, wheelIndexToScore(99)!!, 1e-6)
    }

    @Test
    fun `filterSelectableFormats removes duplicate Manga Manhwa Manhua chips`() {
        val mangaFormats = listOf(
            TypeConfig(id = "MANGA", parentId = "MANGA", name = "Manga"),
            TypeConfig(id = "MANHWA", parentId = "MANGA", name = "Manhwa"),
            TypeConfig(id = "MANHUA", parentId = "MANGA", name = "Manhua"),
            TypeConfig(id = "ONE_SHOT", parentId = "MANGA", name = "One Shot"),
        )
        val filtered = filterSelectableFormats("MANGA", "Manga", MediaType.MANGA, mangaFormats)
        assertEquals(listOf("ONE_SHOT"), filtered.map { it.id })
    }

    @Test
    fun `normalizeInitialFormatId maps Manga Manhwa Manhua to null and preserves One Shot`() {
        assertNull(normalizeInitialFormatId("MANGA", "Manga", MediaType.MANGA, "MANGA"))
        assertNull(normalizeInitialFormatId("MANGA", "Manga", MediaType.MANGA, "MANHWA"))
        assertNull(normalizeInitialFormatId("MANGA", "Manga", MediaType.MANGA, "MANHUA"))
        assertEquals("ONE_SHOT", normalizeInitialFormatId("MANGA", "Manga", MediaType.MANGA, "ONE_SHOT"))
    }

    @Test
    fun `formatCollapsedDescription collapses blank lines into spaces`() {
        val raw = "First line.\n\nSecond paragraph.\n   Third line."
        assertEquals("First line. Second paragraph. Third line.", formatCollapsedDescription(raw))
        assertEquals(true, raw.trim().contains('\n'))
    }

    @Test
    fun `buildCountryOriginOptions preserves unknown existing 2-letter code`() {
        val options = buildCountryOriginOptions("us")
        assertEquals(listOf(null, "JP", "KR", "CN", "TW", "US"), options.map { it.first })
    }

    @Test
    fun `progress and repeat helpers preserve built-in labels and support custom types`() {
        assertEquals("Chapters Read", resolveProgressDialogTitle("MANGA", MediaType.MANGA, "Chapter", "Read"))
        assertEquals("Episodes Watched", resolveProgressDialogTitle("ANIME", MediaType.ANIME, "Minute", "Watch"))
        assertEquals("Ep.", resolveProgressUnitLabel("ANIME", MediaType.ANIME, "Minute"))
        assertEquals("Episode", resolveProgressUnitLabel("CUSTOM_POD", MediaType.NOVEL, "Episode"))
        assertEquals("Episodes (Listen)", resolveProgressDialogTitle("CUSTOM_POD", MediaType.NOVEL, "Episode", "Listen"))
        assertEquals("Repeats", resolveRepeatLabel("CUSTOM_POD", MediaType.NOVEL))
        assertEquals("Rereads", resolveRepeatLabel("MANGA", MediaType.MANGA))
        assertEquals("Rewatches", resolveRepeatLabel("ANIME", MediaType.ANIME))
        assertEquals("Replays", resolveRepeatLabel("GAME", MediaType.GAME))
    }
}
