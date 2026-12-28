package app.lazydex.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

fun MediaType.outlinedIcon(): ImageVector = when (this) {
    MediaType.NOVEL -> Icons.Outlined.AutoStories
    MediaType.MANGA -> Icons.AutoMirrored.Outlined.MenuBook
    MediaType.ANIME -> Icons.Outlined.VideoLibrary
    MediaType.GAME -> Icons.Outlined.Gamepad
    MediaType.MOVIE -> Icons.Outlined.Movie
    MediaType.TV -> Icons.Outlined.Tv
}

fun typeOutlinedIconForKey(iconKey: String?, fallbackTypeId: String? = null): ImageVector =
    when (iconKey?.lowercase()) {
        "book" -> Icons.Outlined.AutoStories
        "image", "manga" -> Icons.AutoMirrored.Outlined.MenuBook
        "video", "anime" -> Icons.Outlined.VideoLibrary
        "gamepad" -> Icons.Outlined.Gamepad
        "movie" -> Icons.Outlined.Movie
        "tv" -> Icons.Outlined.Tv
        "headphones", "audio" -> Icons.Outlined.Headphones
        "star" -> Icons.Outlined.StarOutline
        "bookmark" -> Icons.Outlined.Bookmark
        else -> fallbackTypeId?.let { MediaType.fromString(it)?.outlinedIcon() } ?: Icons.Outlined.Folder
    }

fun typeIconForKey(iconKey: String?, fallbackTypeId: String? = null): ImageVector =
    when (iconKey?.lowercase()) {
        "book" -> Icons.Default.AutoStories
        "image", "manga" -> Icons.AutoMirrored.Filled.MenuBook
        "video", "anime" -> Icons.Default.VideoLibrary
        "gamepad" -> Icons.Default.Gamepad
        "movie" -> Icons.Default.Movie
        "tv" -> Icons.Default.Tv
        "headphones", "audio" -> Icons.Default.Headphones
        "star" -> Icons.Default.Star
        "bookmark" -> Icons.Default.Bookmark
        else -> fallbackTypeId?.let { MediaType.fromString(it)?.icon() } ?: Icons.Default.Folder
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
