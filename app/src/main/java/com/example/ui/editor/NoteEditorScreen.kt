package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.export.NoteExporter
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.preferences.HeadingSize
import com.example.data.preferences.ThemeMode
import com.example.ui.components.ColoredTagChip
import com.example.ui.components.ExportNoteDialog
import com.example.ui.components.FolderChip
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.TagPickerDialog
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.NotePaperTint
import com.example.util.DateUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    viewModel: NoteEditorViewModel,
    noteExporter: NoteExporter,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allTags by viewModel.allTagsState.collectAsStateWithLifecycle()
    val allFolders by viewModel.allFoldersState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var showTintPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var exportSnapshot by remember { mutableStateOf<NoteWithItems?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val paperTint = NotePaperTint.fromIndex(uiState.colorIndex)
    val editorBackground by animateColorAsState(
        targetValue = if (settings.showPaperTints && paperTint != NotePaperTint.IVORY) {
            if (isDark) paperTint.darkColor else paperTint.lightColor
        } else {
            MaterialTheme.colorScheme.background
        },
        label = "editorBackground"
    )

    // Always save changes when app goes to background or exits
    DisposableEffect(lifecycleOwner, settings.autoSaveOnExit) {
        val observer = LifecycleEventObserver { _, event ->
            if ((event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) &&
                settings.autoSaveOnExit
            ) {
                viewModel.saveImmediately()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val handleBack: () -> Unit = {
        coroutineScope.launch {
            if (settings.autoSaveOnExit) {
                viewModel.saveAndAwait()
            }
            onNavigateBack()
        }
    }

    BackHandler(onBack = handleBack)

    val currentFolder = remember(allFolders, uiState.folderId) {
        allFolders.firstOrNull { it.id == uiState.folderId }
    }

    Scaffold(
        containerColor = editorBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = editorBackground
                ),
                navigationIcon = {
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
                },
                title = {
                    SaveStatusChip(saveStatus = uiState.saveStatus)
                },
                actions = {
                    // Convert between Normal Note and Tick List Note
                    IconButton(
                        onClick = { viewModel.toggleNoteType() },
                        modifier = Modifier.testTag("editor_type_toggle")
                    ) {
                        Icon(
                            imageVector = if (uiState.noteType == NoteType.TEXT) {
                                Icons.Outlined.CheckBox
                            } else {
                                Icons.Outlined.Description
                            },
                            contentDescription = if (uiState.noteType == NoteType.TEXT) {
                                "Convert to tick list"
                            } else {
                                "Convert to normal note"
                            },
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Assign colored tags / labels
                    IconButton(
                        onClick = { showTagPicker = true },
                        modifier = Modifier.testTag("editor_tags_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Label,
                            contentDescription = "Assign labels",
                            tint = if (uiState.selectedTagIds.isNotEmpty()) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            }
                        )
                    }

                    // Paper tint selector toggle
                    if (settings.showPaperTints) {
                        IconButton(
                            onClick = { showTintPicker = !showTintPicker },
                            modifier = Modifier.testTag("editor_tint_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = "Choose paper color",
                                tint = if (showTintPicker) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                }
                            )
                        }
                    }

                    // Pin toggle
                    IconButton(
                        onClick = { viewModel.togglePin() },
                        modifier = Modifier.testTag("editor_pin_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isPinned) {
                                Icons.Filled.PushPin
                            } else {
                                Icons.Outlined.PushPin
                            },
                            contentDescription = if (uiState.isPinned) {
                                stringResource(R.string.unpin_note_cd)
                            } else {
                                stringResource(R.string.pin_note_cd)
                            },
                            tint = if (uiState.isPinned) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            }
                        )
                    }

                    // Export note (PDF / Text / Image)
                    IconButton(
                        onClick = { exportSnapshot = viewModel.toNoteWithItemsSnapshot() },
                        modifier = Modifier.testTag("editor_export_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Export note",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Delete note
                    IconButton(
                        onClick = {
                            if (settings.confirmBeforeDelete) {
                                showDeleteConfirm = true
                            } else {
                                viewModel.deleteCurrentNote(onNavigateBack)
                            }
                        },
                        modifier = Modifier.testTag("editor_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_note_cd),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    coroutineScope.launch {
                        viewModel.saveAndAwait()
                        onNavigateBack()
                    }
                },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                shape = CircleShape,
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
                    // Optional Paper Tint Strip
                    AnimatedVisibility(visible = showTintPicker && settings.showPaperTints) {
                        PaperTintStrip(
                            selectedColorIndex = uiState.colorIndex,
                            isDark = isDark,
                            onSelect = { index ->
                                viewModel.setColorIndex(index)
                                showTintPicker = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }

                    // Big Heading Text Input
                    val headingFontSize = if (settings.headingSize == HeadingSize.EXTRA_LARGE) {
                        34.sp
                    } else {
                        29.sp
                    }
                    val headingLineHeight = if (settings.headingSize == HeadingSize.EXTRA_LARGE) {
                        42.sp
                    } else {
                        36.sp
                    }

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
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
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
                                color = MaterialTheme.colorScheme.onBackground
                            ),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_heading_input")
                        )
                    }

                    // Date & Word/Tick Metadata Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Edited ${DateUtils.formatNoteDate(uiState.updatedAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )

                        val summaryText = if (uiState.noteType == NoteType.TEXT) {
                            val words = uiState.wordCount
                            if (words == 1) "1 word" else "$words words"
                        } else {
                            val total = uiState.checklistItems.count { it.text.isNotBlank() }
                            val checked = uiState.checklistItems.count { it.isChecked && it.text.isNotBlank() }
                            "$checked/$total ticked"
                        }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Folder & Colored Labels Strip
                    val assignedTags = remember(allTags, uiState.selectedTagIds) {
                        allTags.filter { it.id in uiState.selectedTagIds }
                    }
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (currentFolder != null) {
                            FolderChip(
                                name = currentFolder.name,
                                iconKey = currentFolder.iconKey,
                                colorIndex = currentFolder.colorIndex,
                                isDark = isDark,
                                selected = true,
                                onClick = { showFolderPicker = true },
                                modifier = Modifier.testTag("editor_folder_pill")
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showFolderPicker = true }
                                    .testTag("editor_folder_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Add to folder",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        assignedTags.forEach { tag ->
                            ColoredTagChip(
                                tag = tag,
                                isDark = isDark,
                                onClick = { showTagPicker = true },
                                onRemove = { viewModel.toggleTagAssignment(tag.id) },
                                modifier = Modifier.testTag("editor_assigned_tag_${tag.id}")
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showTagPicker = true }
                                .testTag("editor_add_tag_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (assignedTags.isEmpty()) "Add label" else "Labels",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Body or Checklist Content Area
                    if (uiState.noteType == NoteType.TEXT) {
                        val scrollState = rememberScrollState()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp)
                        ) {
                            if (uiState.body.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.editor_body_hint),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 17.sp,
                                        lineHeight = 27.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                            }
                            BasicTextField(
                                value = uiState.body,
                                onValueChange = viewModel::onBodyChange,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 27.sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(480.dp)
                                    .testTag("editor_body_input")
                            )
                        }
                    } else {
                        val uncompletedItems = remember(uiState.checklistItems) {
                            uiState.checklistItems.filterNot { it.isChecked }
                        }
                        val completedItems = remember(uiState.checklistItems) {
                            uiState.checklistItems.filter { it.isChecked }
                        }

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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                items = uncompletedItems,
                                key = { it.localKey }
                            ) { item ->
                                Box(modifier = Modifier.animateItem()) {
                                    ChecklistEditorRow(
                                        item = item,
                                        strikeThroughCompleted = settings.strikeThroughCompleted,
                                        shouldFocus = uiState.focusNewItemKey == item.localKey,
                                        onFocusConsumed = viewModel::consumeFocusNewItemKey,
                                        onCheckedChange = { checked ->
                                            viewModel.onChecklistItemCheckedChange(item.localKey, checked)
                                        },
                                        onTextChange = { text ->
                                            viewModel.onChecklistItemTextChange(item.localKey, text)
                                        },
                                        onNextAction = {
                                            viewModel.addChecklistItem(afterLocalKey = item.localKey)
                                        },
                                        onRemove = {
                                            viewModel.removeChecklistItem(item.localKey)
                                        }
                                    )
                                }
                            }

                            item(key = "add_item_row") {
                                Surface(
                                    onClick = { viewModel.addChecklistItem() },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, start = 4.dp, end = 4.dp)
                                        .testTag("editor_add_checklist_item")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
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
                                            .padding(top = 18.dp, bottom = 6.dp, start = 8.dp, end = 8.dp)
                                    ) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Completed (${completedItems.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("completed_section_header")
                                        )
                                    }
                                }

                                items(
                                    items = completedItems,
                                    key = { it.localKey }
                                ) { item ->
                                    Box(modifier = Modifier.animateItem()) {
                                        ChecklistEditorRow(
                                            item = item,
                                            strikeThroughCompleted = settings.strikeThroughCompleted,
                                            shouldFocus = uiState.focusNewItemKey == item.localKey,
                                            onFocusConsumed = viewModel::consumeFocusNewItemKey,
                                            onCheckedChange = { checked ->
                                                viewModel.onChecklistItemCheckedChange(item.localKey, checked)
                                            },
                                            onTextChange = { text ->
                                                viewModel.onChecklistItemTextChange(item.localKey, text)
                                            },
                                            onNextAction = {
                                                viewModel.addChecklistItem(afterLocalKey = item.localKey)
                                            },
                                            onRemove = {
                                                viewModel.removeChecklistItem(item.localKey)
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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    text = stringResource(R.string.delete_confirm_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.delete_confirm_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteCurrentNote(onNavigateBack)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.delete_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(text = stringResource(R.string.cancel_action))
                }
            }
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

    if (showFolderPicker) {
        FolderPickerDialog(
            title = "Choose Folder",
            allFolders = allFolders,
            selectedFolderId = uiState.folderId,
            isSelectionMode = true,
            isDark = isDark,
            onSelectFolder = viewModel::setFolder,
            onCreateFolder = viewModel::createAndAssignFolder,
            onUpdateFolder = viewModel::updateFolder,
            onDeleteFolder = viewModel::deleteFolder,
            onDismiss = { showFolderPicker = false }
        )
    }

    exportSnapshot?.let { snapshot ->
        ExportNoteDialog(
            noteWithItems = snapshot,
            noteExporter = noteExporter,
            isDark = isDark,
            onDismiss = { exportSnapshot = null }
        )
    }
}

@Composable
private fun SaveStatusChip(saveStatus: SaveStatus) {
    if (saveStatus == SaveStatus.IDLE) return

    val isSaved = saveStatus == SaveStatus.SAVED
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSaved) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isSaved) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            Text(
                text = if (isSaved) stringResource(R.string.saved_label) else "Saving…",
                style = MaterialTheme.typography.labelSmall,
                color = if (isSaved) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun PaperTintStrip(
    selectedColorIndex: Int,
    isDark: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Paper",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NotePaperTint.entries.forEach { tint ->
                    val selected = selectedColorIndex == tint.index
                    val fillColor = if (isDark) tint.darkColor else tint.lightColor
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(fillColor)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape
                            )
                            .clickable { onSelect(tint.index) }
                            .testTag("paper_tint_${tint.index}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = tint.label,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistEditorRow(
    item: EditableChecklistItem,
    strikeThroughCompleted: Boolean,
    shouldFocus: Boolean,
    onFocusConsumed: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    onTextChange: (String) -> Unit,
    onNextAction: () -> Unit,
    onRemove: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(shouldFocus) {
        if (shouldFocus) {
            focusRequester.requestFocus()
            onFocusConsumed()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 48dp touch target for accessible checkbox
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable { onCheckedChange(!item.isChecked) }
                .testTag("checklist_checkbox_${item.localKey}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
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
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
        ) {
            if (item.text.isEmpty()) {
                Text(
                    text = "Tick item…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
            }
            BasicTextField(
                value = item.text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                    textDecoration = if (item.isChecked && strikeThroughCompleted) {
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
                    .testTag("checklist_input_${item.localKey}")
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .size(48.dp)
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
