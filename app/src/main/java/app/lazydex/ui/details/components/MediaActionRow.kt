package app.lazydex.ui.details.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.util.formatRelativeTime

@Composable
fun MediaActionRow(
    inLibrary: Boolean,
    classificationLabel: String,
    classificationIcon: ImageVector,
    onClassificationClick: () -> Unit,
    lastUpdatedMillis: Long,
    onUpdatedClick: () -> Unit,
    isSynced: Boolean,
    onSyncClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEditing: Boolean = false,
    isDirty: Boolean = false,
) {
    val defaultInactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    Row(modifier = modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)) {
        MediaActionButton(
            title = classificationLabel,
            icon = classificationIcon,
            color = MaterialTheme.colorScheme.primary,
            onClick = onClassificationClick,
        )
        MediaActionButton(
            title = formatRelativeTime(lastUpdatedMillis) ?: "Never",
            icon = Icons.Default.HourglassEmpty,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onUpdatedClick,
        )
        MediaActionButton(
            title = if (isSynced) "Synced" else "Sync",
            icon = if (isSynced) Icons.Outlined.Done else Icons.Outlined.Sync,
            color = if (inLibrary && !isEditing) {
                if (isSynced) MaterialTheme.colorScheme.primary else defaultInactiveColor
            } else defaultInactiveColor.copy(alpha = 0.25f),
            enabled = inLibrary && !isEditing,
            onClick = onSyncClick,
        )
        val canClickEdit = !isEditing || !isDirty
        MediaActionButton(
            title = if (isEditing) "Editing" else "Edit",
            icon = Icons.Default.Edit,
            color = if (isEditing && isDirty) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
            } else {
                MaterialTheme.colorScheme.primary
            },
            enabled = canClickEdit,
            onClick = onEditClick,
        )
    }
}

@Composable
private fun RowScope.MediaActionButton(
    title: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .weight(1f)
            .defaultMinSize(minHeight = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                enabled = enabled,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 6.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                color = color,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
