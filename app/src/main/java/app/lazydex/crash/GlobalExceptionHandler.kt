package app.lazydex.crash

import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

class GlobalExceptionHandler private constructor(
    private val applicationContext: Context,
    private val defaultHandler: Thread.UncaughtExceptionHandler?,
    private val activityToBeLaunched: Class<*>,
) : Thread.UncaughtExceptionHandler {

    object ThrowableSerializer : KSerializer<Throwable> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor("Throwable", PrimitiveKind.STRING)

        override fun deserialize(decoder: Decoder): Throwable =
            Throwable(message = decoder.decodeString())

        override fun serialize(encoder: Encoder, value: Throwable) =
            encoder.encodeString(value.stackTraceToString())
    }

    override fun uncaughtException(thread: Thread, exception: Throwable) {
        Log.e(TAG, "Uncaught exception on thread ${thread.name}", exception)
        runCatching {
            launchActivity(applicationContext, activityToBeLaunched, exception)
        }.onFailure {
            Log.e(TAG, "Failed to launch crash activity", it)
        }
        defaultHandler?.uncaughtException(thread, exception)
    }

    private fun launchActivity(
        applicationContext: Context,
        activity: Class<*>,
        exception: Throwable,
    ) {
        val intent = Intent(applicationContext, activity).apply {
            putExtra(INTENT_EXTRA, Json.encodeToString(ThrowableSerializer, exception))
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        applicationContext.startActivity(intent)
    }

    companion object {
        private const val TAG = "GlobalExceptionHandler"
        internal const val INTENT_EXTRA = "Throwable"

        fun initialize(
            applicationContext: Context,
            activityToBeLaunched: Class<*>,
        ) {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current is GlobalExceptionHandler) return
            val handler = GlobalExceptionHandler(
                applicationContext,
                current,
                activityToBeLaunched,
            )
            Thread.setDefaultUncaughtExceptionHandler(handler)
        }

        fun getThrowableFromIntent(intent: Intent): Throwable? {
            return decodeThrowable(intent.getStringExtra(INTENT_EXTRA))
        }

        internal fun decodeThrowable(raw: String?): Throwable? {
            if (raw == null) return null
            return try {
                Json.decodeFromString(ThrowableSerializer, raw)
            } catch (e: Exception) {
                Log.e(TAG, "Wasn't able to retrieve throwable from intent", e)
                null
            }
        }
    }
}
