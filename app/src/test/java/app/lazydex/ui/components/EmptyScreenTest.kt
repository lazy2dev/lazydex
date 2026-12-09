package app.lazydex.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmptyScreenTest {

    @Test
    fun `ErrorFaces matches Komikku 12-face catalog with no blanks`() {
        assertEquals(12, ErrorFaces.size)
        assertTrue(ErrorFaces.all { it.isNotBlank() })
        assertEquals(ErrorFaces.size, ErrorFaces.distinct().size)
    }

    @Test
    fun `EmptyScreenAction holds label icon and callback`() {
        var clicked = false
        val action = EmptyScreenAction(
            label = "Retry",
            icon = Icons.Outlined.Refresh,
            onClick = { clicked = true },
        )

        assertEquals("Retry", action.label)
        assertEquals(Icons.Outlined.Refresh, action.icon)
        action.onClick()
        assertTrue(clicked)
    }
}
