package app.lazydex.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchToolbarTest {

    @Test
    fun `actionModeCounter greater than zero takes precedence over search and regular`() {
        assertEquals(
            SearchToolbarMode.ACTION_MODE,
            resolveSearchToolbarMode(actionModeCounter = 1, searchQuery = null),
        )
        assertEquals(
            SearchToolbarMode.ACTION_MODE,
            resolveSearchToolbarMode(actionModeCounter = 3, searchQuery = "naruto"),
        )
    }

    @Test
    fun `non-null searchQuery activates search mode when no selection active`() {
        assertEquals(
            SearchToolbarMode.SEARCH,
            resolveSearchToolbarMode(actionModeCounter = 0, searchQuery = ""),
        )
        assertEquals(
            SearchToolbarMode.SEARCH,
            resolveSearchToolbarMode(actionModeCounter = 0, searchQuery = "frieren"),
        )
    }

    @Test
    fun `null searchQuery and zero selection activates regular mode`() {
        assertEquals(
            SearchToolbarMode.REGULAR,
            resolveSearchToolbarMode(actionModeCounter = 0, searchQuery = null),
        )
        assertEquals(
            SearchToolbarMode.REGULAR,
            resolveSearchToolbarMode(actionModeCounter = -1, searchQuery = null),
        )
    }
}
