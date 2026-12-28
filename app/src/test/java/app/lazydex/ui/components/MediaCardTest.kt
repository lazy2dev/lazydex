package app.lazydex.ui.components

import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.UserStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaCardTest {

    @Test
    fun `resolveFormatName returns correct standard badges`() {
        assertEquals("Light Novel", resolveFormatName(typeId = "typ_novel_ln"))
        assertEquals("Manhwa", resolveFormatName(typeId = "typ_manhwa"))
        assertEquals("Manhua", resolveFormatName(typeId = "typ_manhua"))
        assertEquals("Web Novel", resolveFormatName(typeId = "typ_novel_cn"))
        assertEquals("Novel", resolveFormatName(typeId = "typ_novel"))
        assertEquals("TV", resolveFormatName(typeId = "typ_tv"))
        assertEquals("TV", resolveFormatName(typeId = "typ_anime"))
        assertEquals("Manga", resolveFormatName(typeId = "typ_manga"))
        assertEquals("Movie", resolveFormatName(typeId = "typ_movie"))
        assertEquals("PC", resolveFormatName(typeId = "typ_game"))
    }

    @Test
    fun `resolveFormatName prioritizes AniList format and custom format`() {
        assertEquals("Custom Badging", resolveFormatName(typeId = "typ_manga", customFormat = "Custom Badging"))
        assertEquals("TV", resolveFormatName(typeId = "typ_anime", extraFormat = "TV"))
        assertEquals("Movie", resolveFormatName(typeId = "typ_anime", extraFormat = "MOVIE"))
        assertEquals("OVA", resolveFormatName(typeId = "typ_anime", extraFormat = "OVA"))
        assertEquals("Light Novel", resolveFormatName(typeId = "typ_novel", extraFormat = "NOVEL"))
        assertEquals("Web Novel", resolveFormatName(typeId = "typ_novel", extraFormat = "NOVEL", countryOfOrigin = "KR"))
        assertEquals("One Shot", resolveFormatName(typeId = "typ_manga", extraFormat = "ONE_SHOT"))
        assertEquals("Manhwa", resolveFormatName(typeId = "typ_manga", extraFormat = "MANGA", countryOfOrigin = "KR"))
        assertEquals("Manhua", resolveFormatName(typeId = "typ_manga", extraFormat = "MANGA", countryOfOrigin = "CN"))
        assertEquals("TV Short", resolveFormatName(typeId = "typ_anime", extraFormat = "TV_SHORT"))
        assertEquals("PC", resolveFormatName(typeId = "typ_game", extraFormat = "PC"))
        assertEquals("Console", resolveFormatName(typeId = "typ_game", extraFormat = "CONSOLE"))
    }

    @Test
    fun `formatCompactProgressBadge handles totals, unknown, negative, and decimal values`() {
        assertEquals("12/200", formatCompactProgressBadge(progress = 12.0, total = 200.0))
        assertEquals("12", formatCompactProgressBadge(progress = 12.0, total = null))
        assertEquals("12", formatCompactProgressBadge(progress = 12.0, total = 0.0))
        assertEquals("0/20", formatCompactProgressBadge(progress = -3.0, total = 20.0))
        assertEquals("12.3/200", formatCompactProgressBadge(progress = 12.3333, total = 200.0))
        assertEquals("12/200", formatCompactProgressBadge(progress = 12.04, total = 200.0))
        assertEquals("12/20.5", formatCompactProgressBadge(progress = 12.0, total = 20.5))
    }

    @Test
    fun `resolvedProgress falls back to currentProgress and totalItems`() {
        val fallbackItem = MediaItem(
            id = "p1",
            title = "Fallback",
            progress = 0.0,
            currentProgress = 7,
            progressTotal = null,
            totalItems = 20,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1L,
            dateAdded = 1L,
        )
        assertEquals(7.0, fallbackItem.resolvedProgress(), 0.001)
        assertEquals(20.0, fallbackItem.resolvedProgressTotal()!!, 0.001)
    }

    @Test
    fun `hasDisplayableScore rejects null, zero, and negative ratings`() {
        assertFalse(hasDisplayableScore(null))
        assertFalse(hasDisplayableScore(0.0))
        assertFalse(hasDisplayableScore(-1.0))
        assertTrue(hasDisplayableScore(0.5))
        assertTrue(hasDisplayableScore(4.5))
    }

    @Test
    fun `hasRemainingProgress depends strictly on progress vs maxProgress`() {
        fun item(progress: Double, total: Double?, status: UserStatus) = MediaItem(
            id = "i",
            title = "T",
            progress = progress,
            progressTotal = total,
            userStatus = status,
            lastUpdated = 1L,
            dateAdded = 1L,
        )

        // Unknown / invalid max progress -> show +
        assertTrue(item(50.0, null, UserStatus.CURRENT).hasRemainingProgress())
        assertTrue(item(50.0, 0.0, UserStatus.COMPLETED).hasRemainingProgress())
        assertTrue(item(5.0, Double.NaN, UserStatus.DROPPED).hasRemainingProgress())

        // Progress < max -> show + regardless of status
        assertTrue(item(4.0, 12.0, UserStatus.COMPLETED).hasRemainingProgress())
        assertTrue(item(1.0, 12.0, UserStatus.DROPPED).hasRemainingProgress())
        assertTrue(item(4.0, 12.0, UserStatus.PAUSED).hasRemainingProgress())
        assertTrue(item(0.0, 1.0, UserStatus.PLANNING).hasRemainingProgress())
        assertTrue(item(-1.0, 12.0, UserStatus.CURRENT).hasRemainingProgress())

        // Progress >= max -> hide + regardless of status
        assertFalse(item(12.0, 12.0, UserStatus.CURRENT).hasRemainingProgress())
        assertFalse(item(12.0, 12.0, UserStatus.REPEATING).hasRemainingProgress())
        assertFalse(item(15.0, 12.0, UserStatus.PAUSED).hasRemainingProgress())
        assertFalse(item(1.0, 1.0, UserStatus.COMPLETED).hasRemainingProgress())
    }

    @Test
    fun `normalizeCountryBadge returns uppercase 2-letter ASCII code or null`() {
        assertEquals("KR", normalizeCountryBadge("kr"))
        assertEquals("JP", normalizeCountryBadge(" jp "))
        assertEquals("CN", normalizeCountryBadge("CN"))
        assertEquals(null, normalizeCountryBadge(null))
        assertEquals(null, normalizeCountryBadge(""))
        assertEquals(null, normalizeCountryBadge("   "))
        assertEquals(null, normalizeCountryBadge("JPN"))
        assertEquals(null, normalizeCountryBadge("K"))
        assertEquals(null, normalizeCountryBadge("12"))
        assertEquals(null, normalizeCountryBadge("K1"))
    }
}
