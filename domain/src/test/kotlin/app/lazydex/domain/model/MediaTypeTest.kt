package app.lazydex.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTypeTest {

    @Test
    fun resolveMediaType_resolvesSubtypesCorrectly() {
        assertEquals(MediaType.MANGA, resolveMediaType("typ_manhwa"))
        assertEquals(MediaType.MANGA, resolveMediaType("typ_manhua"))
        assertEquals(MediaType.MANGA, resolveMediaType("typ_manga_jp"))
        assertEquals(MediaType.MANGA, resolveMediaType("typ_manga"))
        assertEquals(MediaType.MANGA, resolveMediaType("MANGA"))
        assertEquals(MediaType.NOVEL, resolveMediaType("typ_novel_cn"))
        assertEquals(MediaType.NOVEL, resolveMediaType("typ_novel_kr"))
        assertEquals(MediaType.NOVEL, resolveMediaType("typ_novel_ln"))
        assertEquals(MediaType.NOVEL, resolveMediaType("typ_novel"))
        assertEquals(MediaType.ANIME, resolveMediaType("typ_anime_series"))
        assertEquals(MediaType.ANIME, resolveMediaType("typ_anime_movie"))
        assertEquals(MediaType.ANIME, resolveMediaType("typ_anime"))
        assertEquals(MediaType.GAME, resolveMediaType("typ_game"))
        assertEquals(MediaType.MOVIE, resolveMediaType("typ_movie"))
        assertEquals(MediaType.TV, resolveMediaType("typ_tv"))
        assertEquals(MediaType.NOVEL, resolveMediaType(null))
    }

    @Test
    fun isBuiltInTypeId_distinguishesBuiltInsAndCustomTypes() {
        assertTrue(isBuiltInTypeId("NOVEL"))
        assertTrue(isBuiltInTypeId("manga"))
        assertTrue(isBuiltInTypeId("typ_manhwa"))
        assertFalse(isBuiltInTypeId("CUSTOM_AUDIOBOOK"))
        assertFalse(isBuiltInTypeId(""))
        assertFalse(isBuiltInTypeId(null))
    }

    @Test
    fun validateTypeName_rejectsReservedBuiltInsAndDuplicatesCaseInsensitively() {
        val existing = listOf(
            TypeConfig(id = "NOVEL", name = "Novel", isBuiltIn = true),
            TypeConfig(id = "CUSTOM_1", name = "Audiobooks", isBuiltIn = false),
        )
        assertNotNull(validateTypeName("", existing))
        assertNotNull(validateTypeName("Novel", existing))
        assertNotNull(validateTypeName("NOVEL", existing))
        assertNotNull(validateTypeName("novel", existing))
        assertNotNull(validateTypeName("audiobooks", existing))
        assertNull(validateTypeName("Novel", existing, editingId = "NOVEL"))
        assertNull(validateTypeName("Audiobooks", existing, editingId = "CUSTOM_1"))
        assertNull(validateTypeName("Podcasts", existing))
    }
}
