package app.lazydex.ui.details.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaTrackSelectorsTest {

    @Test
    fun `scoreToWheelIndex maps null and zero to 0`() {
        assertEquals(0, scoreToWheelIndex(null))
        assertEquals(0, scoreToWheelIndex(0.0))
    }

    @Test
    fun `scoreToWheelIndex preserves tenth-star precision and clamps bounds`() {
        assertEquals(1, scoreToWheelIndex(0.1))
        assertEquals(42, scoreToWheelIndex(4.2))
        assertEquals(50, scoreToWheelIndex(5.0))
        assertEquals(0, scoreToWheelIndex(-1.0))
        assertEquals(50, scoreToWheelIndex(9.9))
    }

    @Test
    fun `wheelIndexToScore maps 0 to null and 1-50 to tenths`() {
        assertNull(wheelIndexToScore(0))
        assertNull(wheelIndexToScore(-5))
        assertEquals(0.1, wheelIndexToScore(1)!!, 1e-6)
        assertEquals(4.2, wheelIndexToScore(42)!!, 1e-6)
        assertEquals(5.0, wheelIndexToScore(50)!!, 1e-6)
        assertEquals(5.0, wheelIndexToScore(99)!!, 1e-6)
    }
}
