package app.lazydex.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Confirmation dialog for batch-removing selected items from the Dex,
 * matching Komikku's DeleteLibraryMangaDialog pattern.
 */
@Composable
fun DeleteDexItemsDialog(
    selectedCount: Int,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemLabel = if (selectedCount == 1) "item" else "items"
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = "Remove from Dex",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Text(
                text = "Remove $selectedCount selected $itemLabel from your Dex? This cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismissRequest()
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Remove")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        },
        modifier = modifier
    )
}
