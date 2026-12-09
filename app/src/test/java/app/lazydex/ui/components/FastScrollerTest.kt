package app.lazydex.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FastScrollerTest {

    @Test
    fun `proportion is 0 at top of grid`() {
        val result = computeGridScrollProportion(
            scrollOffset = 0,
            scrollRange = 2400,
            viewportHeightPx = 800f,
        )
        assertEquals(0f, result, 0.0001f)
    }

    @Test
    fun `proportion reaches 1 when scrolled to bottom of grid`() {
        // Scrollable distance = 2400 - 800 = 1600
        val result = computeGridScrollProportion(
            scrollOffset = 1600,
            scrollRange = 2400,
            viewportHeightPx = 800f,
        )
        assertEquals(1f, result, 0.0001f)
    }

    @Test
    fun `proportion clamps safely when content fits within viewport`() {
        val result = computeGridScrollProportion(
            scrollOffset = 0,
            scrollRange = 600,
            viewportHeightPx = 800f,
        )
        assertEquals(0f, result, 0.0001f)
    }

    @Test
    fun `proportion clamps to 1 on slight item height overestimate`() {
        val result = computeGridScrollProportion(
            scrollOffset = 1700,
            scrollRange = 2400,
            viewportHeightPx = 800f,
        )
        assertEquals(1f, result, 0.0001f)
    }

    @Test
    fun `list proportion is 0 at top of list`() {
        val result = computeListScrollProportion(
            remainingSections = 20f,
            maxRemainingSections = 20f,
        )
        assertEquals(0f, result, 0.0001f)
    }

    @Test
    fun `list proportion is 0_5 halfway down list`() {
        val result = computeListScrollProportion(
            remainingSections = 10f,
            maxRemainingSections = 20f,
        )
        assertEquals(0.5f, result, 0.0001f)
    }

    @Test
    fun `list proportion reaches 1 at bottom of list`() {
        val result = computeListScrollProportion(
            remainingSections = 0f,
            maxRemainingSections = 20f,
        )
        assertEquals(1f, result, 0.0001f)
    }

    @Test
    fun `list proportion guards zero maxRemainingSections and clamps`() {
        assertEquals(0f, computeListScrollProportion(remainingSections = 5f, maxRemainingSections = 0f), 0.0001f)
        assertEquals(0f, computeListScrollProportion(remainingSections = 25f, maxRemainingSections = 20f), 0.0001f)
        assertEquals(1f, computeListScrollProportion(remainingSections = -2f, maxRemainingSections = 20f), 0.0001f)
    }
}
