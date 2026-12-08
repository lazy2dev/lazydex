package app.lazydex.ui.details.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lazydex.R
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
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
    isAdult: Boolean = false,
    averageScore: Int? = null,
    onAverageScoreChange: (String) -> Unit = {},
    titleError: Boolean = false,
    avgScoreError: Boolean = false,
) {
    var draftAverageScoreInput by remember(averageScore) { mutableStateOf(averageScore?.toString() ?: "") }

    LaunchedEffect(isEditing) {
        if (!isEditing) {
            draftAverageScoreInput = averageScore?.toString() ?: ""
        }
    }

    val underlineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val errorUnderlineColor = MaterialTheme.colorScheme.error

    Box(modifier = modifier) {
        val backdropGradientColors = listOf(
            Color.Transparent,
            MaterialTheme.colorScheme.background,
        )
        val backdropPath = coverImagePath.trim()
        val backdropUrl = bannerUrl?.takeIf { it.isNotBlank() } ?: coverImageUrl?.takeIf { it.isNotBlank() }

        if (!isObscured && (backdropPath.isNotBlank() || backdropUrl != null)) {
            DetailCoverImage(
                coverImagePath = backdropPath,
                title = title,
                coverImageUrl = backdropUrl,
                shape = RectangleShape,
                isBackdrop = true,
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = backdropGradientColors,
                                startY = size.height / 2,
                            ),
                        )
                    }
                    .background(MaterialTheme.colorScheme.surfaceTint.copy(alpha = 0.4f))
                    .blur(8.dp)
                    .alpha(0.25f),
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
                        .clickable(onClick = onCoverClick)
                ) {
                    DetailCoverImage(
                        coverImagePath = coverImagePath,
                        title = title,
                        coverImageUrl = coverImageUrl,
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
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val stroke = 1.dp.toPx()
                                    val color = if (titleError) errorUnderlineColor else underlineColor
                                    drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), stroke)
                                },
                            decorationBox = { innerTextField ->
                                if (title.isBlank()) {
                                    Text(
                                        text = "Title...",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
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

                    if (isEditing) {
                        Row(
                            modifier = Modifier.alpha(0.78f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            BasicTextField(
                                value = author,
                                onValueChange = onAuthorChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                modifier = Modifier
                                    .weight(1f)
                                    .drawBehind {
                                        val stroke = 1.dp.toPx()
                                        drawLine(underlineColor, Offset(0f, size.height), Offset(size.width, size.height), stroke)
                                    },
                                decorationBox = { innerTextField ->
                                    if (author.isBlank()) {
                                        Text(
                                            text = "Author / Artist...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                        }
                    } else if (author.isNotBlank()) {
                        Row(
                            modifier = Modifier.alpha(0.78f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = author,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val sourceHost = sourceUrl?.takeIf { it.isNotBlank() }?.let { parseSourceHost(it) }

                    // Metadata Row: Source Host, Average Score, 18+ Badge
                    if (sourceHost != null || averageScore != null || isAdult || isEditing) {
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
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Average Score / Community Rating
                            if (isEditing) {
                                if (sourceHost != null) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "★",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    BasicTextField(
                                        value = draftAverageScoreInput,
                                        onValueChange = { input ->
                                            val digits = input.filter { it.isDigit() }.take(3)
                                            draftAverageScoreInput = digits
                                            onAverageScoreChange(digits)
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = if (avgScoreError) MaterialTheme.colorScheme.error else if (draftAverageScoreInput.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                        modifier = Modifier.drawBehind {
                                            val stroke = 1.dp.toPx()
                                            val color = if (avgScoreError) errorUnderlineColor else underlineColor
                                            drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), stroke)
                                        },
                                        decorationBox = { innerTextField ->
                                            if (draftAverageScoreInput.isBlank()) {
                                                Text(
                                                    text = "—",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            innerTextField()
                                        }
                                    )
                                    Text(
                                        text = "%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                    )
                                }
                            } else if (averageScore != null) {
                                if (sourceHost != null) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "★",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(
                                        text = "$averageScore%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // 18+ Adult Badge (display-only; toggled via Classification selector)
                            if (isAdult) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFFEF5350).copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, Color(0xFFEF5350)),
                                ) {
                                    Text(
                                        text = "18+",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFEF5350),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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

@Composable
fun DetailCoverImage(
    coverImagePath: String,
    title: String,
    coverImageUrl: String?,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.extraSmall,
    isObscured: Boolean = false,
    isBackdrop: Boolean = false,
) {
    if (isObscured) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(Color(0xFF2B1414)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                imageVector = ImageVector.vectorResource(R.drawable.cover_error_vector),
                contentDescription = "Adult Content Hidden",
                colorFilter = ColorFilter.tint(Color(0xFFEF5350)),
                modifier = Modifier.size(36.dp)
            )
        }
        return
    }

    val model = remember(coverImagePath, coverImageUrl) {
        if (coverImagePath.isNotBlank() || !coverImageUrl.isNullOrBlank()) {
            app.lazydex.data.coil.CoverModel(
                url = coverImageUrl?.trim()?.takeIf { it.isNotBlank() },
                localPath = coverImagePath.trim().takeIf { it.isNotBlank() },
            )
        } else {
            null
        }
    }

    if (model != null) {
        val context = LocalContext.current
        val request = remember(model, isBackdrop) {
            ImageRequest.Builder(context)
                .data(model)
                .apply {
                    if (isBackdrop) {
                        size(180)
                    }
                }
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = "Cover for $title",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape)
        )
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title.take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
