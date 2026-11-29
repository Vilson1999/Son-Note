package com.example.ui.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.export.NoteExporter
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.preferences.FolderFilter
import com.example.data.preferences.NoteFilterType
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ViewMode
import com.example.ui.components.ColoredTagChip
import com.example.ui.components.ExportNoteDialog
import com.example.ui.components.FolderChip
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.TagPickerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesListScreen(
    viewModel: NotesListViewModel,
    noteExporter: NoteExporter,
    onCreateNote: (NoteType, Long?) -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()

    var pendingDeleteNote by remember { mutableStateOf<NoteWithItems?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showTagManager by remember { mutableStateOf(false) }
    var showFolderManager by remember { mutableStateOf(false) }
    var movingNoteTarget by remember { mutableStateOf<NoteWithItems?>(null) }
    var exportingNoteTarget by remember { mutableStateOf<NoteWithItems?>(null) }
    var isCreationPillVisible by remember { mutableStateOf(true) }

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
    LaunchedEffect(readyState?.settings?.viewMode, readyState?.notes?.isEmpty()) {
        isCreationPillVisible = true
    }
    val isCurrentlyDark = when (readyState?.settings?.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM, null -> systemDark
    }
    val activeFolderId = (readyState?.selectedFolderFilter as? FolderFilter.Folder)?.folderId

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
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
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = MaterialTheme.typography.headlineLarge.fontSize
                            ),
                            color = MaterialTheme.colorScheme.onBackground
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
                    IconButton(
                        onClick = { viewModel.toggleLightDark(isCurrentlyDark) },
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isCurrentlyDark) {
                                Icons.Outlined.LightMode
                            } else {
                                Icons.Outlined.DarkMode
                            },
                            contentDescription = stringResource(R.string.toggle_theme),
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
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = isCreationPillVisible,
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
                            onClick = { onCreateNote(NoteType.TEXT, activeFolderId) },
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
                            onClick = { onCreateNote(NoteType.CHECKLIST, activeFolderId) },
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
                        // Search Bar
                        SearchPillBar(
                            query = state.searchQuery,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onClear = viewModel::clearSearch,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )

                        // Folders / Categories Strip
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "manage_folders_button") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showFolderManager = true }
                                        .testTag("manage_folders_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CreateNewFolder,
                                            contentDescription = "Manage folders",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Folders",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            item(key = "folder_all") {
                                val selected = state.selectedFolderFilter == FolderFilter.All
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { viewModel.onFolderFilterSelected(FolderFilter.All) }
                                        .testTag("folder_chip_all")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FolderCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = "All (${state.totalNotesCount})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }

                            items(
                                items = state.allFolders,
                                key = { "folder_${it.id}" }
                            ) { folder ->
                                val selected = state.selectedFolderFilter == FolderFilter.Folder(folder.id)
                                FolderChip(
                                    name = folder.name,
                                    iconKey = folder.iconKey,
                                    colorIndex = folder.colorIndex,
                                    isDark = isCurrentlyDark,
                                    count = state.folderCounts[folder.id] ?: 0,
                                    selected = selected,
                                    onClick = {
                                        viewModel.onFolderFilterSelected(FolderFilter.Folder(folder.id))
                                    },
                                    modifier = Modifier.testTag("folder_chip_${folder.id}")
                                )
                            }

                            if (state.unfiledCount > 0 || state.selectedFolderFilter == FolderFilter.Unfiled) {
                                item(key = "folder_unfiled") {
                                    val selected = state.selectedFolderFilter == FolderFilter.Unfiled
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.outline
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                viewModel.onFolderFilterSelected(FolderFilter.Unfiled)
                                            }
                                            .testTag("folder_chip_unfiled")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.FolderOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Unfiled (${state.unfiledCount})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Filter Chips + Sort Dropdown Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NoteFilterType.entries.forEach { filter ->
                                    val selected = state.filterType == filter
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.onFilterTypeSelected(filter) },
                                        label = {
                                            Text(
                                                text = filter.label,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                                    )
                                }
                            }

                            Box {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { sortMenuExpanded = true }
                                        .testTag("sort_order_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                                            contentDescription = "Sort notes",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = state.settings.sortOrder.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false }
                                ) {
                                    SortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = { Text(order.label) },
                                            trailingIcon = {
                                                if (state.settings.sortOrder == order) {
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
                        }

                        // Colored Tag Filter Strip
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "manage_labels_chip") {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showTagManager = true }
                                        .testTag("manage_tags_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Label,
                                            contentDescription = "Manage labels",
                                            modifier = Modifier.size(15.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (state.allTags.isEmpty()) "Add Label" else "Labels",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            items(
                                items = state.allTags,
                                key = { it.id }
                            ) { tag ->
                                ColoredTagChip(
                                    tag = tag,
                                    isDark = isCurrentlyDark,
                                    selected = state.selectedTagId == tag.id,
                                    onClick = { viewModel.onTagFilterSelected(tag.id) },
                                    modifier = Modifier.testTag("filter_tag_${tag.id}")
                                )
                            }
                        }

                        val showFolderBadgeOnCards = state.selectedFolderFilter == FolderFilter.All

                        if (state.notes.isEmpty()) {
                            EmptyNotesState(
                                isSearching = state.searchQuery.isNotBlank() ||
                                    state.filterType != NoteFilterType.ALL ||
                                    state.selectedTagId != null ||
                                    state.selectedFolderFilter != FolderFilter.All,
                                onClearSearch = {
                                    viewModel.clearAllFilters()
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            )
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
                                        top = 8.dp,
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
                                                showFolderBadge = showFolderBadgeOnCards,
                                                onClick = { onOpenNote(entry.note.id) },
                                                onTogglePin = {
                                                    viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                                },
                                                onMoveToFolder = { movingNoteTarget = entry },
                                                onExportClick = { exportingNoteTarget = entry },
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
                                            showFolderBadge = showFolderBadgeOnCards,
                                            onClick = { onOpenNote(entry.note.id) },
                                            onTogglePin = {
                                                viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                            },
                                            onMoveToFolder = { movingNoteTarget = entry },
                                            onExportClick = { exportingNoteTarget = entry },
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
                                    val rowHeight = ((maxHeight - 48.dp) / 3f).coerceAtLeast(156.dp)
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = 128.dp
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (pinnedNotes.isNotEmpty()) {
                                            item(
                                                key = "grid_header_pinned",
                                                span = { GridItemSpan(2) }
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
                                                    showFolderBadge = showFolderBadgeOnCards,
                                                    onClick = { onOpenNote(entry.note.id) },
                                                    onTogglePin = {
                                                        viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                                    },
                                                    onMoveToFolder = { movingNoteTarget = entry },
                                                    onExportClick = { exportingNoteTarget = entry },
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
                                                    span = { GridItemSpan(2) }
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
                                                showFolderBadge = showFolderBadgeOnCards,
                                                onClick = { onOpenNote(entry.note.id) },
                                                onTogglePin = {
                                                    viewModel.togglePin(entry.note.id, entry.note.isPinned)
                                                },
                                                onMoveToFolder = { movingNoteTarget = entry },
                                                onExportClick = { exportingNoteTarget = entry },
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

    if (showTagManager && readyState != null) {
        TagPickerDialog(
            title = "Manage Labels",
            allTags = readyState.allTags,
            selectedTagIds = null,
            isDark = isCurrentlyDark,
            onToggleTag = null,
            onCreateTag = viewModel::createTag,
            onUpdateTagColor = { tag, newColor ->
                viewModel.updateTag(tag.copy(colorIndex = newColor))
            },
            onDeleteTag = viewModel::deleteTag,
            onDismiss = { showTagManager = false }
        )
    }

    if (showFolderManager && readyState != null) {
        FolderPickerDialog(
            title = "Manage Folders",
            allFolders = readyState.allFolders,
            folderCounts = readyState.folderCounts,
            isSelectionMode = false,
            isDark = isCurrentlyDark,
            onCreateFolder = viewModel::createFolder,
            onUpdateFolder = viewModel::updateFolder,
            onDeleteFolder = viewModel::deleteFolder,
            onDismiss = { showFolderManager = false }
        )
    }

    movingNoteTarget?.let { target ->
        if (readyState != null) {
            FolderPickerDialog(
                title = "Move to Folder",
                allFolders = readyState.allFolders,
                folderCounts = readyState.folderCounts,
                selectedFolderId = target.note.folderId,
                isSelectionMode = true,
                isDark = isCurrentlyDark,
                onSelectFolder = { folderId ->
                    viewModel.moveNoteToFolder(target.note.id, folderId)
                },
                onCreateFolder = viewModel::createFolder,
                onUpdateFolder = viewModel::updateFolder,
                onDeleteFolder = viewModel::deleteFolder,
                onDismiss = { movingNoteTarget = null }
            )
        }
    }

    exportingNoteTarget?.let { target ->
        ExportNoteDialog(
            noteWithItems = target,
            noteExporter = noteExporter,
            isDark = isCurrentlyDark,
            onDismiss = { exportingNoteTarget = null }
        )
    }
}

@Composable
private fun SearchPillBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_notes_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("clear_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyNotesState(
    isSearching: Boolean,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (isSearching) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.SearchOff,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.empty_search_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_search_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = onClearSearch) {
                Text(text = stringResource(R.string.clear_search))
            }
        } else {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .height(180.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_notes),
                    contentDescription = "Empty notebook illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.empty_notes_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.empty_notes_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 300.dp)
            )
            Spacer(modifier = Modifier.height(64.dp))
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
