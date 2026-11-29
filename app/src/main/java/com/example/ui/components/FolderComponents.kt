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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FolderEntity
import com.example.ui.theme.TagColor

enum class FolderIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
) {
    FOLDER("folder", "Folder", Icons.Outlined.Folder),
    HOME("home", "Personal", Icons.Outlined.Home),
    WORK("work", "Work", Icons.Outlined.WorkOutline),
    IDEA("idea", "Ideas", Icons.Outlined.Lightbulb),
    BOOK("book", "Journal", Icons.AutoMirrored.Outlined.MenuBook),
    SCHOOL("school", "Study", Icons.Outlined.School),
    STAR("star", "Important", Icons.Outlined.StarOutline),
    ARCHIVE("archive", "Archive", Icons.Outlined.Inventory2);

    companion object {
        fun fromKey(key: String?): FolderIconOption =
            entries.firstOrNull { it.key == key } ?: FOLDER
    }
}

@Composable
fun FolderChip(
    name: String,
    iconKey: String,
    colorIndex: Int,
    isDark: Boolean,
    count: Int? = null,
    selected: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = TagColor.fromIndex(colorIndex)
    val bgColor = if (selected) {
        if (isDark) palette.darkBg else palette.lightBg
    } else if (compact) {
        if (isDark) palette.darkBg.copy(alpha = 0.7f) else palette.lightBg.copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val fgColor = if (selected || compact) {
        if (isDark) palette.darkFg else palette.lightFg
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconTint = palette.dotColor
    val border = if (selected) {
        BorderStroke(1.5.dp, palette.dotColor)
    } else {
        BorderStroke(
            width = 1.dp,
            color = if (compact) palette.dotColor.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant
        )
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 8.dp else 14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(if (compact) 8.dp else 14.dp),
        color = bgColor,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 11.dp,
                vertical = if (compact) 3.dp else 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Filled.Folder else FolderIconOption.fromKey(iconKey).icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(if (compact) 12.dp else 16.dp)
            )
            Text(
                text = name,
                style = if (compact) {
                    MaterialTheme.typography.labelSmall
                } else {
                    MaterialTheme.typography.labelMedium
                },
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count != null) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        palette.dotColor.copy(alpha = 0.18f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) fgColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderPickerDialog(
    title: String,
    allFolders: List<FolderEntity>,
    folderCounts: Map<Long, Int> = emptyMap(),
    selectedFolderId: Long? = null,
    isSelectionMode: Boolean,
    isDark: Boolean,
    onSelectFolder: ((Long?) -> Unit)? = null,
    onCreateFolder: (name: String, iconKey: String, colorIndex: Int) -> Unit,
    onUpdateFolder: (FolderEntity) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var newFolderName by remember { mutableStateOf("") }
    var newIconKey by remember { mutableStateOf(FolderIconOption.FOLDER.key) }
    var newColorIndex by remember { mutableIntStateOf(2) }
    var editingFolderId by remember { mutableStateOf<Long?>(null) }
    var editingName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CreateNewFolder,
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { if (it.length <= 28) newFolderName = it },
                    placeholder = { Text("New folder name…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (newFolderName.isNotBlank()) {
                                    onCreateFolder(newFolderName, newIconKey, newColorIndex)
                                    newFolderName = ""
                                    newColorIndex = (newColorIndex + 1) % TagColor.entries.size
                                }
                            },
                            enabled = newFolderName.isNotBlank(),
                            modifier = Modifier.testTag("create_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Create folder"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_input")
                )

                // Category icon selector
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FolderIconOption.entries.forEach { option ->
                        val chosen = newIconKey == option.key
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (chosen) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            border = if (chosen) {
                                BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { newIconKey = option.key }
                                .testTag("folder_icon_option_${option.key}")
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = option.label,
                                tint = if (chosen) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .padding(7.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }

                // Folder accent color swatches
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TagColor.entries.forEach { color ->
                        val isChosen = newColorIndex == color.index
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(color.dotColor)
                                .then(
                                    if (isChosen) {
                                        Modifier.border(
                                            2.5.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { newColorIndex = color.index }
                                .testTag("folder_color_swatch_${color.index}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChosen) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = color.label,
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                if (newFolderName.isNotBlank()) {
                    Button(
                        onClick = {
                            onCreateFolder(newFolderName, newIconKey, newColorIndex)
                            newFolderName = ""
                            newColorIndex = (newColorIndex + 1) % TagColor.entries.size
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isSelectionMode) "Create & Move Here" else "Create Folder")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isSelectionMode && onSelectFolder != null) {
                        item(key = "no_folder_option") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectFolder(null)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("folder_option_none"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedFolderId == null,
                                    onClick = {
                                        onSelectFolder(null)
                                        onDismiss()
                                    }
                                )
                                Icon(
                                    imageVector = Icons.Outlined.FolderOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "No folder (Unfiled)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (allFolders.isEmpty()) {
                        item(key = "empty_folders") {
                            Text(
                                text = "No folders yet. Create one above to group related notes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        items(items = allFolders, key = { it.id }) { folder ->
                            val isSelected = isSelectionMode && selectedFolderId == folder.id
                            val palette = TagColor.fromIndex(folder.colorIndex)
                            val count = folderCounts[folder.id] ?: 0
                            val isEditing = editingFolderId == folder.id

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (isSelectionMode && onSelectFolder != null) {
                                                onSelectFolder(folder.id)
                                                onDismiss()
                                            } else {
                                                editingFolderId = if (isEditing) null else folder.id
                                                editingName = folder.name
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .testTag("folder_row_${folder.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isSelectionMode && onSelectFolder != null) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = {
                                                onSelectFolder(folder.id)
                                                onDismiss()
                                            },
                                            colors = RadioButtonDefaults.colors(
                                                selectedColor = palette.dotColor
                                            )
                                        )
                                    }

                                    FolderChip(
                                        name = folder.name,
                                        iconKey = folder.iconKey,
                                        colorIndex = folder.colorIndex,
                                        isDark = isDark,
                                        count = count,
                                        selected = isSelected,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )

                                    Spacer(modifier = Modifier.weight(1f))

                                    IconButton(
                                        onClick = {
                                            editingFolderId = if (isEditing) null else folder.id
                                            editingName = folder.name
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit ${folder.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { onDeleteFolder(folder.id) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("delete_folder_${folder.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete ${folder.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (isEditing) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 8.dp, bottom = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = editingName,
                                            onValueChange = { if (it.length <= 28) editingName = it },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = {
                                                        if (editingName.isNotBlank()) {
                                                            onUpdateFolder(folder.copy(name = editingName))
                                                            editingFolderId = null
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = "Save folder name"
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            FolderIconOption.entries.forEach { option ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (folder.iconKey == option.key) {
                                                        MaterialTheme.colorScheme.secondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                                    },
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable {
                                                            onUpdateFolder(folder.copy(iconKey = option.key))
                                                        }
                                                ) {
                                                    Icon(
                                                        imageVector = option.icon,
                                                        contentDescription = option.label,
                                                        modifier = Modifier
                                                            .padding(6.dp)
                                                            .size(16.dp)
                                                    )
                                                }
                                            }
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            TagColor.entries.forEach { option ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(option.dotColor)
                                                        .then(
                                                            if (folder.colorIndex == option.index) {
                                                                Modifier.border(
                                                                    2.dp,
                                                                    MaterialTheme.colorScheme.onSurface,
                                                                    CircleShape
                                                                )
                                                            } else {
                                                                Modifier
                                                            }
                                                        )
                                                        .clickable {
                                                            onUpdateFolder(folder.copy(colorIndex = option.index))
                                                        }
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
