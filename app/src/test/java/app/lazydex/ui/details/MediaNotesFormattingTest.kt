package app.lazydex.ui.details.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun `toggleWrap unwraps when cursor or selection sits inside delimiters`() {
        val boldCursor = TextFieldValue("**word**", TextRange(4))
        val boldUnwrapped = applyNotesFormatting(boldCursor, NotesFormatAction.BOLD)
        assertEquals("word", boldUnwrapped.text)
        assertEquals(TextRange(2), boldUnwrapped.selection)
        assertFalse(NotesFormatAction.BOLD in activeFormatActions(boldUnwrapped))

        val boldInnerSel = TextFieldValue("hello **word**", TextRange(8, 12))
        val boldSelUnwrapped = applyNotesFormatting(boldInnerSel, NotesFormatAction.BOLD)
        assertEquals("hello word", boldSelUnwrapped.text)
        assertEquals(TextRange(6, 10), boldSelUnwrapped.selection)

        val italicCursor = TextFieldValue("*word*", TextRange(3))
        val italicUnwrapped = applyNotesFormatting(italicCursor, NotesFormatAction.ITALIC)
        assertEquals("word", italicUnwrapped.text)
        assertEquals(TextRange(2), italicUnwrapped.selection)

        val underlineCursor = TextFieldValue("<u>word</u>", TextRange(5))
        val underlineUnwrapped = applyNotesFormatting(underlineCursor, NotesFormatAction.UNDERLINE)
        assertEquals("word", underlineUnwrapped.text)
        assertEquals(TextRange(2), underlineUnwrapped.selection)

        val tripleBold = applyNotesFormatting(TextFieldValue("***word***", TextRange(5)), NotesFormatAction.BOLD)
        assertEquals("*word*", tripleBold.text)
        assertEquals(TextRange(3), tripleBold.selection)

        val tripleItalic = applyNotesFormatting(TextFieldValue("***word***", TextRange(5)), NotesFormatAction.ITALIC)
        assertEquals("**word**", tripleItalic.text)
        assertEquals(TextRange(4), tripleItalic.selection)

        val emptyBold = applyNotesFormatting(TextFieldValue("****", TextRange(2)), NotesFormatAction.BOLD)
        assertEquals("", emptyBold.text)
        assertEquals(TextRange(0), emptyBold.selection)

        val emptyItalic = applyNotesFormatting(TextFieldValue("**", TextRange(1)), NotesFormatAction.ITALIC)
        assertEquals("", emptyItalic.text)
        assertEquals(TextRange(0), emptyItalic.selection)

        val emptyUnderline = applyNotesFormatting(TextFieldValue("<u></u>", TextRange(3)), NotesFormatAction.UNDERLINE)
        assertEquals("", emptyUnderline.text)
        assertEquals(TextRange(0), emptyUnderline.selection)
    }

    @Test
    fun `italic on bold selection wraps to triple stars instead of stripping`() {
        val result = applyNotesFormatting(
            TextFieldValue("**word**", TextRange(0, 8)),
            NotesFormatAction.ITALIC,
        )
        assertEquals("***word***", result.text)
        assertEquals(TextRange(1, 9), result.selection)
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

    @Test
    fun `toggleLinePrefix clamps cursor at column 0 and mid-doc without crashing`() {
        val col0 = TextFieldValue("1. item", TextRange(0))
        val col0Result = applyNotesFormatting(col0, NotesFormatAction.BULLET_LIST)
        assertEquals("- item", col0Result.text)
        assertEquals(TextRange(0), col0Result.selection)

        val multiDigit = TextFieldValue("10. item", TextRange(1))
        val multiDigitResult = applyNotesFormatting(multiDigit, NotesFormatAction.BULLET_LIST)
        assertEquals("- item", multiDigitResult.text)
        assertEquals(TextRange(0), multiDigitResult.selection)

        val midDoc = TextFieldValue("line one\n1. second", TextRange(9))
        val midDocResult = applyNotesFormatting(midDoc, NotesFormatAction.BULLET_LIST)
        assertEquals("line one\n- second", midDocResult.text)
        assertEquals(TextRange(9), midDocResult.selection)
    }

    @Test
    fun `parseNotesAnnotatedString renders all 5 formats and matches visibleNotesLength`() {
        val raw = "**bold** *italic* <u>under</u>\n- bullet\n1. numbered"
        val parsed = parseNotesAnnotatedString(raw)

        assertEquals("bold italic under\n• bullet\n1. numbered", parsed.text)
        assertEquals(parsed.text.length, visibleNotesLength(raw))
        assertTrue(parsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && parsed.text.substring(it.start, it.end) == "bold" })
        assertTrue(parsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic && parsed.text.substring(it.start, it.end) == "italic" })
        assertTrue(parsed.spanStyles.any { it.item.textDecoration == TextDecoration.Underline && parsed.text.substring(it.start, it.end) == "under" })
        assertEquals(2, parsed.paragraphStyles.size)

        val sample = "**Great arc** around *ch 45*."
        assertEquals(23, visibleNotesLength(sample))
        assertEquals(parseNotesAnnotatedString(sample).text.length, visibleNotesLength(sample))
    }

    @Test
    fun `parseNotesAnnotatedString handles nested bold and italic`() {
        val nested = "**bold *and italic* here**"
        val parsed = parseNotesAnnotatedString(nested)
        assertEquals("bold and italic here", parsed.text)
        assertTrue(parsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 20 })
        assertTrue(parsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic && parsed.text.substring(it.start, it.end) == "and italic" })

        val trailing = "**bold *italic***"
        val trailingParsed = parseNotesAnnotatedString(trailing)
        assertEquals("bold italic", trailingParsed.text)
        assertTrue(trailingParsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 11 })
        assertTrue(trailingParsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic && trailingParsed.text.substring(it.start, it.end) == "italic" })

        val triple = "***both***"
        val tripleParsed = parseNotesAnnotatedString(triple)
        assertEquals("both", tripleParsed.text)
        assertTrue(tripleParsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && parsedEquals(tripleParsed, it.start, it.end, "both") })
        assertTrue(tripleParsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic && parsedEquals(tripleParsed, it.start, it.end, "both") })

        val nestedOpenBold = "***bold* more**"
        val nestedOpenBoldParsed = parseNotesAnnotatedString(nestedOpenBold)
        assertEquals("bold more", nestedOpenBoldParsed.text)
        assertTrue(nestedOpenBoldParsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && parsedEquals(nestedOpenBoldParsed, it.start, it.end, "bold more") })
        assertTrue(nestedOpenBoldParsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic && parsedEquals(nestedOpenBoldParsed, it.start, it.end, "bold") })

        val nestedOpenItalic = "***italic** more*"
        val nestedOpenItalicParsed = parseNotesAnnotatedString(nestedOpenItalic)
        assertEquals("italic more", nestedOpenItalicParsed.text)
        assertTrue(nestedOpenItalicParsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic && parsedEquals(nestedOpenItalicParsed, it.start, it.end, "italic more") })
        assertTrue(nestedOpenItalicParsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && parsedEquals(nestedOpenItalicParsed, it.start, it.end, "italic") })

        // Round-trip unwrap on nested opening triple-star spans
        val unwrappedInnerItalic = applyNotesFormatting(TextFieldValue(nestedOpenBold, TextRange(3, 7)), NotesFormatAction.ITALIC)
        assertEquals("**bold more**", unwrappedInnerItalic.text)
        val unwrappedOuterBold = applyNotesFormatting(unwrappedInnerItalic, NotesFormatAction.BOLD)
        assertEquals("bold more", unwrappedOuterBold.text)

        val unwrappedInnerBold = applyNotesFormatting(TextFieldValue(nestedOpenItalic, TextRange(3, 9)), NotesFormatAction.BOLD)
        assertEquals("*italic more*", unwrappedInnerBold.text)
        val unwrappedOuterItalic = applyNotesFormatting(unwrappedInnerBold, NotesFormatAction.ITALIC)
        assertEquals("italic more", unwrappedOuterItalic.text)
    }

    @Test
    fun `selecting across two separate spans does not strip outer markers or report active`() {
        val twoBold = TextFieldValue("**foo** **bar**", TextRange(0, 15))
        assertFalse(NotesFormatAction.BOLD in activeFormatActions(twoBold))
        val boldResult = applyNotesFormatting(twoBold, NotesFormatAction.BOLD)
        assertFalse(boldResult.text == "foo** **bar")

        val twoItalic = TextFieldValue("*foo* *bar*", TextRange(0, 11))
        assertFalse(NotesFormatAction.ITALIC in activeFormatActions(twoItalic))
        val italicResult = applyNotesFormatting(twoItalic, NotesFormatAction.ITALIC)
        assertFalse(italicResult.text == "foo* *bar")

        val twoUnderline = TextFieldValue("<u>a</u> <u>b</u>", TextRange(0, 17))
        assertFalse(NotesFormatAction.UNDERLINE in activeFormatActions(twoUnderline))
        val underlineResult = applyNotesFormatting(twoUnderline, NotesFormatAction.UNDERLINE)
        assertFalse(underlineResult.text == "a</u> <u>b")
    }

    @Test
    fun `parseNotesAnnotatedString and VisualTransformation handle malformed tokens safely`() {
        val unclosed = "**open <u>tag"
        assertEquals(unclosed, parseNotesAnnotatedString(unclosed).text)
        assertEquals(unclosed.length, visibleNotesLength(unclosed))

        val overlapping = "**a <u>b** c</u>"
        val overlapParsed = parseNotesAnnotatedString(overlapping)
        assertEquals("a <u>b c</u>", overlapParsed.text)
        assertTrue(overlapParsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && parsedEquals(overlapParsed, it.start, it.end, "a <u>b") })

        val unmatchedTriple = "***unclosed"
        assertEquals(unmatchedTriple, parseNotesAnnotatedString(unmatchedTriple).text)

        val emptyBold = "****"
        assertEquals(emptyBold, parseNotesAnnotatedString(emptyBold).text)

        val raw = "**bold** *italic* <u>u</u>\n- a\n1. b"
        val transformed = notesVisualTransformation(Color.Gray).filter(AnnotatedString(raw))
        assertEquals(raw, transformed.text.text)
        assertEquals(OffsetMapping.Identity, transformed.offsetMapping)
        assertTrue(transformed.text.spanStyles.any { it.item.color == Color.Gray && raw.substring(it.start, it.end) == "**" })
        assertTrue(transformed.text.spanStyles.any { it.item.fontWeight == FontWeight.Bold && raw.substring(it.start, it.end) == "bold" })
    }

    @Test
    fun `activeFormatActions detects inline, list, empty pair, and triple-star states`() {
        assertEquals(
            setOf(NotesFormatAction.BOLD),
            activeFormatActions(TextFieldValue("**word**", TextRange(4))),
        )
        assertEquals(
            setOf(NotesFormatAction.ITALIC),
            activeFormatActions(TextFieldValue("*word*", TextRange(3))),
        )
        assertEquals(
            setOf(NotesFormatAction.UNDERLINE),
            activeFormatActions(TextFieldValue("<u>word</u>", TextRange(5))),
        )
        assertEquals(
            setOf(NotesFormatAction.BOLD, NotesFormatAction.ITALIC),
            activeFormatActions(TextFieldValue("***word***", TextRange(5))),
        )
        assertEquals(
            setOf(NotesFormatAction.BOLD),
            activeFormatActions(TextFieldValue("****", TextRange(2))),
        )
        assertEquals(
            setOf(NotesFormatAction.ITALIC),
            activeFormatActions(TextFieldValue("**", TextRange(1))),
        )
        assertEquals(
            setOf(NotesFormatAction.UNDERLINE),
            activeFormatActions(TextFieldValue("<u></u>", TextRange(3))),
        )
        assertEquals(
            setOf(NotesFormatAction.BULLET_LIST, NotesFormatAction.BOLD),
            activeFormatActions(TextFieldValue("- **hi**", TextRange(5))),
        )
        assertEquals(
            setOf(NotesFormatAction.NUMBERED_LIST),
            activeFormatActions(TextFieldValue("12. item", TextRange(4))),
        )
        assertEquals(
            emptySet<NotesFormatAction>(),
            activeFormatActions(TextFieldValue("**unclosed", TextRange(4))),
        )
    }

    private fun parsedEquals(annotated: AnnotatedString, start: Int, end: Int, expected: String): Boolean =
        annotated.text.substring(start, end) == expected
}
