package com.example.ui.notes

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.ContentBlockKind
import com.example.data.local.NoteContentCodec
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ThemeMode
import com.example.ui.components.ColoredTagChip
import com.example.ui.components.WaterDropIconBadge
import com.example.ui.components.WaterDropPillSurface
import com.example.ui.components.waterDropGlass
import com.example.ui.theme.DarkGridActionHalo
import com.example.ui.theme.DarkGridActionPinnedTint
import com.example.ui.theme.DarkGridActionTint
import com.example.ui.theme.DarkGridPinnedHalo
import com.example.ui.theme.LightGridActionHalo
import com.example.ui.theme.LightGridActionPinnedTint
import com.example.ui.theme.LightGridActionTint
import com.example.ui.theme.LightGridPinnedHalo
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
    onLabelsClick: () -> Unit,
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

    val materialUiEnabled = settings.materialDesignUiEnabled
    val waterDropUiEnabled = settings.waterDropUiEnabled
    val cardShape = RoundedCornerShape(if (materialUiEnabled) 22.dp else 18.dp)

    val cardColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            materialUiEnabled -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surface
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
        note.isPinned -> BorderStroke(
            borderWidth,
            if (materialUiEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            }
        )
        else -> BorderStroke(borderWidth, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
            .semantics { selected = isSelected }
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            ),
        shape = cardShape,
        color = cardColor,
        border = cardBorder,
        tonalElevation = if (isSelected) 4.dp else if (materialUiEnabled) 2.dp else 1.dp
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
            else -> 36.dp
        }
        val pinIconSize = when {
            !isGrid -> 19.dp
            isCompactGrid -> 14.dp
            else -> 15.dp
        }
        val moreIconSize = when {
            !isGrid -> 21.dp
            isCompactGrid -> 14.dp
            else -> 16.dp
        }

        val hasTitle = note.title.isNotBlank()
        val titleStyle = when {
            !isGrid -> MaterialTheme.typography.titleLarge
            isCompactGrid -> MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold
            )
            else -> MaterialTheme.typography.titleMedium
        }

        if (isGrid) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPad, vertical = verticalPad)
            ) {
                // Heading row with Pin and 3-dot menu in Grid View
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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

                    NoteCardActions(
                        noteId = note.id,
                        isPinned = note.isPinned,
                        isGrid = true,
                        isDark = isDark,
                        materialUiEnabled = materialUiEnabled,
                        waterDropUiEnabled = waterDropUiEnabled,
                        isSelectionMode = isSelectionMode,
                        isSelected = isSelected,
                        isCompactGrid = isCompactGrid,
                        actionButtonSize = actionButtonSize,
                        pinIconSize = pinIconSize,
                        moreIconSize = moreIconSize,
                        menuExpanded = menuExpanded,
                        onMenuExpandedChange = { menuExpanded = it },
                        onTogglePin = onTogglePin,
                        onLabelsClick = onLabelsClick,
                        onShareClick = onShareClick,
                        onSaveClick = onSaveClick,
                        onPrintClick = onPrintClick,
                        onDeleteClick = onDeleteClick
                    )
                }

                // Content preview dynamically sized to fit strictly inside the Grid box
                Spacer(modifier = Modifier.height(if (isCompactGrid) 4.dp else 6.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val density = LocalDensity.current
                    val textMeasurer = rememberTextMeasurer()
                    val bodyStyle = MaterialTheme.typography.bodySmall
                    val labelStyle = MaterialTheme.typography.labelSmall
                    val availableWidthPx = constraints.maxWidth
                    val availableHeightPx = constraints.maxHeight

                    if (availableWidthPx > 0 && availableHeightPx > 0) {
                        val oneLineH = remember(bodyStyle, density) {
                            textMeasurer.measure("Ag", style = bodyStyle).size.height.coerceAtLeast(1)
                        }
                        val twoLineStride = remember(bodyStyle, density, oneLineH) {
                            val twoH = textMeasurer.measure("Ag\nAg", style = bodyStyle).size.height
                            (twoH - oneLineH).coerceAtLeast(oneLineH)
                        }

                        val decodedBlocks = remember(note.contentBlocksJson) {
                            if (note.contentBlocksJson.isNotBlank()) {
                                NoteContentCodec.decode(note.contentBlocksJson)
                            } else {
                                emptyList()
                            }
                        }
                        val isMixedContent = remember(decodedBlocks) {
                            decodedBlocks.any { it.kind == ContentBlockKind.TICK } &&
                                decodedBlocks.any { it.kind == ContentBlockKind.TEXT }
                        }

                        if (isMixedContent) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                decodedBlocks.forEach { block ->
                                    if (block.kind == ContentBlockKind.TEXT) {
                                        val cleanText = block.text.trim()
                                        if (cleanText.isNotEmpty()) {
                                            Text(
                                                text = cleanText,
                                                style = bodyStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    } else if (block.text.isNotBlank()) {
                                        ChecklistPreviewRow(
                                            item = ChecklistItemEntity(
                                                text = block.text.trim(),
                                                isChecked = block.isChecked
                                            ),
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        } else if (note.type == NoteType.TEXT) {
                            val trimmedBody = remember(note.body) { note.body.trim() }
                            if (trimmedBody.isNotEmpty()) {
                                val fittingLines = remember(
                                    trimmedBody,
                                    bodyStyle,
                                    availableWidthPx,
                                    availableHeightPx,
                                    oneLineH,
                                    twoLineStride
                                ) {
                                    var lines = if (availableHeightPx < oneLineH) {
                                        0
                                    } else {
                                        1 + (availableHeightPx - oneLineH) / twoLineStride
                                    }
                                    while (lines > 0) {
                                        val measured = textMeasurer.measure(
                                            text = trimmedBody,
                                            style = bodyStyle,
                                            overflow = TextOverflow.Ellipsis,
                                            maxLines = lines,
                                            constraints = Constraints(maxWidth = availableWidthPx)
                                        )
                                        if (measured.size.height <= availableHeightPx) break
                                        lines--
                                    }
                                    lines
                                }
                                if (fittingLines > 0) {
                                    Text(
                                        text = trimmedBody,
                                        style = bodyStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = fittingLines,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            val sorted = noteWithItems.sortedItems
                            if (sorted.isNotEmpty()) {
                                val checkboxPx = with(density) { 15.dp.roundToPx() }
                                val rowSpacingPx = with(density) { 2.dp.roundToPx() }
                                val horizontalChromePx = with(density) { (2.dp + 15.dp + 6.dp + 2.dp).roundToPx() }
                                val itemTextWidthPx = (availableWidthPx - horizontalChromePx).coerceAtLeast(1)
                                val moreLabelHeightPx = remember(labelStyle, density) {
                                    textMeasurer.measure("+9 more", style = labelStyle).size.height.coerceAtLeast(1)
                                }

                                val fitResult = remember(
                                    sorted,
                                    bodyStyle,
                                    itemTextWidthPx,
                                    availableHeightPx,
                                    oneLineH,
                                    twoLineStride,
                                    checkboxPx,
                                    rowSpacingPx,
                                    moreLabelHeightPx
                                ) {
                                    data class FittedItem(
                                        val item: ChecklistItemEntity,
                                        val maxLines: Int,
                                        val rowHeightPx: Int
                                    )

                                    val chosen = mutableListOf<FittedItem>()
                                    var usedPx = 0

                                    for (entry in sorted) {
                                        val gapAbove = if (chosen.isEmpty()) 0 else rowSpacingPx
                                        val remPx = availableHeightPx - usedPx - gapAbove
                                        if (remPx < maxOf(checkboxPx, oneLineH)) break

                                        val fullLayout = textMeasurer.measure(
                                            text = entry.text,
                                            style = bodyStyle,
                                            constraints = Constraints(maxWidth = itemTextWidthPx)
                                        )
                                        var maxLinesForRem = 1 + (remPx - oneLineH) / twoLineStride
                                        maxLinesForRem = maxLinesForRem.coerceIn(1, fullLayout.lineCount.coerceAtLeast(1))

                                        var chosenHeightPx = 0
                                        while (maxLinesForRem > 0) {
                                            val clamped = textMeasurer.measure(
                                                text = entry.text,
                                                style = bodyStyle,
                                                overflow = TextOverflow.Ellipsis,
                                                maxLines = maxLinesForRem,
                                                constraints = Constraints(maxWidth = itemTextWidthPx)
                                            )
                                            val h = maxOf(checkboxPx, clamped.size.height)
                                            if (h <= remPx) {
                                                chosenHeightPx = h
                                                break
                                            }
                                            maxLinesForRem--
                                        }

                                        if (maxLinesForRem <= 0) break

                                        chosen.add(
                                            FittedItem(
                                                item = entry,
                                                maxLines = maxLinesForRem,
                                                rowHeightPx = chosenHeightPx
                                            )
                                        )
                                        usedPx += gapAbove + chosenHeightPx
                                    }

                                    // Reserve space for "+N more" whenever any checklist items couldn't be shown
                                    while (chosen.size in 2 until sorted.size &&
                                        usedPx + rowSpacingPx + moreLabelHeightPx > availableHeightPx
                                    ) {
                                        val removed = chosen.removeAt(chosen.lastIndex)
                                        usedPx -= removed.rowHeightPx + rowSpacingPx
                                    }

                                    val hiddenCount = (sorted.size - chosen.size).coerceAtLeast(0)
                                    val showMoreLabel = hiddenCount > 0 &&
                                        (chosen.isEmpty() && availableHeightPx >= moreLabelHeightPx ||
                                            chosen.isNotEmpty() && usedPx + rowSpacingPx + moreLabelHeightPx <= availableHeightPx)

                                    Triple(chosen.map { it.item to it.maxLines }, hiddenCount, showMoreLabel)
                                }

                                val visiblePairs = fitResult.first
                                val hiddenCount = fitResult.second
                                val showMoreLabel = fitResult.third

                                if (visiblePairs.isNotEmpty() || showMoreLabel) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        visiblePairs.forEach { (item, itemMaxLines) ->
                                            ChecklistPreviewRow(
                                                item = item,
                                                maxLines = itemMaxLines
                                            )
                                        }
                                        if (showMoreLabel) {
                                            Text(
                                                text = "+$hiddenCount more",
                                                style = labelStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(start = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(if (isCompactGrid) 4.dp else 6.dp))

                NoteCardFooter(
                    updatedAt = note.updatedAt,
                    noteTags = noteTags,
                    showTags = noteTags.isNotEmpty(),
                    isGrid = true,
                    isCompactGrid = isCompactGrid,
                    isDark = isDark,
                    waterDropUiEnabled = waterDropUiEnabled
                )
            }
        } else {
            // List View: Pin & 3-dot menu centered on the right edge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = verticalPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    NoteCardFooter(
                        updatedAt = note.updatedAt,
                        noteTags = noteTags,
                        showTags = noteTags.isNotEmpty(),
                        isGrid = false,
                        isCompactGrid = false,
                        isDark = isDark,
                        waterDropUiEnabled = waterDropUiEnabled
                    )
                }

                NoteCardActions(
                    noteId = note.id,
                    isPinned = note.isPinned,
                    isGrid = false,
                    isDark = isDark,
                    materialUiEnabled = materialUiEnabled,
                    waterDropUiEnabled = waterDropUiEnabled,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected,
                    isCompactGrid = false,
                    actionButtonSize = actionButtonSize,
                    pinIconSize = pinIconSize,
                    moreIconSize = moreIconSize,
                    menuExpanded = menuExpanded,
                    onMenuExpandedChange = { menuExpanded = it },
                    onTogglePin = onTogglePin,
                    onLabelsClick = onLabelsClick,
                    onShareClick = onShareClick,
                    onSaveClick = onSaveClick,
                    onPrintClick = onPrintClick,
                    onDeleteClick = onDeleteClick
                )
            }
        }
    }
}

@Composable
private fun NoteCardActions(
    noteId: Long,
    isPinned: Boolean,
    isGrid: Boolean,
    isDark: Boolean,
    materialUiEnabled: Boolean,
    waterDropUiEnabled: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isCompactGrid: Boolean,
    actionButtonSize: androidx.compose.ui.unit.Dp,
    pinIconSize: androidx.compose.ui.unit.Dp,
    moreIconSize: androidx.compose.ui.unit.Dp,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onTogglePin: () -> Unit,
    onLabelsClick: () -> Unit,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPrintClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isGrid && !isSelectionMode) 2.dp else if (waterDropUiEnabled && !isSelectionMode) 4.dp else 0.dp)
    ) {
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .size(actionButtonSize)
                    .testTag("note_selection_indicator_$noteId"),
                contentAlignment = Alignment.Center
            ) {
                val indicatorColor = if (isSelected) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                }
                if (waterDropUiEnabled) {
                    WaterDropIconBadge(
                        waterDropEnabled = true,
                        shape = CircleShape,
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = indicatorColor,
                        modifier = Modifier.size((actionButtonSize - 4.dp).coerceAtLeast(20.dp))
                    ) {
                        Icon(
                            imageVector = if (isSelected) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Outlined.Circle
                            },
                            contentDescription = if (isSelected) "Selected" else "Not selected",
                            modifier = Modifier.size(if (isCompactGrid) 14.dp else 18.dp),
                            tint = indicatorColor
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (isSelected) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Outlined.Circle
                        },
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        modifier = Modifier.size(if (isCompactGrid) 18.dp else 24.dp),
                        tint = indicatorColor
                    )
                }
            }
        } else {
            val pinTint = when {
                isGrid && isPinned -> if (isDark) DarkGridActionPinnedTint else LightGridActionPinnedTint
                isGrid -> if (isDark) DarkGridActionTint else LightGridActionTint
                isPinned -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurface
            }
            val moreTint = if (isGrid) {
                if (isDark) DarkGridActionTint else LightGridActionTint
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            val pinHalo = when {
                isGrid && isPinned -> if (isDark) DarkGridPinnedHalo else LightGridPinnedHalo
                isGrid -> if (isDark) DarkGridActionHalo else LightGridActionHalo
                waterDropUiEnabled && isPinned -> MaterialTheme.colorScheme.secondaryContainer
                waterDropUiEnabled -> MaterialTheme.colorScheme.surfaceContainerHigh
                else -> null
            }
            val moreHalo = when {
                isGrid -> if (isDark) DarkGridActionHalo else LightGridActionHalo
                waterDropUiEnabled -> MaterialTheme.colorScheme.surfaceContainerHigh
                else -> null
            }
            val haloSize = (actionButtonSize - 4.dp).coerceAtLeast(20.dp)

            IconButton(
                onClick = onTogglePin,
                modifier = Modifier
                    .size(actionButtonSize)
                    .testTag("pin_note_$noteId")
            ) {
                Box(
                    modifier = if (pinHalo != null) {
                        Modifier
                            .size(haloSize)
                            .clip(CircleShape)
                            .then(
                                if (waterDropUiEnabled) {
                                    Modifier.waterDropGlass(
                                        enabled = true,
                                        shape = CircleShape,
                                        tintColor = pinHalo,
                                        isDark = isDark,
                                        borderWidth = 0.85.dp,
                                        tintAlpha = if (isDark) 0.56f else 0.82f
                                    )
                                } else {
                                    Modifier.background(pinHalo)
                                }
                            )
                    } else {
                        Modifier
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPinned) {
                            Icons.Filled.PushPin
                        } else {
                            Icons.Outlined.PushPin
                        },
                        contentDescription = if (isPinned) "Unpin note" else "Pin note",
                        modifier = Modifier.size(pinIconSize),
                        tint = pinTint
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { onMenuExpandedChange(true) },
                    modifier = Modifier
                        .size(actionButtonSize)
                        .testTag("note_more_$noteId")
                ) {
                    Box(
                        modifier = if (moreHalo != null) {
                            Modifier
                                .size(haloSize)
                                .clip(CircleShape)
                                .then(
                                    if (waterDropUiEnabled) {
                                        Modifier.waterDropGlass(
                                            enabled = true,
                                            shape = CircleShape,
                                            tintColor = moreHalo,
                                            isDark = isDark,
                                            borderWidth = 0.85.dp,
                                            tintAlpha = if (isDark) 0.56f else 0.82f
                                        )
                                    } else {
                                        Modifier.background(moreHalo)
                                    }
                                )
                        } else {
                            Modifier
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More actions",
                            modifier = Modifier.size(moreIconSize),
                            tint = moreTint
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { onMenuExpandedChange(false) }
                ) {
                    DropdownMenuItem(
                        text = { Text("Add / Remove Label") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (materialUiEnabled) Icons.AutoMirrored.Filled.Label else Icons.AutoMirrored.Outlined.Label,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            onMenuExpandedChange(false)
                            onLabelsClick()
                        },
                        modifier = Modifier.testTag("note_menu_labels_$noteId")
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (materialUiEnabled) Icons.Filled.Share else Icons.Outlined.Share,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            onMenuExpandedChange(false)
                            onShareClick()
                        },
                        modifier = Modifier.testTag("note_menu_share_$noteId")
                    )
                    DropdownMenuItem(
                        text = { Text("Save") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (materialUiEnabled) Icons.Filled.Save else Icons.Outlined.Save,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            onMenuExpandedChange(false)
                            onSaveClick()
                        },
                        modifier = Modifier.testTag("note_menu_save_$noteId")
                    )
                    DropdownMenuItem(
                        text = { Text("Print") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (materialUiEnabled) Icons.Filled.Print else Icons.Outlined.Print,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            onMenuExpandedChange(false)
                            onPrintClick()
                        },
                        modifier = Modifier.testTag("note_menu_print_$noteId")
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
                                imageVector = if (materialUiEnabled) Icons.Filled.Delete else Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            onMenuExpandedChange(false)
                            onDeleteClick()
                        },
                        modifier = Modifier.testTag("note_menu_delete_$noteId")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteCardFooter(
    updatedAt: Long,
    noteTags: List<com.example.data.local.TagEntity>,
    showTags: Boolean,
    isGrid: Boolean,
    isCompactGrid: Boolean,
    isDark: Boolean,
    waterDropUiEnabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isGrid) {
                DateUtils.formatCompactDate(updatedAt)
            } else {
                DateUtils.formatNoteDate(updatedAt)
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
            if (isGrid) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    visibleTags.forEach { tag ->
                        ColoredTagChip(
                            tag = tag,
                            isDark = isDark,
                            compact = true,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (noteTags.size > maxTagsToShow) {
                        OverflowTagPill(
                            count = noteTags.size - maxTagsToShow,
                            waterDropUiEnabled = waterDropUiEnabled,
                            horizontalPad = 6.dp
                        )
                    }
                }
            } else {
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
                        OverflowTagPill(
                            count = noteTags.size - maxTagsToShow,
                            waterDropUiEnabled = waterDropUiEnabled,
                            horizontalPad = 7.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverflowTagPill(
    count: Int,
    waterDropUiEnabled: Boolean,
    horizontalPad: androidx.compose.ui.unit.Dp
) {
    if (waterDropUiEnabled) {
        WaterDropPillSurface(
            waterDropEnabled = true,
            shape = RoundedCornerShape(50),
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            Text(
                text = "+$count",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = horizontalPad, vertical = 3.dp)
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = "+$count",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = horizontalPad, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun ChecklistPreviewRow(
    item: ChecklistItemEntity,
    maxLines: Int = 1
) {
    // Non-clickable preview row so tapping anywhere on the card opens the note
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 0.dp, horizontal = 2.dp),
        verticalAlignment = if (maxLines > 1) Alignment.Top else Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(top = if (maxLines > 1) 1.dp else 0.dp)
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
                textDecoration = if (item.isChecked) {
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
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
