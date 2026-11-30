package com.example.ui.notes

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ThemeMode
import com.example.ui.components.ColoredTagChip
import com.example.ui.theme.NotePaperTint
import com.example.ui.theme.TagColor
import com.example.util.DateUtils

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    noteWithItems: NoteWithItems,
    settings: AppSettings,
    isGrid: Boolean,
    gridColumns: Int = 1,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onTogglePin: () -> Unit,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPrintClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val note = noteWithItems.note
    val haptic = LocalHapticFeedback.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    var menuExpanded by remember { mutableStateOf(false) }

    val tint = NotePaperTint.fromIndex(note.colorIndex)
    val baseCardColor = if (settings.showPaperTints && tint != NotePaperTint.IVORY) {
        if (isDark) tint.darkColor else tint.lightColor
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        } else {
            baseCardColor
        },
        label = "noteCardColor"
    )

    val noteTags = noteWithItems.sortedTags
    val tagBorderColors = remember(noteTags) {
        noteTags.map { TagColor.fromIndex(it.colorIndex).dotColor }.distinct()
    }
    val borderWidth = when {
        isSelected -> 2.dp
        tagBorderColors.isNotEmpty() || note.isPinned -> 1.5.dp
        else -> 1.dp
    }
    val cardBorder = when {
        isSelected -> BorderStroke(borderWidth, MaterialTheme.colorScheme.secondary)
        tagBorderColors.size == 1 -> BorderStroke(borderWidth, tagBorderColors.first())
        tagBorderColors.size > 1 -> BorderStroke(borderWidth, Brush.linearGradient(tagBorderColors))
        note.isPinned -> BorderStroke(borderWidth, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
        else -> BorderStroke(borderWidth, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
            .semantics { selected = isSelected }
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            ),
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        border = cardBorder,
        tonalElevation = if (isSelected) 3.dp else 1.dp
    ) {
        val isCompactGrid = isGrid && gridColumns >= 3
        val horizontalPad = when {
            isGrid && gridColumns >= 4 -> 8.dp
            isCompactGrid -> 10.dp
            isGrid -> 12.dp
            else -> 16.dp
        }
        val verticalPad = if (isCompactGrid) 10.dp else 12.dp
        val actionButtonSize = when {
            isGrid && gridColumns >= 4 -> 22.dp
            isCompactGrid -> 26.dp
            isGrid -> 30.dp
            else -> 34.dp
        }
        val pinIconSize = if (isCompactGrid) 14.dp else 16.dp
        val moreIconSize = if (isCompactGrid) 15.dp else 17.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = verticalPad)
        ) {
            // Heading row with Pin and 3-dot menu directly in front of Heading
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val hasTitle = note.title.isNotBlank()
                val titleStyle = when {
                    !isGrid -> MaterialTheme.typography.titleLarge
                    isCompactGrid -> MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                    else -> MaterialTheme.typography.titleMedium
                }
                Text(
                    text = if (hasTitle) note.title else stringResource(R.string.untitled_note),
                    style = titleStyle.copy(
                        fontStyle = if (hasTitle) FontStyle.Normal else FontStyle.Italic
                    ),
                    color = if (hasTitle) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = if (isCompactGrid) 1.dp else 2.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .size(actionButtonSize)
                                .testTag("note_selection_indicator_${note.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Outlined.Circle
                                },
                                contentDescription = if (isSelected) "Selected" else "Not selected",
                                modifier = Modifier.size(if (isCompactGrid) 18.dp else 22.dp),
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                }
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onTogglePin,
                            modifier = Modifier
                                .size(actionButtonSize)
                                .testTag("pin_note_${note.id}")
                        ) {
                            Icon(
                                imageVector = if (note.isPinned) {
                                    Icons.Filled.PushPin
                                } else {
                                    Icons.Outlined.PushPin
                                },
                                contentDescription = if (note.isPinned) "Unpin note" else "Pin note",
                                modifier = Modifier.size(pinIconSize),
                                tint = if (note.isPinned) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                }
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .size(actionButtonSize)
                                    .testTag("note_more_${note.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More actions",
                                    modifier = Modifier.size(moreIconSize),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Share") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onShareClick()
                                    },
                                    modifier = Modifier.testTag("note_menu_share_${note.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Save") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Save,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onSaveClick()
                                    },
                                    modifier = Modifier.testTag("note_menu_save_${note.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Print") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Print,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onPrintClick()
                                    },
                                    modifier = Modifier.testTag("note_menu_print_${note.id}")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Delete",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteClick()
                                    },
                                    modifier = Modifier.testTag("note_menu_delete_${note.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Content preview ONLY shown in Grid View (List View shows heading only)
            if (isGrid) {
                Spacer(modifier = Modifier.height(if (isCompactGrid) 4.dp else 6.dp))
                val maxPreviewLines = if (settings.gridRows <= 2) 5 else 3
                if (note.type == NoteType.TEXT) {
                    if (note.body.isNotBlank()) {
                        Text(
                            text = note.body.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = maxPreviewLines,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (settings.showChecklistPreview) {
                    val sorted = noteWithItems.sortedItems
                    val visibleItems = sorted.take(maxPreviewLines)
                    if (visibleItems.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            visibleItems.forEach { item ->
                                ChecklistPreviewRow(
                                    item = item,
                                    strikeThrough = settings.strikeThroughCompleted
                                )
                            }
                            if (sorted.size > maxPreviewLines) {
                                Text(
                                    text = "+${sorted.size - maxPreviewLines} more",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Footer Row: Date (bottom-left) and Note Labels (bottom-right)
            val showTags = settings.showTagsOnCards && noteTags.isNotEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isGrid) {
                        DateUtils.formatCompactDate(note.updatedAt)
                    } else {
                        DateUtils.formatNoteDate(note.updatedAt)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    softWrap = false
                )

                if (showTags) {
                    val maxTagsToShow = if (isGrid) 1 else 3
                    val visibleTags = noteTags.take(maxTagsToShow)
                    Spacer(modifier = Modifier.width(if (isCompactGrid) 4.dp else 8.dp))
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        visibleTags.forEach { tag ->
                            ColoredTagChip(
                                tag = tag,
                                isDark = isDark,
                                compact = true
                            )
                        }
                        if (noteTags.size > maxTagsToShow) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "+${noteTags.size - maxTagsToShow}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistPreviewRow(
    item: ChecklistItemEntity,
    strikeThrough: Boolean
) {
    // Non-clickable preview row so tapping anywhere on the card opens the note
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 0.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(15.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    if (item.isChecked) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (item.isChecked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.size(10.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surface)
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = item.text,
            style = MaterialTheme.typography.bodySmall.copy(
                textDecoration = if (item.isChecked && strikeThrough) {
                    TextDecoration.LineThrough
                } else {
                    TextDecoration.None
                }
            ),
            color = if (item.isChecked) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
