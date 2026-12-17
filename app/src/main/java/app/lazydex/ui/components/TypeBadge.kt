package app.lazydex.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.domain.model.MediaType
import app.lazydex.ui.theme.TypeAnimeColor
import app.lazydex.ui.theme.TypeGameColor
import app.lazydex.ui.theme.TypeMangaColor
import app.lazydex.ui.theme.TypeMovieColor
import app.lazydex.ui.theme.TypeNovelColor
import app.lazydex.ui.theme.TypeTvColor

fun MediaType.icon(): ImageVector = when (this) {
    MediaType.NOVEL -> Icons.Default.AutoStories
    MediaType.MANGA -> Icons.AutoMirrored.Filled.MenuBook
    MediaType.ANIME -> Icons.Default.VideoLibrary
    MediaType.GAME -> Icons.Default.Gamepad
    MediaType.MOVIE -> Icons.Default.Movie
    MediaType.TV -> Icons.Default.Tv
}

fun MediaType.color(): Color = when (this) {
    MediaType.NOVEL -> TypeNovelColor
    MediaType.MANGA -> TypeMangaColor
    MediaType.ANIME -> TypeAnimeColor
    MediaType.GAME -> TypeGameColor
    MediaType.MOVIE -> TypeMovieColor
    MediaType.TV -> TypeTvColor
}

fun typeIconForKey(iconKey: String?, fallbackTypeId: String? = null): ImageVector {
    val builtIn = fallbackTypeId?.let { MediaType.fromString(it) }
    if (builtIn != null && (iconKey == null || iconKey == defaultIconKeyForType(builtIn))) {
        return builtIn.icon()
    }
    return when (iconKey?.lowercase()) {
        "book" -> Icons.Default.AutoStories
        "image", "manga" -> Icons.AutoMirrored.Filled.MenuBook
        "video", "anime" -> Icons.Default.VideoLibrary
        "gamepad" -> Icons.Default.Gamepad
        "movie" -> Icons.Default.Movie
        "tv" -> Icons.Default.Tv
        "headphones", "audio" -> Icons.Default.Headphones
        "star" -> Icons.Default.Star
        "bookmark" -> Icons.Default.Bookmark
        else -> builtIn?.icon() ?: Icons.Default.Folder
    }
}

fun typeColorForKey(typeId: String, iconKey: String? = null): Color {
    MediaType.fromString(typeId)?.let { return it.color() }
    return when (iconKey?.lowercase()) {
        "book" -> TypeNovelColor
        "image", "manga" -> TypeMangaColor
        "video", "anime" -> TypeAnimeColor
        "gamepad" -> TypeGameColor
        "movie" -> TypeMovieColor
        "tv" -> TypeTvColor
        "headphones", "audio" -> Color(0xFF26A69A)
        "star" -> Color(0xFFFFB300)
        "bookmark" -> Color(0xFF7E57C2)
        else -> Color(0xFF78909C)
    }
}

private fun defaultIconKeyForType(type: MediaType): String = when (type) {
    MediaType.NOVEL -> "book"
    MediaType.MANGA -> "image"
    MediaType.ANIME -> "tv"
    MediaType.MOVIE -> "movie"
    MediaType.TV -> "tv"
    MediaType.GAME -> "gamepad"
}

@Composable
fun TypeBadge(mediaType: MediaType, modifier: Modifier = Modifier) {
    val icon = mediaType.icon()
    val color = mediaType.color()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = mediaType.displayName,
            color = color,
            fontSize = 10.sp
        )
    }
}
