package app.lazydex.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.UserStatus

/**
 * Returns the shared [UserStatus] when all selected items match, or `null` when empty or mixed.
 */
internal fun resolveInitialBatchStatus(selectedStatuses: Collection<UserStatus>): UserStatus? =
    selectedStatuses.toSet().singleOrNull()

/**
 * Komikku-aligned Material 3 single-choice status list (`RadioButton` + `Text` only, no icons)
 * with scroll-edge dividers and single TalkBack focus target per row.
 */
@Composable
fun StatusSelectorList(
    selectedStatus: UserStatus?,
    onSelect: (UserStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val statuses = remember { UserStatus.entries }

    Box(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            items(
                items = statuses,
                key = { it.name },
            ) { status ->
                val isSelected = selectedStatus == status
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(status) },
                        )
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = null,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = status.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }

        if (listState.canScrollBackward) {
            HorizontalDivider(modifier = Modifier.align(Alignment.TopCenter))
        }
        if (listState.canScrollForward) {
            HorizontalDivider(modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
fun ChangeStatusDialog(
    selectedCount: Int,
    initialStatus: UserStatus?,
    isMixedSelection: Boolean,
    onDismissRequest: () -> Unit,
    onConfirm: (UserStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selectedCount <= 0) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = {
                Text(
                    text = "Change Status",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "No items selected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(onClick = onDismissRequest) {
                    Text("OK")
                }
            },
            modifier = modifier,
        )
        return
    }

    var selectedStatus by remember(initialStatus) { mutableStateOf(initialStatus) }
    val itemLabel = if (selectedCount == 1) "item" else "items"
    val supportingText = if (isMixedSelection) {
        "$selectedCount $itemLabel · Mixed statuses"
    } else {
        "$selectedCount $itemLabel"
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = "Change Status",
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                StatusSelectorList(
                    selectedStatus = selectedStatus,
                    onSelect = { selectedStatus = it },
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedStatus != null,
                onClick = {
                    val target = selectedStatus ?: return@TextButton
                    onConfirm(target)
                    onDismissRequest()
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        },
        modifier = modifier,
    )
}
