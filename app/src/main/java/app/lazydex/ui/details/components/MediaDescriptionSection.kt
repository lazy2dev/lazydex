package app.lazydex.ui.details.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val COLLAPSED_NEWLINES_REGEX = Regex("\\s*\\n+\\s*")

internal fun formatCollapsedDescription(raw: String): String =
    raw.trim().replace(COLLAPSED_NEWLINES_REGEX, " ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDescriptionSection(
    description: String,
    genres: List<String>,
    tags: List<String>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    isEditing: Boolean = false,
    onDescriptionChange: (String) -> Unit = {},
    onRemoveGenre: (String) -> Unit = {},
    onRemoveTag: (String) -> Unit = {},
    onAddChips: (isGenre: Boolean, List<String>) -> Unit = { _, _ -> },
) {
    var hasOverflow by remember(description, isEditing) { mutableStateOf(false) }
    var showAddChipDialog by remember { mutableStateOf(false) }
    var addAsGenreDefault by remember { mutableStateOf(false) }

    Column(modifier = modifier.animateContentSize()) {
        val trimmedRawDesc = description.trim()
        val hasCollapsedNewlines = !isEditing && !isExpanded && trimmedRawDesc.contains('\n')

        if (isEditing) {
            BasicTextField(
                value = description,
                onValueChange = onDescriptionChange,
                maxLines = Int.MAX_VALUE,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .padding(horizontal = 16.dp),
                decorationBox = { innerTextField ->
                    if (description.isBlank()) {
                        Text(
                            text = "Add description...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                    innerTextField()
                }
            )
        } else {
            val descText = when {
                trimmedRawDesc.isEmpty() -> "No description provided."
                isExpanded -> trimmedRawDesc
                else -> formatCollapsedDescription(trimmedRawDesc)
            }

            Text(
                text = descText,
                maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (!isExpanded) {
                        hasOverflow = result.hasVisualOverflow
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (trimmedRawDesc.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .padding(horizontal = 16.dp)
                    .then(
                        if (hasOverflow || hasCollapsedNewlines || isExpanded || genres.isNotEmpty() || tags.isNotEmpty()) {
                            Modifier.clickable { onToggleExpand() }
                        } else {
                            Modifier
                        }
                    )
            )
        }

        val hasGenres = genres.isNotEmpty()
        val hasTags = tags.isNotEmpty()

        if (!isEditing && (isExpanded || hasOverflow || hasCollapsedNewlines || hasGenres || hasTags)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (hasGenres || hasTags || isEditing) {
            Box(
                modifier = Modifier
                    .padding(top = if (isEditing) 12.dp else 0.dp, bottom = 8.dp)
                    .fillMaxWidth(),
            ) {
                if (isExpanded || isEditing) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasGenres || isEditing) {
                            Text(
                                text = "GENRES",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                genres.forEach { genre ->
                                    GenreChip(
                                        text = genre,
                                        onRemove = if (isEditing) ({ onRemoveGenre(genre) }) else null,
                                    )
                                }
                                if (isEditing) {
                                    AddChipButton(
                                        label = "Add genre",
                                        onClick = {
                                            addAsGenreDefault = true
                                            showAddChipDialog = true
                                        }
                                    )
                                }
                            }
                        }

                        if (hasTags || isEditing) {
                            Text(
                                text = "TAGS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = if (hasGenres || isEditing) 4.dp else 0.dp)
                            )
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tags.forEach { tag ->
                                    TagChip(
                                        text = tag,
                                        onRemove = if (isEditing) ({ onRemoveTag(tag) }) else null,
                                    )
                                }
                                if (isEditing) {
                                    AddChipButton(
                                        label = "Add tag",
                                        onClick = {
                                            addAsGenreDefault = false
                                            showAddChipDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(genres) { genre ->
                            GenreChip(
                                text = genre,
                                onRemove = if (isEditing) ({ onRemoveGenre(genre) }) else null,
                            )
                        }
                        items(tags) { tag ->
                            TagChip(
                                text = tag,
                                onRemove = if (isEditing) ({ onRemoveTag(tag) }) else null,
                            )
                        }
                        if (isEditing) {
                            item {
                                AddChipButton(
                                    label = "Add",
                                    onClick = {
                                        addAsGenreDefault = false
                                        showAddChipDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddChipDialog) {
        var input by remember { mutableStateOf("") }
        var isGenre by remember(addAsGenreDefault) { mutableStateOf(addAsGenreDefault) }
        AlertDialog(
            onDismissRequest = { showAddChipDialog = false },
            title = { Text(if (isGenre) "Add Genres" else "Add Tags") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isGenre,
                            onClick = { isGenre = true },
                            label = { Text("Genre") }
                        )
                        FilterChip(
                            selected = !isGenre,
                            onClick = { isGenre = false },
                            label = { Text("Tag") }
                        )
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Comma-separated") },
                        placeholder = { Text(if (isGenre) "Action, Fantasy" else "magic, academy") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = input.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        if (parsed.isNotEmpty()) {
                            onAddChips(isGenre, parsed)
                        }
                        showAddChipDialog = false
                    },
                    enabled = input.isNotBlank()
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddChipDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun GenreChip(
    text: String,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.then(if (onRemove != null) Modifier.heightIn(min = 28.dp) else Modifier.height(28.dp)),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = if (onRemove != null) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (onRemove != null) {
                ChipRemoveIcon(
                    contentDescription = "Remove $text",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                    onRemove = onRemove,
                )
            }
        }
    }
}

@Composable
fun TagChip(
    text: String,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.then(if (onRemove != null) Modifier.heightIn(min = 26.dp) else Modifier.height(26.dp)),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = if (onRemove != null) 4.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = if (text.startsWith("#")) text else "#$text",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onRemove != null) {
                ChipRemoveIcon(
                    contentDescription = "Remove $text",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    onRemove = onRemove,
                )
            }
        }
    }
}

@Composable
private fun ChipRemoveIcon(
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    onRemove: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable(onClick = onRemove),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun AddChipButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.height(26.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
