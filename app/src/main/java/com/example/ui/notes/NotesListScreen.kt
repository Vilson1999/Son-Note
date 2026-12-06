package com.example.ui.notes

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewAgenda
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ExportNoteDialog
import com.example.ui.components.LocalWaterDropUiEnabled
import com.example.ui.components.MaterialAppBackground
import com.example.ui.components.ShareSaveDialogMode
import com.example.ui.components.TagPickerDialog
import com.example.ui.components.WaterDropIconBadge
import com.example.ui.components.WaterDropIconButton
import com.example.ui.components.WaterDropPillSurface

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
    var pinnedFolderExpanded by remember { mutableStateOf(true) }
    var notesFolderExpanded by remember { mutableStateOf(true) }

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
    val materialUiEnabled = readyState?.settings?.materialDesignUiEnabled ?: true
    val waterDropUiEnabled = readyState?.settings?.waterDropUiEnabled ?: LocalWaterDropUiEnabled.current
    val isSelectionMode = readyState?.isSelectionMode == true
    val isCurrentlyDark = when (readyState?.settings?.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM, null -> systemDark
    }
    LaunchedEffect(readyState?.settings?.viewMode, readyState?.notes?.isEmpty()) {
        isCreationPillVisible = true
    }

    LaunchedEffect(viewModel) {
        viewModel.refreshMessages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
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

    MaterialAppBackground(enabled = materialUiEnabled) {
        Scaffold(
            containerColor = Color.Transparent,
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
                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = viewModel::clearSelection,
                                waterDropEnabled = true,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .testTag("selection_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.exit_selection_cd),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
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
                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = {
                                    viewModel.toggleSelectAll(readyState.notes.map { it.note.id })
                                },
                                waterDropEnabled = true,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("selection_select_all_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.SelectAll else Icons.Outlined.SelectAll,
                                    contentDescription = stringResource(R.string.select_all_cd),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            WaterDropIconButton(
                                onClick = shareSelectedNotes,
                                waterDropEnabled = true,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("selection_share_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.Share else Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.share_selected_cd),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            WaterDropIconButton(
                                onClick = { pendingBatchDeleteCount = selectedCount },
                                waterDropEnabled = true,
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("selection_delete_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.Delete else Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete_selected_cd),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    viewModel.toggleSelectAll(readyState.notes.map { it.note.id })
                                },
                                modifier = Modifier.testTag("selection_select_all_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.SelectAll else Icons.Outlined.SelectAll,
                                    contentDescription = stringResource(R.string.select_all_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = shareSelectedNotes,
                                modifier = Modifier.testTag("selection_share_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.Share else Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.share_selected_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { pendingBatchDeleteCount = selectedCount },
                                modifier = Modifier.testTag("selection_delete_button")
                            ) {
                                Icon(
                                    imageVector = if (materialUiEnabled) Icons.Filled.Delete else Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete_selected_cd),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = if (materialUiEnabled) {
                            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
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
                                    .background(
                                        if (materialUiEnabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        }
                                    )
                            )
                            if (readyState != null && readyState.totalNotesCount > 0) {
                                val countBg = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                                val countFg = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                if (waterDropUiEnabled) {
                                    WaterDropPillSurface(
                                        waterDropEnabled = true,
                                        shape = CircleShape,
                                        containerColor = countBg,
                                        contentColor = countFg
                                    ) {
                                        Text(
                                            text = "${readyState.totalNotesCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = countFg,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(if (materialUiEnabled) 12.dp else 10.dp),
                                        color = countBg
                                    ) {
                                        Text(
                                            text = "${readyState.totalNotesCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = countFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        Box {
                            HomeActionIconButton(
                                materialUiEnabled = materialUiEnabled,
                                waterDropUiEnabled = waterDropUiEnabled,
                                icon = if (materialUiEnabled) Icons.AutoMirrored.Filled.Sort else Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = "Sort notes",
                                onClick = { sortMenuExpanded = true },
                                modifier = Modifier.testTag("sort_order_button")
                            )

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
                        HomeActionIconButton(
                            materialUiEnabled = materialUiEnabled,
                            waterDropUiEnabled = waterDropUiEnabled,
                            icon = when (currentThemeMode) {
                                ThemeMode.SYSTEM -> if (materialUiEnabled) Icons.Filled.BrightnessAuto else Icons.Outlined.BrightnessAuto
                                ThemeMode.LIGHT -> if (materialUiEnabled) Icons.Filled.LightMode else Icons.Outlined.LightMode
                                ThemeMode.DARK -> if (materialUiEnabled) Icons.Filled.DarkMode else Icons.Outlined.DarkMode
                            },
                            contentDescription = when (currentThemeMode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.theme_mode_auto_cd)
                                ThemeMode.LIGHT -> stringResource(R.string.theme_mode_light_cd)
                                ThemeMode.DARK -> stringResource(R.string.theme_mode_dark_cd)
                            },
                            onClick = { viewModel.cycleThemeMode(currentThemeMode) },
                            modifier = Modifier.testTag("theme_toggle_button")
                        )

                        val currentViewMode = readyState?.settings?.viewMode ?: ViewMode.LIST
                        HomeActionIconButton(
                            materialUiEnabled = materialUiEnabled,
                            waterDropUiEnabled = waterDropUiEnabled,
                            icon = if (currentViewMode == ViewMode.LIST) {
                                if (materialUiEnabled) Icons.Filled.GridView else Icons.Outlined.GridView
                            } else {
                                if (materialUiEnabled) Icons.Filled.ViewAgenda else Icons.Outlined.ViewAgenda
                            },
                            contentDescription = if (currentViewMode == ViewMode.LIST) {
                                stringResource(R.string.toggle_view_grid)
                            } else {
                                stringResource(R.string.toggle_view_list)
                            },
                            onClick = { viewModel.toggleViewMode(currentViewMode) },
                            modifier = Modifier.testTag("view_mode_toggle_button")
                        )

                        HomeActionIconButton(
                            materialUiEnabled = materialUiEnabled,
                            waterDropUiEnabled = waterDropUiEnabled,
                            icon = if (materialUiEnabled) Icons.Filled.Settings else Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.open_settings),
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("settings_button")
                        )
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
                val pillContainerColor = if (materialUiEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondary
                }
                val pillContentColor = if (materialUiEnabled) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondary
                }
                val dividerColor = if (materialUiEnabled) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.3f)
                }
                val pillShape = if (waterDropUiEnabled) {
                    RoundedCornerShape(50)
                } else {
                    RoundedCornerShape(if (materialUiEnabled) 20.dp else 28.dp)
                }

                val pillButtons: @Composable () -> Unit = {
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
                                imageVector = if (materialUiEnabled) Icons.Filled.EditNote else Icons.Outlined.EditNote,
                                contentDescription = stringResource(R.string.new_note),
                                tint = pillContentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(24.dp),
                            color = dividerColor
                        )

                        IconButton(
                            onClick = { onCreateNote(NoteType.CHECKLIST) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fab_new_checklist")
                        ) {
                            Icon(
                                imageVector = if (materialUiEnabled) Icons.Filled.CheckBox else Icons.Outlined.CheckBox,
                                contentDescription = stringResource(R.string.new_checklist),
                                tint = pillContentColor,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }

                if (waterDropUiEnabled) {
                    WaterDropPillSurface(
                        waterDropEnabled = true,
                        shape = pillShape,
                        containerColor = pillContainerColor,
                        contentColor = pillContentColor,
                        shadowElevation = 0.dp,
                        borderWidth = 1.dp,
                        tintAlpha = 0.88f,
                        showLightEffects = false,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 8.dp)
                            .testTag("creation_pill")
                    ) {
                        pillButtons()
                    }
                } else {
                    Surface(
                        shape = pillShape,
                        color = pillContainerColor,
                        contentColor = pillContentColor,
                        shadowElevation = 6.dp,
                        tonalElevation = if (materialUiEnabled) 6.dp else 4.dp,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 8.dp)
                            .testTag("creation_pill")
                    ) {
                        pillButtons()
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
                        val pullToRefreshState = rememberPullToRefreshState()
                        PullToRefreshBox(
                            isRefreshing = state.isRefreshing,
                            onRefresh = viewModel::refreshNotes,
                            state = pullToRefreshState,
                            indicator = {
                                PullToRefreshDefaults.Indicator(
                                    state = pullToRefreshState,
                                    isRefreshing = state.isRefreshing,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_pull_to_refresh")
                        ) {
                        if (state.notes.isEmpty()) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 128.dp)
                            ) {
                                item(key = "empty_state_pull_hint") {
                                    Box(
                                        modifier = Modifier
                                            .fillParentMaxSize()
                                            .padding(horizontal = 32.dp)
                                            .testTag("empty_state_pull_hint"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Pull down to scan saved notes, or tap + below to write a note",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            val pinnedNotes = remember(state.notes) {
                                state.notes.filter { it.note.isPinned }
                            }
                            val unpinnedNotes = remember(state.notes) {
                                state.notes.filterNot { it.note.isPinned }
                            }

                            val renderNoteCard: @Composable (
                                NoteWithItems,
                                Boolean,
                                Int,
                                Modifier
                            ) -> Unit = { entry, isGrid, gridColumns, cardModifier ->
                                NoteCard(
                                    noteWithItems = entry,
                                    settings = state.settings,
                                    isGrid = isGrid,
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
                                    onDeleteClick = { pendingDeleteNote = entry },
                                    modifier = cardModifier
                                )
                            }

                            val showPinnedItems = !materialUiEnabled || pinnedFolderExpanded
                            val showNotesItems = !materialUiEnabled || notesFolderExpanded

                            if (state.settings.viewMode == ViewMode.LIST) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 720.dp)
                                        .align(Alignment.TopCenter),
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
                                                title = "Pinned",
                                                count = pinnedNotes.size,
                                                isPinnedSection = true,
                                                materialUiEnabled = materialUiEnabled,
                                                waterDropUiEnabled = waterDropUiEnabled,
                                                expanded = pinnedFolderExpanded,
                                                onToggle = { pinnedFolderExpanded = !pinnedFolderExpanded },
                                                modifier = Modifier.testTag("pinned_section_header")
                                            )
                                        }
                                        if (showPinnedItems) {
                                            items(
                                                items = pinnedNotes,
                                                key = { it.note.id }
                                            ) { entry ->
                                                renderNoteCard(entry, false, 1, Modifier.animateItem())
                                            }
                                        }
                                        if (unpinnedNotes.isNotEmpty()) {
                                            item(key = "header_others") {
                                                SectionLabelRow(
                                                    title = "Notes",
                                                    count = unpinnedNotes.size,
                                                    isPinnedSection = false,
                                                    materialUiEnabled = materialUiEnabled,
                                                    waterDropUiEnabled = waterDropUiEnabled,
                                                    expanded = notesFolderExpanded,
                                                    onToggle = { notesFolderExpanded = !notesFolderExpanded },
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (showNotesItems || pinnedNotes.isEmpty()) {
                                        items(
                                            items = unpinnedNotes,
                                            key = { it.note.id }
                                        ) { entry ->
                                            renderNoteCard(entry, false, 1, Modifier.animateItem())
                                        }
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
                                                    title = "Pinned",
                                                    count = pinnedNotes.size,
                                                    isPinnedSection = true,
                                                    materialUiEnabled = materialUiEnabled,
                                                    waterDropUiEnabled = waterDropUiEnabled,
                                                    expanded = pinnedFolderExpanded,
                                                    onToggle = { pinnedFolderExpanded = !pinnedFolderExpanded },
                                                    modifier = Modifier.testTag("pinned_section_header")
                                                )
                                            }
                                            if (showPinnedItems) {
                                                items(
                                                    items = pinnedNotes,
                                                    key = { it.note.id }
                                                ) { entry ->
                                                    renderNoteCard(
                                                        entry,
                                                        true,
                                                        gridColumns,
                                                        Modifier
                                                            .height(rowHeight)
                                                            .animateItem()
                                                    )
                                                }
                                            }
                                            if (unpinnedNotes.isNotEmpty()) {
                                                item(
                                                    key = "grid_header_others",
                                                    span = { GridItemSpan(gridColumns) }
                                                ) {
                                                    SectionLabelRow(
                                                        title = "Notes",
                                                        count = unpinnedNotes.size,
                                                        isPinnedSection = false,
                                                        materialUiEnabled = materialUiEnabled,
                                                        waterDropUiEnabled = waterDropUiEnabled,
                                                        expanded = notesFolderExpanded,
                                                        onToggle = { notesFolderExpanded = !notesFolderExpanded },
                                                        modifier = Modifier.padding(top = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        if (showNotesItems || pinnedNotes.isEmpty()) {
                                            items(
                                                items = unpinnedNotes,
                                                key = { it.note.id }
                                            ) { entry ->
                                                renderNoteCard(
                                                    entry,
                                                    true,
                                                    gridColumns,
                                                    Modifier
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
        }
        }
    }

    pendingDeleteNote?.let { target ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.delete_confirm_title),
            message = stringResource(R.string.delete_confirm_message),
            onConfirm = {
                viewModel.deleteNote(target.note.id)
                pendingDeleteNote = null
            },
            onDismiss = { pendingDeleteNote = null }
        )
    }

    pendingBatchDeleteCount?.let { count ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.batch_delete_confirm_title, count),
            message = stringResource(R.string.batch_delete_confirm_message, count),
            confirmTestTag = "confirm_batch_delete_button",
            onConfirm = {
                viewModel.deleteSelectedNotes()
                pendingBatchDeleteCount = null
            },
            onDismiss = { pendingBatchDeleteCount = null }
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
private fun HomeActionIconButton(
    materialUiEnabled: Boolean,
    waterDropUiEnabled: Boolean,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (waterDropUiEnabled) {
        WaterDropIconButton(
            onClick = onClick,
            waterDropEnabled = true,
            visualSize = 38.dp,
            touchSize = 46.dp,
            containerColor = if (materialUiEnabled) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = modifier
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    } else if (materialUiEnabled) {
        FilledTonalIconButton(
            onClick = onClick,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = modifier.padding(horizontal = 2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun SectionLabelRow(
    title: String,
    count: Int,
    isPinnedSection: Boolean,
    materialUiEnabled: Boolean,
    waterDropUiEnabled: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (materialUiEnabled) {
        val rotation by animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            label = "sectionFolderChevron"
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isPinnedSection) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            tonalElevation = 1.dp,
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (waterDropUiEnabled) {
                    WaterDropIconBadge(
                        waterDropEnabled = true,
                        shape = CircleShape,
                        containerColor = if (isPinnedSection) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (isPinnedSection) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinnedSection) Icons.Filled.FolderSpecial else Icons.Filled.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (isPinnedSection) Icons.Filled.FolderSpecial else Icons.Filled.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (isPinnedSection) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPinnedSection) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                val badgeBg = if (isPinnedSection) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                }
                val badgeFg = if (isPinnedSection) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (waterDropUiEnabled) {
                    WaterDropPillSurface(
                        waterDropEnabled = true,
                        shape = CircleShape,
                        containerColor = badgeBg,
                        contentColor = badgeFg
                    ) {
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg
                    ) {
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title folder" else "Expand $title folder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(rotation)
                )
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isPinnedSection) {
                if (waterDropUiEnabled) {
                    WaterDropIconBadge(
                        waterDropEnabled = true,
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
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
            if (waterDropUiEnabled) {
                WaterDropPillSurface(
                    waterDropEnabled = true,
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = "($count)",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isPinnedSection) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
