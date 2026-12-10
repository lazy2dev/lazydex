package app.lazydex.util

import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import app.lazydex.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class CrashLogUtil(private val context: Context) {

    suspend fun dumpLogs(exception: Throwable? = null) = withContext(Dispatchers.IO + NonCancellable) {
        try {
            val file = File(context.cacheDir, "lazydex_crash_logs.txt").apply {
                if (exists()) delete()
                createNewFile()
            }

            file.appendText(getDebugInfo() + "\n\n")
            exception?.let {
                val trace = it.message?.takeIf { msg -> msg.contains("\n\tat ") } ?: it.stackTraceToString()
                file.appendText("$trace\n\n")
            }

            runCatching {
                val process = Runtime.getRuntime().exec(
                    arrayOf("logcat", "*:E", "-d", "-v", "year", "-v", "zone", "-f", file.absolutePath)
                )
                process.waitFor(3, TimeUnit.SECONDS)
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                file,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share crash logs").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        } catch (_: Throwable) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Failed to get logs", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun getDebugInfo(): String {
        val now = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        return """
            App ID: ${BuildConfig.APPLICATION_ID}
            App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})
            Android version: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}; build ${Build.DISPLAY})
            Device brand: ${Build.BRAND}
            Device manufacturer: ${Build.MANUFACTURER}
            Device name: ${Build.DEVICE} (${Build.PRODUCT})
            Device model: ${Build.MODEL}
            Current time: $now
        """.trimIndent()
    }
}
