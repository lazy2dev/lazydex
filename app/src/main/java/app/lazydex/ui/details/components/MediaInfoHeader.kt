package app.lazydex.ui.details.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lazydex.ui.components.CoverImage

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MediaInfoHeader(
    title: String,
    author: String,
    sourceUrl: String? = null,
    coverImagePath: String,
    coverImageUrl: String?,
    bannerUrl: String?,
    onCoverClick: () -> Unit,
    modifier: Modifier = Modifier,
    isUpdatingCover: Boolean = false,
    isObscured: Boolean = false,
    topPadding: Dp = 0.dp,
    isEditing: Boolean = false,
    onTitleChange: (String) -> Unit = {},
    onAuthorChange: (String) -> Unit = {},
    averageScore: Int? = null,
    averageScoreText: String = averageScore?.toString() ?: "",
    onAverageScoreChange: (String) -> Unit = {},
    onSourceClick: (() -> Unit)? = null,
    titleError: Boolean = false,
    avgScoreError: Boolean = false,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    Box(modifier = modifier) {
        val bg = MaterialTheme.colorScheme.background
        val backdropPath = coverImagePath.trim()
        val backdropUrl = bannerUrl?.takeIf { it.isNotBlank() } ?: coverImageUrl?.takeIf { it.isNotBlank() }

        if (!isObscured && (backdropPath.isNotBlank() || backdropUrl != null)) {
            CoverImage(
                coverImagePath = backdropPath,
                title = title,
                coverImageUrl = backdropUrl,
                shape = RectangleShape,
                requestSizePx = 180,
                modifier = Modifier
                    .matchParentSize()
                    .blur(12.dp)
                    .alpha(0.28f),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to bg.copy(alpha = 0.6f),
                            0.35f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1.0f to bg,
                        )
                    )
            )
        }

        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = topPadding + 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .sizeIn(maxWidth = 100.dp)
                        .aspectRatio(2f / 3f)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .clickable(enabled = !isUpdatingCover, onClick = onCoverClick)
                ) {
                    CoverImage(
                        coverImagePath = coverImagePath,
                        title = title,
                        coverImageUrl = coverImageUrl,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxSize(),
                        isObscured = isObscured,
                    )
                    if (isUpdatingCover) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else if (isEditing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit artwork",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isEditing) {
                        BasicTextField(
                            value = title,
                            onValueChange = onTitleChange,
                            maxLines = 3,
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { innerTextField ->
                                if (title.isBlank()) {
                                    Text(
                                        text = if (titleError) "Title required" else "Title",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (titleError) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        }
                                    )
                                }
                                innerTextField()
                            }
                        )
                    } else {
                        Text(
                            text = title.ifBlank { "Untitled" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.alpha(0.78f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        if (isEditing) {
                            BasicTextField(
                                value = author,
                                onValueChange = onAuthorChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                modifier = Modifier.weight(1f),
                                decorationBox = { innerTextField ->
                                    if (author.isBlank()) {
                                        Text(
                                            text = "Author / Artist",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                        } else {
                            Text(
                                text = author.takeIf { it.isNotBlank() } ?: "Unknown author",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.combinedClickable(
                                    interactionSource = null,
                                    indication = null,
                                    onLongClick = {
                                        if (author.isNotBlank()) {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            clipboard?.setPrimaryClip(ClipData.newPlainText(author, author))
                                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onClick = {},
                                ),
                            )
                        }
                    }

                    val sourceHost = sourceUrl?.takeIf { it.isNotBlank() }?.let { parseSourceHost(it) }

                    // Metadata Row: Source Host, Average Score
                    if (sourceHost != null || averageScore != null || isEditing) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            // Source Host (if present)
                            if (sourceHost != null) {
                                Text(
                                    text = sourceHost,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = if (isEditing && onSourceClick != null) {
                                        Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable(onClick = onSourceClick)
                                    } else {
                                        Modifier
                                    }
                                )
                            }

                            // Average Score / Community Rating
                            if (isEditing || averageScore != null) {
                                if (sourceHost != null) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StarOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    if (isEditing) {
                                        BasicTextField(
                                            value = averageScoreText,
                                            onValueChange = { input ->
                                                onAverageScoreChange(input.filter { it.isDigit() }.take(3))
                                            },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = when {
                                                    avgScoreError -> MaterialTheme.colorScheme.error
                                                    averageScoreText.isNotBlank() -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                            modifier = Modifier.widthIn(min = 36.dp),
                                            decorationBox = { innerTextField ->
                                                if (averageScoreText.isBlank()) {
                                                    Text(
                                                        text = "Score",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        )
                                        if (avgScoreError) {
                                            Text(
                                                text = "(0–100)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "$averageScore",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseSourceHost(url: String): String? {
    return try {
        val host = Uri.parse(url).host?.lowercase() ?: return null
        when {
            host.contains("mangadex.org") -> "MangaDex"
            host.contains("novelupdates.com") -> "NovelUpdates"
            host.contains("royalroad.com") -> "Royal Road"
            host.contains("anilist.co") -> "AniList"
            host.contains("myanimelist.net") -> "MyAnimeList"
            host.contains("steampowered.com") -> "Steam"
            else -> host.removePrefix("www.")
        }
    } catch (_: Exception) {
        null
    }
}


