package app.lazydex.ui.details.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaNotesFormattingTest {

    @Test
    fun `bold wraps selected text and unwraps when already bold`() {
        val initial = TextFieldValue("hello world", TextRange(6, 11))
        val wrapped = applyNotesFormatting(initial, NotesFormatAction.BOLD)
        assertEquals("hello **world**", wrapped.text)
        assertEquals(TextRange(8, 13), wrapped.selection)

        val unwrapped = applyNotesFormatting(
            TextFieldValue("hello **world**", TextRange(6, 15)),
            NotesFormatAction.BOLD,
        )
        assertEquals("hello world", unwrapped.text)
        assertEquals(TextRange(6, 11), unwrapped.selection)
    }

    @Test
    fun `italic inserts pair and places cursor inside when selection is collapsed`() {
        val initial = TextFieldValue("hi ", TextRange(3))
        val result = applyNotesFormatting(initial, NotesFormatAction.ITALIC)
        assertEquals("hi **", result.text)
        assertEquals(TextRange(4), result.selection)
    }

    @Test
    fun `underline wraps selection`() {
        val initial = TextFieldValue("note", TextRange(0, 4))
        val result = applyNotesFormatting(initial, NotesFormatAction.UNDERLINE)
        assertEquals("<u>note</u>", result.text)
        assertEquals(TextRange(3, 7), result.selection)
    }

    @Test
    fun `bullet and numbered list toggle and switch line prefix cleanly`() {
        val initial = TextFieldValue("first line\nsecond line", TextRange(15))
        val bulleted = applyNotesFormatting(initial, NotesFormatAction.BULLET_LIST)
        assertEquals("first line\n- second line", bulleted.text)
        assertEquals(TextRange(17), bulleted.selection)

        val switched = applyNotesFormatting(bulleted, NotesFormatAction.NUMBERED_LIST)
        assertEquals("first line\n1. second line", switched.text)
        assertEquals(TextRange(18), switched.selection)

        val removed = applyNotesFormatting(switched, NotesFormatAction.NUMBERED_LIST)
        assertEquals("first line\nsecond line", removed.text)
        assertEquals(TextRange(15), removed.selection)
    }
}
