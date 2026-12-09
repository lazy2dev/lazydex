package app.lazydex.ui.details

import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.UserStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaDetailsViewModelDuplicateTest {

    private fun sampleItem(
        id: String,
        title: String,
        type: MediaType = MediaType.MANGA,
        alternativeTitles: List<String> = emptyList(),
        sourceUrl: String? = null,
    ) = MediaItem(
        id = id,
        mediaType = type,
        title = title,
        alternativeTitles = alternativeTitles,
        sourceUrl = sourceUrl,
        userStatus = UserStatus.CURRENT,
    )

    @Test
    fun `matches case-insensitive trimmed title across all media types`() {
        val existingManga = sampleItem(id = "1", title = "Solo Leveling", type = MediaType.MANGA)
        val existingAnime = sampleItem(id = "2", title = "Solo Leveling", type = MediaType.ANIME)
        val unrelated = sampleItem(id = "3", title = "Omniscient Reader", type = MediaType.NOVEL)

        val result = findDuplicateCandidates(
            title = "  solo leveling ",
            existingItems = listOf(existingManga, existingAnime, unrelated),
        )

        assertEquals(listOf("1", "2"), result.map { it.id })
    }

    @Test
    fun `matches alternative titles in either direction`() {
        val existing = sampleItem(
            id = "1",
            title = "Ore dake Level Up na Ken",
            alternativeTitles = listOf("Solo Leveling", "나 혼자만 레벨업"),
        )

        val matchByTargetTitle = findDuplicateCandidates(
            title = "Solo Leveling",
            existingItems = listOf(existing),
        )
        val matchByTargetAlt = findDuplicateCandidates(
            title = "I Alone Level Up",
            alternativeTitles = listOf("Ore dake Level Up na Ken"),
            existingItems = listOf(existing),
        )

        assertEquals(listOf("1"), matchByTargetTitle.map { it.id })
        assertEquals(listOf("1"), matchByTargetAlt.map { it.id })
    }

    @Test
    fun `matches normalized sourceUrl even when titles differ`() {
        val existing = sampleItem(
            id = "1",
            title = "Different Title",
            sourceUrl = "https://AniList.co/manga/105398/",
        )

        val result = findDuplicateCandidates(
            title = "Completely New Title",
            sourceUrl = "https://anilist.co/manga/105398#overview",
            existingItems = listOf(existing),
        )

        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun `returns empty when no title or url matches`() {
        val existing = sampleItem(
            id = "1",
            title = "Tower of God",
            sourceUrl = "https://anilist.co/manga/85143",
        )

        val result = findDuplicateCandidates(
            title = "The Beginning After the End",
            sourceUrl = "https://anilist.co/manga/107866",
            existingItems = listOf(existing),
        )

        assertTrue(result.isEmpty())
    }
}
