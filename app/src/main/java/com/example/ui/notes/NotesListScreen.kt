package com.example.ui.notes

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.export.NoteExporter
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ViewMode
import com.example.ui.components.ExportNoteDialog
import com.example.ui.components.ShareSaveDialogMode
import com.example.ui.components.TagPickerDialog

private data class ShareSaveRequest(
    val notes: List<NoteWithItems>,
    val mode: ShareSaveDialogMode
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesListScreen(
    viewModel: NotesListViewModel,
    noteExporter: NoteExporter,
    onCreateNote: (NoteType) -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current

    var pendingDeleteNote by remember { mutableStateOf<NoteWithItems?>(null) }
    var pendingBatchDeleteCount by remember { mutableStateOf<Int?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var pendingShareSaveRequest by remember { mutableStateOf<ShareSaveRequest?>(null) }
    var pendingLabelNoteId by remember { mutableStateOf<Long?>(null) }
    var isCreationPillVisible by remember { mutableStateOf(true) }

    val shareNote: (NoteWithItems) -> Unit = { entry ->
        pendingShareSaveRequest = ShareSaveRequest(
            notes = listOf(entry),
            mode = ShareSaveDialogMode.SHARE
        )
    }

    val saveNoteFile: (NoteWithItems) -> Unit = { entry ->
        pendingShareSaveRequest = ShareSaveRequest(
            notes = listOf(entry),
            mode = ShareSaveDialogMode.SAVE
        )
    }

    val printNote: (NoteWithItems) -> Unit = { entry ->
        noteExporter.printNote(
            activityContext = context,
            noteWithItems = entry
        ).onFailure { err ->
            Toast.makeText(
                context,
                err.localizedMessage ?: "Unable to print note",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f) {
                    isCreationPillVisible = false
                } else if (available.y > 6f) {
                    isCreationPillVisible = true
                }
                return Offset.Zero
            }
        }
    }

    val readyState = uiState as? NotesListUiState.Ready
    val isSelectionMode = readyState?.isSelectionMode == true
    val isCurrentlyDark = when (readyState?.settings?.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM, null -> systemDark
    }
    LaunchedEffect(readyState?.settings?.viewMode, readyState?.notes?.isEmpty()) {
        isCreationPillVisible = true
    }

    BackHandler(enabled = isSelectionMode) {
        viewModel.clearSelection()
    }

    val shareSelectedNotes: () -> Unit = {
        val selectedList = readyState?.notes
            ?.filter { it.note.id in readyState.selectedNoteIds }
            .orEmpty()
        if (selectedList.isNotEmpty()) {
            pendingShareSaveRequest = ShareSaveRequest(
                notes = selectedList,
                mode = ShareSaveDialogMode.SHARE
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val selectionState = readyState?.takeIf { it.isSelectionMode }
            if (selectionState != null) {
                val selectedCount = selectionState.selectedNoteIds.size
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = viewModel::clearSelection,
                            modifier = Modifier.testTag("selection_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.exit_selection_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "$selectedCount selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("selection_count_text")
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.toggleSelectAll(readyState.notes.map { it.note.id })
                            },
                            modifier = Modifier.testTag("selection_select_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SelectAll,
                                contentDescription = stringResource(R.string.select_all_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = shareSelectedNotes,
                            modifier = Modifier.testTag("selection_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.share_selected_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (readyState.settings.confirmBeforeDelete) {
                                    pendingBatchDeleteCount = selectedCount
                                } else {
                                    viewModel.deleteSelectedNotes()
                                }
                            },
                            modifier = Modifier.testTag("selection_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.delete_selected_cd),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                        if (readyState != null && readyState.totalNotesCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${readyState.totalNotesCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("sort_order_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = "Sort notes",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            val activeSort = readyState?.settings?.sortOrder ?: SortOrder.UPDATED_DESC
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    trailingIcon = {
                                        if (activeSort == order) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        sortMenuExpanded = false
                                        viewModel.updateSortOrder(order)
                                    }
                                )
                            }
                        }
                    }

                    val currentThemeMode = readyState?.settings?.themeMode ?: ThemeMode.SYSTEM
                    IconButton(
                        onClick = { viewModel.cycleThemeMode(currentThemeMode) },
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = when (currentThemeMode) {
                                ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                ThemeMode.DARK -> Icons.Outlined.DarkMode
                            },
                            contentDescription = when (currentThemeMode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.theme_mode_auto_cd)
                                ThemeMode.LIGHT -> stringResource(R.string.theme_mode_light_cd)
                                ThemeMode.DARK -> stringResource(R.string.theme_mode_dark_cd)
                            },
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    val currentViewMode = readyState?.settings?.viewMode ?: ViewMode.LIST
                    IconButton(
                        onClick = { viewModel.toggleViewMode(currentViewMode) },
                        modifier = Modifier.testTag("view_mode_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (currentViewMode == ViewMode.LIST) {
                                Icons.Outlined.GridView
                            } else {
                                Icons.Outlined.ViewAgenda
                            },
                            contentDescription = if (currentViewMode == ViewMode.LIST) {
                                stringResource(R.string.toggle_view_grid)
                            } else {
                                stringResource(R.string.toggle_view_list)
                            },
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.open_settings),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            )
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = isCreationPillVisible && !isSelectionMode,
                enter = slideInVertically(initialOffsetY = { it * 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it * 2 }) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    shadowElevation = 6.dp,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp)
                        .testTag("creation_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onCreateNote(NoteType.TEXT) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fab_new_note")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = stringResource(R.string.new_note),
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(24.dp),
                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.3f)
                        )

                        IconButton(
                            onClick = { onCreateNote(NoteType.CHECKLIST) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fab_new_checklist")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckBox,
                                contentDescription = stringResource(R.string.new_checklist),
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollConnection)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .align(Alignment.TopCenter)
            ) {
                when (val state = uiState) {
                    is NotesListUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    is NotesListUiState.Ready -> {
                        if (state.notes.isEmpty()) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val pinnedNotes = remember(state.notes) {
                                state.notes.filter { it.note.isPinned }
                            }
                            val unpinnedNotes = remember(state.notes) {
                                state.notes.filterNot { it.note.isPinned }
                            }

                            if (state.settings.viewMode == ViewMode.LIST) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 720.dp)
                                        .align(Alignment.CenterHorizontally),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = 128.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (pinnedNotes.isNotEmpty()) {
                                        item(key = "header_pinned") {
                                            SectionLabelRow(
                                                title = "Pinned (${pinnedNotes.size})",
                                                isPinnedSection = true,
                                                modifier = Modifier.testTag("pinned_section_header")
                                            )
                                        }
                                        items(
                                            items = pinnedNotes,
                                            key = { it.note.id }
                                        ) { entry ->
                                            NoteCard(
                                                noteWithItems = entry,
                                                settings = state.settings,
                                                isGrid = false,
                                                gridColumns = 1,
                                                isSelectionMode = state.isSelectionMode,
                                                isSelected = entry.note.id in state.selectedNoteIds,
                                                onClick = {
                                                    if (state.isSelectionMode) {
                                                        viewModel.toggleNoteSelection(entry.note.id)
                                                    } else {
                                                        onOpenNote(entry.note.id)
                                                    }
                                                },
                                                onLongClick = { viewModel.startSelection(entry.note.id) },
                                                onTogglePin = {
                                                    viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                                },
                                                onLabelsClick = { pendingLabelNoteId = entry.note.id },
                                                onShareClick = { shareNote(entry) },
                                                onSaveClick = { saveNoteFile(entry) },
                                                onPrintClick = { printNote(entry) },
                                                onDeleteClick = {
                                                    if (state.settings.confirmBeforeDelete) {
                                                        pendingDeleteNote = entry
                                                    } else {
                                                        viewModel.deleteNote(entry.note.id)
                                                    }
                                                },
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                        if (unpinnedNotes.isNotEmpty()) {
                                            item(key = "header_others") {
                                                SectionLabelRow(
                                                    title = "Notes (${unpinnedNotes.size})",
                                                    isPinnedSection = false,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            }
                                        }
                                    }

                                    items(
                                        items = unpinnedNotes,
                                        key = { it.note.id }
                                    ) { entry ->
                                        NoteCard(
                                            noteWithItems = entry,
                                            settings = state.settings,
                                            isGrid = false,
                                            gridColumns = 1,
                                            isSelectionMode = state.isSelectionMode,
                                            isSelected = entry.note.id in state.selectedNoteIds,
                                            onClick = {
                                                if (state.isSelectionMode) {
                                                    viewModel.toggleNoteSelection(entry.note.id)
                                                } else {
                                                    onOpenNote(entry.note.id)
                                                }
                                            },
                                            onLongClick = { viewModel.startSelection(entry.note.id) },
                                            onTogglePin = {
                                                viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                            },
                                            onLabelsClick = { pendingLabelNoteId = entry.note.id },
                                            onShareClick = { shareNote(entry) },
                                            onSaveClick = { saveNoteFile(entry) },
                                            onPrintClick = { printNote(entry) },
                                            onDeleteClick = {
                                                if (state.settings.confirmBeforeDelete) {
                                                    pendingDeleteNote = entry
                                                } else {
                                                    viewModel.deleteNote(entry.note.id)
                                                }
                                            },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }
                            } else {
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    val gridRows = state.settings.gridRows.coerceIn(1, 5)
                                    val gridColumns = state.settings.gridColumns.coerceIn(1, 4)
                                    val horizontalPadding = if (gridColumns >= 3) 10.dp else 16.dp
                                    val gridSpacing = if (gridColumns >= 3) 8.dp else 12.dp
                                    val usableHeight = (maxHeight - 28.dp - gridSpacing * (gridRows - 1))
                                        .coerceAtLeast(140.dp)
                                    val rowHeight = (usableHeight / gridRows).coerceAtLeast(116.dp)

                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(gridColumns),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = horizontalPadding,
                                            end = horizontalPadding,
                                            top = 6.dp,
                                            bottom = 128.dp
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                                        verticalArrangement = Arrangement.spacedBy(gridSpacing)
                                    ) {
                                        if (pinnedNotes.isNotEmpty()) {
                                            item(
                                                key = "grid_header_pinned",
                                                span = { GridItemSpan(gridColumns) }
                                            ) {
                                                SectionLabelRow(
                                                    title = "Pinned (${pinnedNotes.size})",
                                                    isPinnedSection = true,
                                                    modifier = Modifier.testTag("pinned_section_header")
                                                )
                                            }
                                            items(
                                                items = pinnedNotes,
                                                key = { it.note.id }
                                            ) { entry ->
                                                NoteCard(
                                                    noteWithItems = entry,
                                                    settings = state.settings,
                                                    isGrid = true,
                                                    gridColumns = gridColumns,
                                                    isSelectionMode = state.isSelectionMode,
                                                    isSelected = entry.note.id in state.selectedNoteIds,
                                                    onClick = {
                                                        if (state.isSelectionMode) {
                                                            viewModel.toggleNoteSelection(entry.note.id)
                                                        } else {
                                                            onOpenNote(entry.note.id)
                                                        }
                                                    },
                                                    onLongClick = { viewModel.startSelection(entry.note.id) },
                                                    onTogglePin = {
                                                        viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                                    },
                                                    onLabelsClick = { pendingLabelNoteId = entry.note.id },
                                                    onShareClick = { shareNote(entry) },
                                                    onSaveClick = { saveNoteFile(entry) },
                                                    onPrintClick = { printNote(entry) },
                                                    onDeleteClick = {
                                                        if (state.settings.confirmBeforeDelete) {
                                                            pendingDeleteNote = entry
                                                        } else {
                                                            viewModel.deleteNote(entry.note.id)
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .height(rowHeight)
                                                        .animateItem()
                                                )
                                            }
                                            if (unpinnedNotes.isNotEmpty()) {
                                                item(
                                                    key = "grid_header_others",
                                                    span = { GridItemSpan(gridColumns) }
                                                ) {
                                                    SectionLabelRow(
                                                        title = "Notes (${unpinnedNotes.size})",
                                                        isPinnedSection = false,
                                                        modifier = Modifier.padding(top = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        items(
                                            items = unpinnedNotes,
                                            key = { it.note.id }
                                        ) { entry ->
                                            NoteCard(
                                                noteWithItems = entry,
                                                settings = state.settings,
                                                isGrid = true,
                                                gridColumns = gridColumns,
                                                isSelectionMode = state.isSelectionMode,
                                                isSelected = entry.note.id in state.selectedNoteIds,
                                                onClick = {
                                                    if (state.isSelectionMode) {
                                                        viewModel.toggleNoteSelection(entry.note.id)
                                                    } else {
                                                        onOpenNote(entry.note.id)
                                                    }
                                                },
                                                onLongClick = { viewModel.startSelection(entry.note.id) },
                                                onTogglePin = {
                                                    viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                                },
                                                onLabelsClick = { pendingLabelNoteId = entry.note.id },
                                                onShareClick = { shareNote(entry) },
                                                onSaveClick = { saveNoteFile(entry) },
                                                onPrintClick = { printNote(entry) },
                                                onDeleteClick = {
                                                    if (state.settings.confirmBeforeDelete) {
                                                        pendingDeleteNote = entry
                                                    } else {
                                                        viewModel.deleteNote(entry.note.id)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(rowHeight)
                                                    .animateItem()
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

    pendingDeleteNote?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteNote = null },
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
                        viewModel.deleteNote(target.note.id)
                        pendingDeleteNote = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.delete_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteNote = null }) {
                    Text(text = stringResource(R.string.cancel_action))
                }
            }
        )
    }

    pendingBatchDeleteCount?.let { count ->
        AlertDialog(
            onDismissRequest = { pendingBatchDeleteCount = null },
            title = {
                Text(
                    text = stringResource(R.string.batch_delete_confirm_title, count),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.batch_delete_confirm_message, count),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSelectedNotes()
                        pendingBatchDeleteCount = null
                    },
                    modifier = Modifier.testTag("confirm_batch_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBatchDeleteCount = null }) {
                    Text(text = stringResource(R.string.cancel_action))
                }
            }
        )
    }

    pendingShareSaveRequest?.let { request ->
        ExportNoteDialog(
            notes = request.notes,
            noteExporter = noteExporter,
            isDark = isCurrentlyDark,
            mode = request.mode,
            backupFolderUri = readyState?.settings?.backupFolderUri,
            backupFolderName = readyState?.settings?.backupFolderName.orEmpty(),
            onDismiss = { pendingShareSaveRequest = null },
            onCompleted = {
                pendingShareSaveRequest = null
                if (isSelectionMode) {
                    viewModel.clearSelection()
                }
            }
        )
    }

    pendingLabelNoteId?.let { targetNoteId ->
        val targetNote = readyState?.notes?.firstOrNull { it.note.id == targetNoteId }
        if (targetNote != null) {
            val selectedIds = targetNote.tags.map { it.id }.toSet()
            TagPickerDialog(
                title = "Note Labels",
                allTags = readyState.allTags,
                selectedTagIds = selectedIds,
                isDark = isCurrentlyDark,
                onToggleTag = { tagId ->
                    viewModel.toggleTagForNote(
                        noteId = targetNoteId,
                        tagId = tagId,
                        currentlyAssigned = tagId in selectedIds
                    )
                },
                onCreateTag = { name, colorIndex ->
                    viewModel.createAndAssignTagForNote(
                        noteId = targetNoteId,
                        name = name,
                        colorIndex = colorIndex
                    )
                },
                onUpdateTagColor = { tag, newColor ->
                    viewModel.updateTag(tag.copy(colorIndex = newColor))
                },
                onDeleteTag = viewModel::deleteTag,
                onDismiss = { pendingLabelNoteId = null }
            )
        }
    }
}

@Composable
private fun SectionLabelRow(
    title: String,
    isPinnedSection: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isPinnedSection) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = if (isPinnedSection) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}
