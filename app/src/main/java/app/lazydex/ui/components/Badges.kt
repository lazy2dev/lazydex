package app.lazydex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.UserStatus
import java.util.Locale

@Composable
fun BadgeGroup(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraSmall,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .clip(shape)
            .heightIn(min = 18.dp)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
fun Badge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondary,
    textColor: Color = MaterialTheme.colorScheme.onSecondary,
    shape: Shape = RectangleShape,
    overflow: TextOverflow = TextOverflow.Clip,
    fontFeatureSettings: String? = null,
) {
    val textStyle = MaterialTheme.typography.bodySmall.let {
        if (fontFeatureSettings != null) it.copy(fontFeatureSettings = fontFeatureSettings) else it
    }
    Text(
        text = text,
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(color)
            .padding(horizontal = 4.dp, vertical = 1.dp)
            .wrapContentHeight(Alignment.CenterVertically),
        color = textColor,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        softWrap = false,
        overflow = overflow,
        style = textStyle,
    )
}

@Composable
fun Badge(
    text: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondary,
    contentColor: Color = MaterialTheme.colorScheme.onSecondary,
    shape: Shape = RectangleShape,
    fontFeatureSettings: String? = null,
) {
    val textStyle = MaterialTheme.typography.bodySmall.let {
        if (fontFeatureSettings != null) it.copy(fontFeatureSettings = fontFeatureSettings) else it
    }
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(color)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = leadingIcon,
            tint = contentColor,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = text,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            style = textStyle,
        )
    }
}

@Composable
fun Badge(
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondary,
    iconColor: Color = MaterialTheme.colorScheme.onSecondary,
    contentDescription: String? = null,
    shape: Shape = RectangleShape,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(color)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            tint = iconColor,
            contentDescription = contentDescription,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
fun BadgeDivider(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)),
    )
}

internal fun normalizeCountryBadge(raw: String?): String? {
    val trimmed = raw?.trim() ?: return null
    if (trimmed.length != 2) return null
    val c0 = trimmed[0]
    val c1 = trimmed[1]
    val isAscii0 = c0 in 'A'..'Z' || c0 in 'a'..'z'
    val isAscii1 = c1 in 'A'..'Z' || c1 in 'a'..'z'
    if (!isAscii0 || !isAscii1) return null
    return trimmed.uppercase(Locale.ROOT)
}

@Composable
fun ProgressBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Badge(
        text = text,
        color = MaterialTheme.colorScheme.secondary,
        textColor = MaterialTheme.colorScheme.onSecondary,
        fontFeatureSettings = "tnum",
        modifier = modifier,
    )
}

@Composable
fun ScoreBadge(
    rating: Double,
    modifier: Modifier = Modifier,
) {
    val formatted = remember(rating) { String.format(Locale.US, "%.1f", rating) }
    Badge(
        text = formatted,
        leadingIcon = Icons.Rounded.Star,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFeatureSettings = "tnum",
        modifier = modifier,
    )
}

@Composable
fun StatusBadge(
    status: UserStatus,
    modifier: Modifier = Modifier,
) {
    Badge(
        imageVector = status.icon(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        contentDescription = status.displayName,
        modifier = modifier,
    )
}

@Composable
fun FormatBadge(
    label: String,
    modifier: Modifier = Modifier,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    if (label.isBlank()) return
    Badge(
        text = label,
        color = MaterialTheme.colorScheme.surfaceVariant,
        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
        overflow = overflow,
        modifier = modifier,
    )
}

@Composable
fun CountryBadge(
    countryCode: String,
    modifier: Modifier = Modifier,
) {
    if (countryCode.isBlank()) return
    Badge(
        text = countryCode,
        color = MaterialTheme.colorScheme.surfaceVariant,
        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/**
 * Emits any combination of neutral (`surfaceVariant`) metadata badges inside a [BadgeGroup]
 * with a crisp `1.dp` [BadgeDivider] automatically placed between adjacent segments.
 */
@Composable
internal fun RowScope.NeutralMetadataBadges(
    displayRating: Double? = null,
    status: UserStatus? = null,
    formatLabel: String = "",
    countryCode: String? = null,
    weightedFormat: Boolean = false,
) {
    var hasPrevious = false
    if (displayRating != null) {
        ScoreBadge(rating = displayRating)
        hasPrevious = true
    }
    if (status != null) {
        if (hasPrevious) BadgeDivider()
        StatusBadge(status = status)
        hasPrevious = true
    }
    if (formatLabel.isNotBlank()) {
        if (hasPrevious) BadgeDivider()
        FormatBadge(
            label = formatLabel,
            overflow = TextOverflow.Ellipsis,
            modifier = if (weightedFormat) Modifier.weight(1f, fill = false) else Modifier,
        )
        hasPrevious = true
    }
    if (countryCode != null) {
        if (hasPrevious) BadgeDivider()
        CountryBadge(countryCode = countryCode)
    }
}
