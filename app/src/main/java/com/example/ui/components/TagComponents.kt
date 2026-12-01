package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TagEntity
import com.example.ui.theme.TagColor

@Composable
fun ColoredTagChip(
    tag: TagEntity,
    isDark: Boolean,
    selected: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = TagColor.fromIndex(tag.colorIndex)
    val bgColor = if (isDark) palette.darkBg else palette.lightBg
    val fgColor = if (isDark) palette.darkFg else palette.lightFg

    val border = if (selected) {
        BorderStroke(1.5.dp, palette.dotColor)
    } else {
        BorderStroke(0.8.dp, palette.dotColor.copy(alpha = 0.28f))
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 11.dp,
                vertical = if (compact) 3.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 7.dp else 8.dp)
                    .clip(CircleShape)
                    .background(palette.dotColor)
            )
            Text(
                text = tag.name,
                style = if (compact) {
                    MaterialTheme.typography.labelSmall
                } else {
                    MaterialTheme.typography.labelMedium
                },
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = fgColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            if (onRemove != null) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove ${tag.name}",
                    tint = fgColor.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRemove)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagPickerDialog(
    title: String,
    allTags: List<TagEntity>,
    selectedTagIds: Set<Long>?,
    isDark: Boolean,
    onToggleTag: ((Long) -> Unit)? = null,
    onCreateTag: (String, Int) -> Unit,
    onUpdateTagColor: (TagEntity, Int) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var newTagName by remember { mutableStateOf("") }
    var newTagColorIndex by remember { mutableIntStateOf(0) }
    var editingColorForTagId by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Label,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Create new colored tag section
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { if (it.length <= 24) newTagName = it },
                    placeholder = { Text("New label name…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (newTagName.isNotBlank()) {
                                    onCreateTag(newTagName, newTagColorIndex)
                                    newTagName = ""
                                    newTagColorIndex = (newTagColorIndex + 1) % TagColor.entries.size
                                }
                            },
                            enabled = newTagName.isNotBlank(),
                            modifier = Modifier.testTag("create_tag_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add label"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_tag_input")
                )

                // Color picker swatches for new tag (10 Normal + 10 Lite = 20 colors)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Colors (Normal / Lite)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TagColorPairPicker(
                        selectedColorIndex = newTagColorIndex,
                        onSelectColor = { newTagColorIndex = it },
                        swatchSize = 23.dp
                    )
                }

                if (newTagName.isNotBlank()) {
                    Button(
                        onClick = {
                            onCreateTag(newTagName, newTagColorIndex)
                            newTagName = ""
                            newTagColorIndex = (newTagColorIndex + 1) % TagColor.entries.size
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Create & Apply Label")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (allTags.isEmpty()) {
                    Text(
                        text = "No labels yet. Create one above to organize your notes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 250.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(items = allTags, key = { it.id }) { tag ->
                            val isSelected = selectedTagIds?.contains(tag.id) == true
                            val tagPalette = TagColor.fromIndex(tag.colorIndex)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (onToggleTag != null) {
                                                onToggleTag(tag.id)
                                            } else {
                                                editingColorForTagId =
                                                    if (editingColorForTagId == tag.id) null else tag.id
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onToggleTag != null && selectedTagIds != null) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { onToggleTag(tag.id) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = tagPalette.dotColor
                                            ),
                                            modifier = Modifier.testTag("tag_checkbox_${tag.id}")
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }

                                    ColoredTagChip(
                                        tag = tag,
                                        isDark = isDark,
                                        onClick = {
                                            if (onToggleTag != null) {
                                                onToggleTag(tag.id)
                                            } else {
                                                editingColorForTagId =
                                                    if (editingColorForTagId == tag.id) null else tag.id
                                            }
                                        },
                                        modifier = Modifier.weight(1f, fill = false)
                                    )

                                    Spacer(modifier = Modifier.weight(1f))

                                    // Tap color dot to cycle/recolor
                                    IconButton(
                                        onClick = {
                                            editingColorForTagId =
                                                if (editingColorForTagId == tag.id) null else tag.id
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(tagPalette.dotColor)
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline,
                                                    CircleShape
                                                )
                                        )
                                    }

                                    IconButton(
                                        onClick = { onDeleteTag(tag.id) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("delete_tag_${tag.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete ${tag.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (editingColorForTagId == tag.id) {
                                    TagColorPairPicker(
                                        selectedColorIndex = tag.colorIndex,
                                        onSelectColor = { selectedIndex ->
                                            onUpdateTagColor(tag, selectedIndex)
                                            editingColorForTagId = null
                                        },
                                        swatchSize = 20.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 8.dp, bottom = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagColorPairPicker(
    selectedColorIndex: Int,
    onSelectColor: (Int) -> Unit,
    swatchSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TagColor.pairedFamilies.forEach { (normalColor, liteColor) ->
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(
                    0.5.dp,
                    MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(normalColor, liteColor).forEach { color ->
                        val isChosen = selectedColorIndex == color.index
                        Box(
                            modifier = Modifier
                                .size(swatchSize)
                                .clip(CircleShape)
                                .background(color.dotColor)
                                .then(
                                    if (isChosen) {
                                        Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSelectColor(color.index) }
                                .testTag("tag_color_swatch_${color.index}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChosen) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = color.label,
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(swatchSize * 0.58f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
