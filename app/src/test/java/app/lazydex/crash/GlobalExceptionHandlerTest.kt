package app.lazydex.crash

import kotlinx.serialization.json.Json
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalExceptionHandlerTest {

    @Test
    fun `ThrowableSerializer preserves stack trace across round-trip`() {
        val original = IllegalStateException("boom")
        val encoded = Json.encodeToString(GlobalExceptionHandler.ThrowableSerializer, original)
        val decoded = Json.decodeFromString(GlobalExceptionHandler.ThrowableSerializer, encoded)

        val message = decoded.message
        assertNotNull(message)
        assertTrue(message!!.contains("IllegalStateException: boom"))
        assertTrue(message.contains("GlobalExceptionHandlerTest"))
    }

    @Test
    fun `decodeThrowable decodes serialized throwable`() {
        val encoded = Json.encodeToString(
            GlobalExceptionHandler.ThrowableSerializer,
            RuntimeException("crash-test"),
        )

        val decoded = GlobalExceptionHandler.decodeThrowable(encoded)
        assertNotNull(decoded)
        assertTrue(decoded!!.message!!.contains("RuntimeException: crash-test"))
    }

    @Test
    fun `decodeThrowable returns null when input is null or invalid`() {
        assertNull(GlobalExceptionHandler.decodeThrowable(null))
        assertNull(GlobalExceptionHandler.decodeThrowable("{not-valid-json"))
    }
}
