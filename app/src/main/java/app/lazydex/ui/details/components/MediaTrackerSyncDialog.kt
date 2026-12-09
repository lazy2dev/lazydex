package app.lazydex.ui.details.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.UserStatus
import app.lazydex.util.formatRelativeTime
import java.util.Locale

private const val UNSET_TEXT_ALPHA = 0.5f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MediaTrackerSyncDialog(
    isLoggedIn: Boolean,
    anilistMediaId: Long?,
    anilistSyncStatus: String?,
    anilistLastSynced: Long?,
    isSyncing: Boolean,
    mediaType: MediaType,
    title: String,
    currentProgress: String,
    totalItems: String,
    userStatus: UserStatus,
    rating: Double?,
    startDate: Long?,
    endDate: Long?,
    onSyncNow: () -> Unit,
    onOpenSearch: () -> Unit,
    onUnlink: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    inLibrary: Boolean = true,
    onStatusClick: () -> Unit = {},
    onProgressClick: () -> Unit = {},
    onScoreClick: () -> Unit = {},
    onStartDateClick: () -> Unit = {},
    onEndDateClick: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    val anilistType = if (mediaType == MediaType.ANIME || mediaType == MediaType.TV || mediaType == MediaType.MOVIE) "anime" else "manga"
    val anilistUrl = anilistMediaId?.let { "https://anilist.co/$anilistType/$it" }

    val openInBrowser: () -> Unit = {
        if (anilistUrl != null) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(anilistUrl)))
            } catch (_: Exception) {}
        }
    }
    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .animateContentSize()
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                !inLibrary -> {
                    TrackerHeaderBrandRow(subtitle = "Add to library first")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Add this media to your library first to track and synchronize with AniList.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = onDismissRequest,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("OK")
                            }
                        }
                    }
                }

                !isLoggedIn -> {
                    TrackerHeaderBrandRow(subtitle = "Not connected")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "AniList account is not connected. Sign in via Settings to synchronize your progress, status, and scores.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = {
                                    onDismissRequest()
                                    onOpenSettings()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Tracking Settings")
                            }
                        }
                    }
                }

                anilistMediaId == null -> {
                    // 1:1 Komikku TrackInfoItemEmpty
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AniListLogoIcon()
                        TextButton(
                            onClick = onOpenSearch,
                            modifier = Modifier
                                .padding(start = 16.dp)
                                .weight(1f),
                        ) {
                            Text(text = "Add tracking")
                        }
                    }
                }

                else -> {
                    // 1:1 Komikku TrackInfoItem
                    val displayTitle = title.ifBlank { "Linked entry #$anilistMediaId" }
                    val progressText = if (totalItems.isNotBlank() && totalItems != "0") {
                        "${currentProgress.ifBlank { "0" }} / $totalItems"
                    } else {
                        currentProgress.ifBlank { "0" }
                    }
                    val scoreText = rating?.let { String.format(Locale.US, "%.1f ★", it) }
                    val formattedStartDate = remember(startDate) { startDate?.let(::formatTrackDate) }
                    val formattedEndDate = remember(endDate) { endDate?.let(::formatTrackDate) }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AniListLogoIcon(
                                onClick = openInBrowser,
                                onLongClick = { anilistUrl?.let { copyToClipboard("AniList link", it) } },
                            )
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .weight(1f)
                                    .combinedClickable(
                                        onClick = onOpenSearch,
                                        onLongClick = { copyToClipboard("Title", displayTitle) },
                                    )
                                    .padding(start = 16.dp, end = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = displayTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            VerticalDivider(modifier = Modifier.height(24.dp))
                            TrackInfoItemMenu(
                                hasUrl = anilistUrl != null,
                                onOpenInBrowser = openInBrowser,
                                onCopyLink = { anilistUrl?.let { copyToClipboard("AniList link", it) } },
                                onChangeEntry = onOpenSearch,
                                onUnlink = onUnlink,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        ) {
                            Column {
                                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                    TrackDetailsItem(
                                        modifier = Modifier.weight(1f),
                                        text = userStatus.displayName,
                                        onClick = onStatusClick,
                                    )
                                    VerticalDivider()
                                    TrackDetailsItem(
                                        modifier = Modifier.weight(1f),
                                        text = progressText,
                                        onClick = onProgressClick,
                                    )
                                    VerticalDivider()
                                    TrackDetailsItem(
                                        modifier = Modifier.weight(1f),
                                        text = scoreText,
                                        placeholder = "Score",
                                        onClick = onScoreClick,
                                    )
                                }

                                HorizontalDivider()

                                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                    TrackDetailsItem(
                                        modifier = Modifier.weight(1f),
                                        text = formattedStartDate,
                                        placeholder = "Start date",
                                        onClick = onStartDateClick,
                                    )
                                    VerticalDivider()
                                    TrackDetailsItem(
                                        modifier = Modifier.weight(1f),
                                        text = formattedEndDate,
                                        placeholder = "Finish date",
                                        onClick = onEndDateClick,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Sync: ${anilistSyncStatus ?: "SYNCED"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (anilistSyncStatus == "DIRTY_LOCAL") {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = anilistLastSynced?.let { formatRelativeTime(it) ?: "Never" } ?: "Never synced",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Syncing...")
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sync Now")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerHeaderBrandRow(subtitle: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        AniListLogoIcon()
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "AniList",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AniListLogoIcon(
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val clickModifier = if (onClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Color(0xFF02A9FF))
            .then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "AL",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun TrackDetailsItem(
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
) {
    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .fillMaxHeight()
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text ?: placeholder,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(
                alpha = if (text == null) UNSET_TEXT_ALPHA else 1f,
            ),
        )
    }
}

@Composable
private fun TrackInfoItemMenu(
    hasUrl: Boolean,
    onOpenInBrowser: () -> Unit,
    onCopyLink: () -> Unit,
    onChangeEntry: () -> Unit,
    onUnlink: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(Alignment.TopStart)) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Tracker Options",
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            if (hasUrl) {
                DropdownMenuItem(
                    text = { Text("Open in browser") },
                    leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onOpenInBrowser()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Copy link") },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onCopyLink()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Change linked entry") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                onClick = {
                    expanded = false
                    onChangeEntry()
                },
            )
            DropdownMenuItem(
                text = { Text("Unlink", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    expanded = false
                    onUnlink()
                },
            )
        }
    }
}
