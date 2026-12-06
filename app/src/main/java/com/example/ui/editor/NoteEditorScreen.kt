package com.example.ui.editor

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.export.NoteExporter
import com.example.data.local.AVAILABLE_NOTE_TEXT_SIZES
import com.example.data.local.DEFAULT_HEADING_TEXT_SIZE_SP
import com.example.data.local.DEFAULT_NOTE_TEXT_SIZE_SP
import com.example.data.local.NoteTextAlignment
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.preferences.ThemeMode
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ExportNoteDialog
import com.example.ui.components.MaterialAppBackground
import com.example.ui.components.ShareSaveDialogMode
import com.example.ui.components.TagPickerDialog
import com.example.ui.components.WaterDropIconButton
import com.example.ui.components.WaterDropPillSurface
import com.example.ui.components.waterDropGlass
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.TagColor
import kotlinx.coroutines.launch

private data class EditorExportRequest(
    val noteWithItems: NoteWithItems,
    val mode: ShareSaveDialogMode
)

private enum class EditorTextTarget {
    HEADING,
    BODY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    viewModel: NoteEditorViewModel,
    noteExporter: NoteExporter,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allTags by viewModel.allTagsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    var showTagPicker by remember { mutableStateOf(false) }
    var exportRequest by remember { mutableStateOf<EditorExportRequest?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var textSizeMenuExpanded by remember { mutableStateOf(false) }
    var textAlignMenuExpanded by remember { mutableStateOf(false) }
    var convertMenuExpanded by remember { mutableStateOf(false) }
    var activeTextTarget by remember { mutableStateOf(EditorTextTarget.BODY) }

    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val assignedTags = remember(allTags, uiState.selectedTagIds) {
        allTags.filter { it.id in uiState.selectedTagIds }
    }

    val materialUiEnabled = settings.materialDesignUiEnabled
    val waterDropUiEnabled = settings.waterDropUiEnabled

    // Always persist changes when closing the note or exiting the app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.saveImmediately()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.saveImmediately()
        }
    }

    val handleBack: () -> Unit = {
        coroutineScope.launch {
            viewModel.saveAndAwait()
            onNavigateBack()
        }
    }

    BackHandler(onBack = handleBack)

    MaterialAppBackground(enabled = materialUiEnabled) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = if (materialUiEnabled) {
                            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    navigationIcon = {
                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = handleBack,
                                waterDropEnabled = true,
                                containerColor = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .testTag("editor_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_cd)
                                )
                            }
                        } else if (materialUiEnabled) {
                            FilledTonalIconButton(
                                onClick = handleBack,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .testTag("editor_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_cd)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = handleBack,
                                modifier = Modifier.testTag("editor_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_cd),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    },
                title = {},
                actions = {
                    // Assign colored tags / labels pill (before text size icon)
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .padding(horizontal = 2.dp)
                            .clip(CircleShape)
                            .clickable { showTagPicker = true }
                            .testTag("editor_tags_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        val primaryTag = assignedTags.firstOrNull()
                        val tagPalette = primaryTag?.let { TagColor.fromIndex(it.colorIndex) }
                        val pillBg = if (tagPalette != null) {
                            if (isDark) tagPalette.darkBg else tagPalette.lightBg
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        }
                        val pillFg = if (tagPalette != null) {
                            if (isDark) tagPalette.darkFg else tagPalette.lightFg
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val pillBorder = if (tagPalette != null) {
                            BorderStroke(1.dp, tagPalette.dotColor.copy(alpha = 0.45f))
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        }
                        val pillText = when {
                            primaryTag == null -> "Label"
                            assignedTags.size > 1 -> "${primaryTag.name} +${assignedTags.size - 1}"
                            else -> primaryTag.name
                        }

                        val pillRowContent: @Composable () -> Unit = {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (tagPalette != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(tagPalette.dotColor)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (materialUiEnabled) {
                                            Icons.AutoMirrored.Filled.Label
                                        } else {
                                            Icons.AutoMirrored.Outlined.Label
                                        },
                                        contentDescription = null,
                                        tint = pillFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = pillText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = pillFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (waterDropUiEnabled) {
                            WaterDropPillSurface(
                                waterDropEnabled = true,
                                shape = CircleShape,
                                containerColor = pillBg,
                                contentColor = pillFg,
                                borderWidth = 1.dp,
                                tintAlpha = if (tagPalette != null) {
                                    if (isDark) 0.72f else 0.88f
                                } else {
                                    if (isDark) 0.45f else 0.80f
                                },
                                modifier = Modifier.widthIn(max = 92.dp)
                            ) {
                                pillRowContent()
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = pillBg,
                                border = pillBorder,
                                modifier = Modifier.widthIn(max = 92.dp)
                            ) {
                                pillRowContent()
                            }
                        }
                    }

                    // Text size selector for heading (default 26) or active paragraph / tick row (default 18)
                    Box {
                        val currentSelectedSize = if (activeTextTarget == EditorTextTarget.HEADING) {
                            if (uiState.headingTextSizeSp > 0) {
                                uiState.headingTextSizeSp
                            } else {
                                DEFAULT_HEADING_TEXT_SIZE_SP
                            }
                        } else {
                            uiState.activeBodyTextSizeSp()
                        }
                        val targetLabel = when {
                            activeTextTarget == EditorTextTarget.HEADING -> "Heading"
                            uiState.activeBlock is EditableBlock.TickBlock -> "Tick text"
                            else -> "Note text"
                        }

                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = { textSizeMenuExpanded = true },
                                waterDropEnabled = true,
                                visualSize = 36.dp,
                                touchSize = 44.dp,
                                containerColor = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("editor_text_size_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.FormatSize else Icons.Outlined.FormatSize,
                                    contentDescription = "$targetLabel size",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { textSizeMenuExpanded = true },
                                modifier = Modifier.testTag("editor_text_size_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.FormatSize else Icons.Outlined.FormatSize,
                                    contentDescription = "$targetLabel size",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = textSizeMenuExpanded,
                            onDismissRequest = { textSizeMenuExpanded = false }
                        ) {
                            Text(
                                text = "$targetLabel size",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            AVAILABLE_NOTE_TEXT_SIZES.forEach { size ->
                                val isSelected = currentSelectedSize == size
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "$size",
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    },
                                    onClick = {
                                        textSizeMenuExpanded = false
                                        if (activeTextTarget == EditorTextTarget.HEADING) {
                                            viewModel.setHeadingTextSizeSp(size)
                                        } else {
                                            viewModel.setBodyTextSizeSp(size)
                                        }
                                    },
                                    modifier = Modifier.testTag("editor_text_size_$size")
                                )
                            }
                        }
                    }

                    // Text alignment selector (Left, Center, Right) per heading, paragraph, or tick row
                    Box {
                        val currentSelectedAlign = if (activeTextTarget == EditorTextTarget.HEADING) {
                            uiState.headingAlignment
                        } else {
                            uiState.activeBodyAlignment()
                        }
                        val alignTargetLabel = when {
                            activeTextTarget == EditorTextTarget.HEADING -> "Heading"
                            uiState.activeBlock is EditableBlock.TickBlock -> "Tick row"
                            else -> "Note row"
                        }
                        val alignIcon = when (currentSelectedAlign) {
                            NoteTextAlignment.LEFT -> if (materialUiEnabled) Icons.AutoMirrored.Filled.FormatAlignLeft else Icons.AutoMirrored.Outlined.FormatAlignLeft
                            NoteTextAlignment.CENTER -> if (materialUiEnabled) Icons.Filled.FormatAlignCenter else Icons.Outlined.FormatAlignCenter
                            NoteTextAlignment.RIGHT -> if (materialUiEnabled) Icons.AutoMirrored.Filled.FormatAlignRight else Icons.AutoMirrored.Outlined.FormatAlignRight
                        }
                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = { textAlignMenuExpanded = true },
                                waterDropEnabled = true,
                                visualSize = 36.dp,
                                touchSize = 44.dp,
                                containerColor = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("editor_text_align_button")
                            ) {
                                Icon(
                                    imageVector = alignIcon,
                                    contentDescription = "$alignTargetLabel position (${currentSelectedAlign.label})",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { textAlignMenuExpanded = true },
                                modifier = Modifier.testTag("editor_text_align_button")
                            ) {
                                Icon(
                                    imageVector = alignIcon,
                                    contentDescription = "$alignTargetLabel position (${currentSelectedAlign.label})",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = textAlignMenuExpanded,
                            onDismissRequest = { textAlignMenuExpanded = false }
                        ) {
                            NoteTextAlignment.entries.forEach { alignment ->
                                val isSelected = currentSelectedAlign == alignment
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = alignment.label,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (alignment) {
                                                NoteTextAlignment.LEFT -> if (materialUiEnabled) Icons.AutoMirrored.Filled.FormatAlignLeft else Icons.AutoMirrored.Outlined.FormatAlignLeft
                                                NoteTextAlignment.CENTER -> if (materialUiEnabled) Icons.Filled.FormatAlignCenter else Icons.Outlined.FormatAlignCenter
                                                NoteTextAlignment.RIGHT -> if (materialUiEnabled) Icons.AutoMirrored.Filled.FormatAlignRight else Icons.AutoMirrored.Outlined.FormatAlignRight
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    trailingIcon = {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    },
                                    onClick = {
                                        textAlignMenuExpanded = false
                                        if (activeTextTarget == EditorTextTarget.HEADING) {
                                            viewModel.setHeadingAlignment(alignment)
                                        } else {
                                            viewModel.setBodyAlignment(alignment)
                                        }
                                    },
                                    modifier = Modifier.testTag("editor_text_align_${alignment.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Convert between Normal Note and Tick List Note (All / Selected dropdown)
                    Box {
                        val activeIsTick = uiState.activeBlock is EditableBlock.TickBlock
                        val convertAllToNotes = uiState.isPureChecklist || activeIsTick
                        val typeToggleIcon = if (convertAllToNotes) {
                            if (materialUiEnabled) Icons.Filled.Description else Icons.Outlined.Description
                        } else {
                            if (materialUiEnabled) Icons.Filled.CheckBox else Icons.Outlined.CheckBox
                        }
                        val selectedRowTargetIcon = if (activeIsTick) {
                            if (materialUiEnabled) Icons.Filled.Description else Icons.Outlined.Description
                        } else {
                            if (materialUiEnabled) Icons.Filled.CheckBox else Icons.Outlined.CheckBox
                        }
                        val typeToggleCd = if (convertAllToNotes) {
                            "Convert to normal note"
                        } else {
                            "Convert to tick list"
                        }
                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = { convertMenuExpanded = true },
                                waterDropEnabled = true,
                                visualSize = 36.dp,
                                touchSize = 44.dp,
                                containerColor = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("editor_type_toggle")
                            ) {
                                Icon(
                                    imageVector = typeToggleIcon,
                                    contentDescription = typeToggleCd,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { convertMenuExpanded = true },
                                modifier = Modifier.testTag("editor_type_toggle")
                            ) {
                                Icon(
                                    imageVector = typeToggleIcon,
                                    contentDescription = typeToggleCd,
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = convertMenuExpanded,
                            onDismissRequest = { convertMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = typeToggleIcon,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    convertMenuExpanded = false
                                    viewModel.convertAll()
                                },
                                modifier = Modifier.testTag("editor_convert_all")
                            )
                            DropdownMenuItem(
                                text = { Text("Selected") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = selectedRowTargetIcon,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    convertMenuExpanded = false
                                    viewModel.convertSelected()
                                },
                                modifier = Modifier.testTag("editor_convert_selected")
                            )
                        }
                    }

                    // 3-dot overflow menu: Save, Share, Print, Delete
                    Box {
                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = { overflowExpanded = true },
                                waterDropEnabled = true,
                                visualSize = 36.dp,
                                touchSize = 44.dp,
                                containerColor = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("editor_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More options",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { overflowExpanded = true },
                                modifier = Modifier.testTag("editor_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (materialUiEnabled) Icons.Filled.Save else Icons.Outlined.Save,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    viewModel.saveImmediately()
                                    exportRequest = EditorExportRequest(
                                        noteWithItems = viewModel.toNoteWithItemsSnapshot(),
                                        mode = ShareSaveDialogMode.SAVE
                                    )
                                },
                                modifier = Modifier.testTag("editor_menu_save")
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
                                    overflowExpanded = false
                                    viewModel.saveImmediately()
                                    exportRequest = EditorExportRequest(
                                        noteWithItems = viewModel.toNoteWithItemsSnapshot(),
                                        mode = ShareSaveDialogMode.SHARE
                                    )
                                },
                                modifier = Modifier.testTag("editor_menu_share")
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
                                    overflowExpanded = false
                                    viewModel.saveImmediately()
                                    noteExporter.printNote(
                                        activityContext = context,
                                        noteWithItems = viewModel.toNoteWithItemsSnapshot()
                                    ).onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.localizedMessage ?: "Unable to print note",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.testTag("editor_menu_print")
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
                                    overflowExpanded = false
                                    showDeleteConfirm = true
                                },
                                modifier = Modifier.testTag("editor_menu_delete")
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            val fabContainerColor = if (materialUiEnabled) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondary
            }
            val fabContentColor = if (materialUiEnabled) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondary
            }
            val saveAction: () -> Unit = {
                coroutineScope.launch {
                    viewModel.saveAndAwait()
                    onNavigateBack()
                }
            }

            if (waterDropUiEnabled) {
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .imePadding()
                        .navigationBarsPadding()
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .clip(CircleShape)
                        .waterDropGlass(
                            enabled = true,
                            shape = CircleShape,
                            tintColor = fabContainerColor,
                            isDark = isDark,
                            borderWidth = 1.dp,
                            tintAlpha = 0.88f,
                            showLightEffects = false
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true),
                            role = Role.Button,
                            onClick = saveAction
                        )
                        .testTag("editor_save_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.save_note_cd),
                        tint = fabContentColor
                    )
                }
            } else {
                FloatingActionButton(
                    onClick = saveAction,
                    containerColor = fabContainerColor,
                    contentColor = fabContentColor,
                    shape = if (materialUiEnabled) RoundedCornerShape(16.dp) else CircleShape,
                    modifier = Modifier
                        .imePadding()
                        .navigationBarsPadding()
                        .testTag("editor_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.save_note_cd)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .align(Alignment.TopCenter)
                ) {
                    val headingComposeAlign = uiState.headingAlignment.toComposeTextAlign()

                    // Heading Text Input (default 22sp)
                    val effectiveHeadingSp = if (uiState.headingTextSizeSp > 0) {
                        uiState.headingTextSizeSp
                    } else {
                        DEFAULT_HEADING_TEXT_SIZE_SP
                    }
                    val headingFontSize = effectiveHeadingSp.sp
                    val headingLineHeight = (effectiveHeadingSp * 1.25f).sp

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        if (uiState.title.isEmpty()) {
                            Text(
                                text = stringResource(R.string.editor_heading_hint),
                                fontFamily = NewsreaderFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = headingFontSize,
                                lineHeight = headingLineHeight,
                                textAlign = headingComposeAlign,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BasicTextField(
                            value = uiState.title,
                            onValueChange = viewModel::onTitleChange,
                            textStyle = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = NewsreaderFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = headingFontSize,
                                lineHeight = headingLineHeight,
                                textAlign = headingComposeAlign,
                                color = MaterialTheme.colorScheme.onBackground
                            ),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) activeTextTarget = EditorTextTarget.HEADING }
                                .testTag("editor_heading_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Body, Tick List, or Mixed Content Area
                    if (uiState.isPureChecklist) {
                        val tickBlocks = remember(uiState.blocks) {
                            uiState.blocks.filterIsInstance<EditableBlock.TickBlock>()
                        }
                        val uncompletedItems = remember(tickBlocks) {
                            tickBlocks.filterNot { it.isChecked }
                        }
                        val completedItems = remember(tickBlocks) {
                            tickBlocks.filter { it.isChecked }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 2.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            items(
                                items = uncompletedItems,
                                key = { it.localKey }
                            ) { item ->
                                Box(modifier = Modifier.animateItem()) {
                                    ChecklistEditorRow(
                                        item = item,
                                        textSizeSp = item.textSizeSp,
                                        textAlign = item.alignment.toComposeTextAlign(),
                                        shouldFocus = uiState.focusBlockKey == item.localKey,
                                        onFocusConsumed = viewModel::consumeFocusBlockKey,
                                        onFocused = {
                                            viewModel.setActiveBlock(item.localKey)
                                            activeTextTarget = EditorTextTarget.BODY
                                        },
                                        onCheckedChange = { checked ->
                                            viewModel.onTickBlockCheckedChange(item.localKey, checked)
                                        },
                                        onTextChange = { text ->
                                            viewModel.onTickBlockTextChange(item.localKey, text)
                                        },
                                        onNextAction = {
                                            viewModel.addTickBlock(afterLocalKey = item.localKey)
                                        },
                                        onRemove = {
                                            viewModel.removeTickBlock(item.localKey)
                                        }
                                    )
                                }
                            }

                            item(key = "add_item_row") {
                                Surface(
                                    onClick = { viewModel.addTickBlock() },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, start = 4.dp, end = 4.dp)
                                        .testTag("editor_add_checklist_item")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (materialUiEnabled) Icons.Filled.Add else Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = if (materialUiEnabled) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.secondary
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.editor_add_item),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (completedItems.isNotEmpty()) {
                                item(key = "completed_header") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp, bottom = 2.dp, start = 8.dp, end = 8.dp)
                                    ) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Completed (${completedItems.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.testTag("completed_section_header")
                                            )
                                            TextButton(
                                                onClick = viewModel::clearCompletedChecklistItems,
                                                modifier = Modifier.testTag("editor_clear_completed_button")
                                            ) {
                                                Text(
                                                    text = "Clear",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    }
                                }

                                items(
                                    items = completedItems,
                                    key = { it.localKey }
                                ) { item ->
                                    Box(modifier = Modifier.animateItem()) {
                                        ChecklistEditorRow(
                                            item = item,
                                            textSizeSp = item.textSizeSp,
                                            textAlign = item.alignment.toComposeTextAlign(),
                                            shouldFocus = uiState.focusBlockKey == item.localKey,
                                            onFocusConsumed = viewModel::consumeFocusBlockKey,
                                            onFocused = {
                                                viewModel.setActiveBlock(item.localKey)
                                                activeTextTarget = EditorTextTarget.BODY
                                            },
                                            onCheckedChange = { checked ->
                                                viewModel.onTickBlockCheckedChange(item.localKey, checked)
                                            },
                                            onTextChange = { text ->
                                                viewModel.onTickBlockTextChange(item.localKey, text)
                                            },
                                            onNextAction = {
                                                viewModel.addTickBlock(afterLocalKey = item.localKey)
                                            },
                                            onRemove = {
                                                viewModel.removeTickBlock(item.localKey)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val isSingleBlock = uiState.blocks.size == 1
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(
                                items = uiState.blocks,
                                key = { it.localKey }
                            ) { block ->
                                when (block) {
                                    is EditableBlock.TextBlock -> {
                                        TextBlockEditorRow(
                                            block = block,
                                            isOnlyBlock = isSingleBlock,
                                            shouldFocus = uiState.focusBlockKey == block.localKey,
                                            onFocusConsumed = viewModel::consumeFocusBlockKey,
                                            onFocused = {
                                                viewModel.setActiveBlock(block.localKey)
                                                activeTextTarget = EditorTextTarget.BODY
                                            },
                                            onValueChanged = { newText, selStart, selEnd ->
                                                viewModel.onTextBlockChanged(
                                                    localKey = block.localKey,
                                                    newText = newText,
                                                    selectionStart = selStart,
                                                    selectionEnd = selEnd
                                                )
                                            }
                                        )
                                    }
                                    is EditableBlock.TickBlock -> {
                                        ChecklistEditorRow(
                                            item = block,
                                            textSizeSp = block.textSizeSp,
                                            textAlign = block.alignment.toComposeTextAlign(),
                                            shouldFocus = uiState.focusBlockKey == block.localKey,
                                            onFocusConsumed = viewModel::consumeFocusBlockKey,
                                            onFocused = {
                                                viewModel.setActiveBlock(block.localKey)
                                                activeTextTarget = EditorTextTarget.BODY
                                            },
                                            onCheckedChange = { checked ->
                                                viewModel.onTickBlockCheckedChange(block.localKey, checked)
                                            },
                                            onTextChange = { text ->
                                                viewModel.onTickBlockTextChange(block.localKey, text)
                                            },
                                            onNextAction = {
                                                viewModel.addTickBlock(afterLocalKey = block.localKey)
                                            },
                                            onRemove = {
                                                viewModel.removeTickBlock(block.localKey)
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
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.delete_confirm_title),
            message = stringResource(R.string.delete_confirm_message),
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteCurrentNote(onNavigateBack)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showTagPicker) {
        TagPickerDialog(
            title = "Note Labels",
            allTags = allTags,
            selectedTagIds = uiState.selectedTagIds,
            isDark = isDark,
            onToggleTag = viewModel::toggleTagAssignment,
            onCreateTag = viewModel::createAndAssignTag,
            onUpdateTagColor = { tag, newColor ->
                viewModel.updateTag(tag.copy(colorIndex = newColor))
            },
            onDeleteTag = viewModel::deleteTag,
            onDismiss = { showTagPicker = false }
        )
    }

    exportRequest?.let { request ->
        ExportNoteDialog(
            notes = listOf(request.noteWithItems),
            noteExporter = noteExporter,
            isDark = isDark,
            mode = request.mode,
            backupFolderUri = settings.backupFolderUri,
            backupFolderName = settings.backupFolderName,
            onDismiss = { exportRequest = null }
        )
    }
}

private fun NoteTextAlignment.toComposeTextAlign(): TextAlign = when (this) {
    NoteTextAlignment.LEFT -> TextAlign.Left
    NoteTextAlignment.CENTER -> TextAlign.Center
    NoteTextAlignment.RIGHT -> TextAlign.Right
}

private class ParagraphStyleVisualTransformation(
    private val paragraphSizesSp: List<Int>,
    private val paragraphAlignments: List<NoteTextAlignment>
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val builder = AnnotatedString.Builder(raw)
        var lineStart = 0
        var paraIdx = 0
        var i = 0
        while (i <= raw.length) {
            if (i == raw.length || raw[i] == '\n') {
                val sp = paragraphSizesSp.getOrElse(paraIdx) { DEFAULT_NOTE_TEXT_SIZE_SP }
                val paraAlign = paragraphAlignments
                    .getOrElse(paraIdx) { NoteTextAlignment.LEFT }
                    .toComposeTextAlign()
                val lineHeightSp = (sp * 1.55f).sp
                val paraEnd = if (i < raw.length) i + 1 else i
                if (paraEnd > lineStart) {
                    builder.addStyle(
                        style = ParagraphStyle(
                            textAlign = paraAlign,
                            lineHeight = lineHeightSp
                        ),
                        start = lineStart,
                        end = paraEnd
                    )
                    builder.addStyle(
                        style = SpanStyle(fontSize = sp.sp),
                        start = lineStart,
                        end = paraEnd
                    )
                }
                lineStart = i + 1
                paraIdx++
            }
            i++
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParagraphStyleVisualTransformation) return false
        return paragraphSizesSp == other.paragraphSizesSp &&
            paragraphAlignments == other.paragraphAlignments
    }

    override fun hashCode(): Int {
        return 31 * paragraphSizesSp.hashCode() + paragraphAlignments.hashCode()
    }
}

@Composable
private fun TextBlockEditorRow(
    block: EditableBlock.TextBlock,
    isOnlyBlock: Boolean,
    shouldFocus: Boolean,
    onFocusConsumed: () -> Unit,
    onFocused: () -> Unit,
    onValueChanged: (String, Int, Int) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val sizes = remember(block.text, block.paragraphSizesSp) {
        block.normalizedParagraphSizes()
    }
    val alignments = remember(block.text, block.paragraphAlignments) {
        block.normalizedParagraphAlignments()
    }
    var tfv by remember(block.localKey) {
        mutableStateOf(
            TextFieldValue(
                text = block.text,
                selection = TextRange(
                    block.selectionStart.coerceIn(0, block.text.length),
                    block.selectionEnd.coerceIn(0, block.text.length)
                )
            )
        )
    }

    LaunchedEffect(block.text, block.selectionStart, block.selectionEnd) {
        val clampedStart = block.selectionStart.coerceIn(0, block.text.length)
        val clampedEnd = block.selectionEnd.coerceIn(0, block.text.length)
        if (tfv.text != block.text ||
            tfv.selection.start != clampedStart ||
            tfv.selection.end != clampedEnd
        ) {
            tfv = TextFieldValue(
                text = block.text,
                selection = TextRange(clampedStart, clampedEnd)
            )
        }
    }

    LaunchedEffect(shouldFocus) {
        if (shouldFocus) {
            focusRequester.requestFocus()
            onFocusConsumed()
        }
    }

    val activeParaIdx = remember(block.text, tfv.selection) {
        NoteEditorViewModel.coveredParagraphIndices(
            text = block.text,
            selStart = tfv.selection.start,
            selEnd = tfv.selection.end
        ).first
    }
    val activeParaSize = sizes.getOrElse(activeParaIdx) { DEFAULT_NOTE_TEXT_SIZE_SP }
    val activeParaAlign = alignments
        .getOrElse(activeParaIdx) { NoteTextAlignment.LEFT }
        .toComposeTextAlign()
    val visualTransformation = remember(sizes, alignments) {
        ParagraphStyleVisualTransformation(
            paragraphSizesSp = sizes,
            paragraphAlignments = alignments
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        if (block.text.isEmpty() && isOnlyBlock) {
            Text(
                text = stringResource(R.string.editor_body_hint),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = activeParaSize.sp,
                    lineHeight = (activeParaSize * 1.55f).sp,
                    textAlign = activeParaAlign
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            )
        }
        BasicTextField(
            value = tfv,
            onValueChange = { updated ->
                tfv = updated
                onValueChanged(updated.text, updated.selection.start, updated.selection.end)
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontSize = activeParaSize.sp,
                lineHeight = (activeParaSize * 1.55f).sp,
                textAlign = activeParaAlign,
                color = MaterialTheme.colorScheme.onBackground
            ),
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isOnlyBlock) Modifier.defaultMinSize(minHeight = 420.dp) else Modifier
                )
                .focusRequester(focusRequester)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .testTag(
                    if (isOnlyBlock) "editor_body_input" else "editor_text_block_${block.localKey}"
                )
        )
    }
}

@Composable
private fun ChecklistEditorRow(
    item: EditableBlock.TickBlock,
    textSizeSp: Int,
    textAlign: TextAlign,
    shouldFocus: Boolean,
    onFocusConsumed: () -> Unit,
    onFocused: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    onTextChange: (String) -> Unit,
    onNextAction: () -> Unit,
    onRemove: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val itemFontSize = textSizeSp.sp
    val itemLineHeight = (textSizeSp * 1.45f).sp

    LaunchedEffect(shouldFocus) {
        if (shouldFocus) {
            focusRequester.requestFocus()
            onFocusConsumed()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Compact vertical spacing between tick items while keeping 48dp touch width
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 34.dp)
                .clip(CircleShape)
                .clickable { onCheckedChange(!item.isChecked) }
                .testTag("checklist_checkbox_${item.localKey}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (item.isChecked) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (item.isChecked) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = RoundedCornerShape(6.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (item.isChecked) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Checked",
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 2.dp)
        ) {
            if (item.text.isEmpty()) {
                Text(
                    text = "Tick item…",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = itemFontSize,
                        lineHeight = itemLineHeight,
                        textAlign = textAlign
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BasicTextField(
                value = item.text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = itemFontSize,
                    lineHeight = itemLineHeight,
                    textAlign = textAlign,
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                    textDecoration = if (item.isChecked) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    }
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onNextAction() }
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) onFocused() }
                    .testTag("checklist_input_${item.localKey}")
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .size(width = 48.dp, height = 34.dp)
                .testTag("checklist_remove_${item.localKey}")
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove item",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}
