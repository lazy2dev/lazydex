package app.lazydex.ui.details.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

enum class EditCoverAction {
    EDIT,
    DELETE,
}

@Composable
fun MediaCoverDialog(
    title: String,
    coverImagePath: String,
    coverImageUrl: String?,
    snackbarHostState: SnackbarHostState,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit,
    onEditClick: (EditCoverAction) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val iconColor = contentColorFor(MaterialTheme.colorScheme.secondaryContainer)
    val dropdownBgColor = MaterialTheme.colorScheme.surfaceVariant

    val localFile = remember(coverImagePath) {
        coverImagePath.trim().takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }
    val remoteUrl = remember(coverImageUrl) {
        coverImageUrl?.trim()?.takeIf { it.isNotBlank() }
    }
    val imageModel: Any? = localFile ?: remoteUrl
    val hasCover = imageModel != null

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Scaffold(
            modifier = modifier.background(Color.Black.copy(alpha = 0.88f)),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = Color.Transparent,
            bottomBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .navigationBarsPadding(),
                ) {
                    ActionsPill {
                        IconButton(onClick = onDismissRequest) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close",
                                tint = iconColor,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    ActionsPill {
                        IconButton(
                            onClick = onShareClick,
                            enabled = hasCover,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Share cover",
                                tint = if (hasCover) iconColor else iconColor.copy(alpha = 0.38f),
                            )
                        }
                        IconButton(
                            onClick = onSaveClick,
                            enabled = hasCover,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = "Save cover",
                                tint = if (hasCover) iconColor else iconColor.copy(alpha = 0.38f),
                            )
                        }
                        Box {
                            var expanded by remember { mutableStateOf(false) }
                            IconButton(
                                onClick = {
                                    if (hasCover) {
                                        expanded = true
                                    } else {
                                        onEditClick(EditCoverAction.EDIT)
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit cover",
                                    tint = iconColor,
                                )
                            }
                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                                offset = DpOffset(8.dp, 0.dp),
                                modifier = Modifier.background(dropdownBgColor),
                            ) {
                                DropdownMenuItem(
                                    text = { Text(text = "Edit") },
                                    onClick = {
                                        expanded = false
                                        onEditClick(EditCoverAction.EDIT)
                                    },
                                    colors = MenuDefaults.itemColors().copy(
                                        textColor = contentColorFor(dropdownBgColor),
                                    ),
                                )
                                DropdownMenuItem(
                                    text = { Text(text = "Delete") },
                                    onClick = {
                                        expanded = false
                                        onEditClick(EditCoverAction.DELETE)
                                    },
                                    colors = MenuDefaults.itemColors().copy(
                                        textColor = contentColorFor(dropdownBgColor),
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { contentPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = contentPadding.calculateBottomPadding())
                    .onSizeChanged { containerSize = it }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            },
                            onTap = {
                                if (scale <= 1.05f) {
                                    onDismissRequest()
                                } else {
                                    scale = 1f
                                    offset = Offset.Zero
                                }
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            if (newScale > 1f) {
                                val maxX = (containerSize.width * (newScale - 1f)) / 2f
                                val maxY = (containerSize.height * (newScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            } else {
                                offset = Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (imageModel != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageModel)
                            .crossfade(true)
                            .build(),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                } else {
                    Text(
                        text = "No cover image",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionsPill(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.95f)),
    ) {
        content()
    }
}

suspend fun saveCoverToGallery(
    context: Context,
    title: String,
    coverImagePath: String,
    coverImageUrl: String?,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val bytes = readCoverBytes(coverImagePath, coverImageUrl)
            ?: error("No cover image available to save")

        val safeTitle = title.ifBlank { "cover" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(40)
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.jpg"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LazyDex")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore entry")

            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
            } ?: error("Failed to open output stream")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to Pictures/LazyDex"
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                ?: error("Storage unavailable")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            outFile.writeBytes(bytes)
            "Saved cover to ${outFile.name}"
        }
    }
}

suspend fun shareCover(
    context: Context,
    title: String,
    coverImagePath: String,
    coverImageUrl: String?,
): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
        val localFile = coverImagePath.trim().takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
        val shareFile = localFile ?: run {
            val remote = coverImageUrl?.trim()?.takeIf { it.isNotBlank() }
                ?: error("No cover image available to share")
            val bytes = URL(remote).openStream().use { it.readBytes() }
            File(context.cacheDir, "shared_cover_${System.currentTimeMillis()}.jpg").apply {
                writeBytes(bytes)
            }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile,
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (title.isNotBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, title)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share cover").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(chooser)
        }
    }
}

private fun readCoverBytes(coverImagePath: String, coverImageUrl: String?): ByteArray? {
    val localFile = coverImagePath.trim().takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    if (localFile != null) {
        return localFile.readBytes()
    }
    val remote = coverImageUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return URL(remote).openStream().use { it.readBytes() }
}
