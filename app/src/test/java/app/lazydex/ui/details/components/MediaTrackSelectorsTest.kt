package app.lazydex.ui.details.components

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
}
