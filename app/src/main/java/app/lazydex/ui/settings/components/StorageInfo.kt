package app.lazydex.ui.settings.components

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File

private const val SECONDARY_ITEM_ALPHA = 0.78f

/**
 * Returns normalized used-storage progress in `[0f, 1f]`, guarding against invalid or zero totals.
 */
internal fun computeStorageProgress(availableBytes: Long, totalBytes: Long): Float {
    if (totalBytes <= 0L || availableBytes < 0L) return 0f
    return (1f - (availableBytes / totalBytes.toFloat())).coerceIn(0f, 1f)
}

internal fun getMountedStorageVolumes(context: Context): List<File> {
    val external = context.getExternalFilesDirs(null)
        .filterNotNull()
        .mapNotNull { dir ->
            val root = File(dir.absolutePath.substringBefore("/Android/"))
            val state = runCatching { Environment.getExternalStorageState(root) }.getOrNull()
            if (state == Environment.MEDIA_MOUNTED || state == Environment.MEDIA_MOUNTED_READ_ONLY) {
                root
            } else {
                null
            }
        }
        .distinctBy { it.absolutePath }
    return external.ifEmpty { listOf(context.filesDir) }
}

private fun getAvailableStorageSpace(file: File): Long = try {
    val stat = StatFs(file.absolutePath)
    stat.availableBlocksLong * stat.blockSizeLong
} catch (_: Exception) {
    -1L
}

private fun getTotalStorageSpace(file: File): Long = try {
    val stat = StatFs(file.absolutePath)
    stat.blockCountLong * stat.blockSizeLong
} catch (_: Exception) {
    -1L
}

/**
 * Komikku 1:1 multi-volume storage usage indicator.
 */
@Composable
fun StorageInfo(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val storages = remember(context) { getMountedStorageVolumes(context) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        storages.forEach { volume ->
            StorageVolumeItem(file = volume)
        }
    }
}

@Composable
private fun StorageVolumeItem(
    file: File,
) {
    val context = LocalContext.current

    val available = remember(file) { getAvailableStorageSpace(file) }
    val total = remember(file) { getTotalStorageSpace(file) }
    val availableText = remember(available) {
        if (available >= 0L) Formatter.formatFileSize(context, available) else "—"
    }
    val totalText = remember(total) {
        if (total >= 0L) Formatter.formatFileSize(context, total) else "—"
    }
    val progress = remember(available, total) {
        computeStorageProgress(availableBytes = available, totalBytes = total)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = file.absolutePath,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )

        LinearProgressIndicator(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .fillMaxWidth()
                .height(12.dp),
            progress = { progress },
        )

        Text(
            text = "Available: $availableText / Total: $totalText",
            modifier = Modifier.alpha(SECONDARY_ITEM_ALPHA),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
