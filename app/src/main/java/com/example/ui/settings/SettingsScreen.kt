package com.example.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.HeadingSize
import com.example.data.preferences.SettingFolder
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ViewMode
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings
    val context = LocalContext.current

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onBackupFolderSelected(context, uri)
        }
    }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFromDocumentUri(uri)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Folder 1: Backup & Storage
                item(key = SettingFolder.BACKUP_STORAGE.key) {
                    val locationSubtitle = if (settings.backupFolderName.isNotBlank()) {
                        "Location: ${settings.backupFolderName} • Auto-backup: ${if (settings.autoBackupOnSaveAndExit) "On" else "Off"}"
                    } else {
                        "Choose storage folder for note backups"
                    }

                    SettingFolderCard(
                        title = "Backup & Storage",
                        subtitle = locationSubtitle,
                        expanded = SettingFolder.BACKUP_STORAGE.key in settings.expandedFolders,
                        onToggle = { viewModel.toggleFolder(SettingFolder.BACKUP_STORAGE.key) },
                        testTag = "folder_backup_storage"
                    ) {
                        // Backup Storage Location Picker Row
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { folderPickerLauncher.launch(null) }
                                .testTag("choose_backup_location")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Backup Storage Location",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (settings.backupFolderName.isNotBlank()) {
                                            "Folder: ${settings.backupFolderName} (son_note_backup.json)"
                                        } else {
                                            "Not selected — Tap to choose storage folder"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (settings.backupFolderUri != null) {
                                    IconButton(
                                        onClick = viewModel::clearBackupFolder,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Clear backup location",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        SettingToggleRow(
                            title = "Auto-Backup on Save & Exit",
                            subtitle = "Automatically back up notes when leaving a note or exiting the app",
                            checked = settings.autoBackupOnSaveAndExit,
                            onCheckedChange = viewModel::setAutoBackupOnSaveAndExit
                        )

                        if (settings.lastBackupAt > 0L) {
                            Text(
                                text = "Last backup: ${DateUtils.formatNoteDate(settings.lastBackupAt)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        AnimatedVisibility(visible = uiState.backupMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = uiState.backupMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = viewModel::clearBackupMessage) {
                                        Text("OK")
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (settings.backupFolderUri.isNullOrBlank()) {
                                        folderPickerLauncher.launch(null)
                                    } else {
                                        viewModel.backupNow()
                                    }
                                },
                                enabled = !uiState.isBackupBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Backup,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (settings.backupFolderUri == null) "Choose & Backup" else "Backup Now"
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    if (!settings.backupFolderUri.isNullOrBlank()) {
                                        viewModel.restoreFromChosenFolder()
                                    } else {
                                        restoreFileLauncher.launch(arrayOf("application/json", "*/*"))
                                    }
                                },
                                enabled = !uiState.isBackupBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("restore_backup_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Restore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore")
                            }
                        }

                        if (!settings.backupFolderUri.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    restoreFileLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Or pick a different backup file…")
                            }
                        }
                    }
                }

                // Folder 2: Appearance
                item(key = SettingFolder.APPEARANCE.key) {
                    SettingFolderCard(
                        title = "Appearance",
                        subtitle = "Theme: ${settings.themeMode.label} • Paper Tints: ${if (settings.showPaperTints) "On" else "Off"}",
                        expanded = SettingFolder.APPEARANCE.key in settings.expandedFolders,
                        onToggle = { viewModel.toggleFolder(SettingFolder.APPEARANCE.key) },
                        testTag = "folder_appearance"
                    ) {
                        SettingChipGroup(
                            label = "Theme Mode",
                            options = ThemeMode.entries,
                            selectedOption = settings.themeMode,
                            optionLabel = { it.label },
                            onSelect = viewModel::setThemeMode
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingToggleRow(
                            title = "Paper Card Tints",
                            subtitle = "Subtle warm paper accents on note cards and editor",
                            checked = settings.showPaperTints,
                            onCheckedChange = viewModel::setShowPaperTints
                        )

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingToggleRow(
                                title = "Material You Dynamic Color",
                                subtitle = "Adapt app colors to your device wallpaper",
                                checked = settings.dynamicColor,
                                onCheckedChange = viewModel::setDynamicColor
                            )
                        }
                    }
                }

                // Folder 3: Layout & Sorting
                item(key = SettingFolder.LAYOUT_SORTING.key) {
                    SettingFolderCard(
                        title = "Layout & Sorting",
                        subtitle = "${settings.viewMode.label} view • ${settings.sortOrder.label}",
                        expanded = SettingFolder.LAYOUT_SORTING.key in settings.expandedFolders,
                        onToggle = { viewModel.toggleFolder(SettingFolder.LAYOUT_SORTING.key) },
                        testTag = "folder_layout_sorting"
                    ) {
                        SettingChipGroup(
                            label = "Notes View Mode",
                            options = ViewMode.entries,
                            selectedOption = settings.viewMode,
                            optionLabel = { it.label },
                            onSelect = viewModel::setViewMode
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingChipGroup(
                            label = "Sort Notes By",
                            options = SortOrder.entries,
                            selectedOption = settings.sortOrder,
                            optionLabel = { it.label },
                            onSelect = viewModel::setSortOrder
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingToggleRow(
                            title = "Tick List Previews",
                            subtitle = "Show interactive checkboxes on home screen cards",
                            checked = settings.showChecklistPreview,
                            onCheckedChange = viewModel::setShowChecklistPreview
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingToggleRow(
                            title = "Show Note Labels",
                            subtitle = "Display colored tag pills on note cards",
                            checked = settings.showTagsOnCards,
                            onCheckedChange = viewModel::setShowTagsOnCards
                        )
                    }
                }

                // Folder 4: Editor & Saving
                item(key = SettingFolder.EDITOR_SAVING.key) {
                    SettingFolderCard(
                        title = "Editor & Saving",
                        subtitle = "Heading: ${settings.headingSize.label} • Auto-save: ${if (settings.autoSaveOnExit) "On" else "Off"}",
                        expanded = SettingFolder.EDITOR_SAVING.key in settings.expandedFolders,
                        onToggle = { viewModel.toggleFolder(SettingFolder.EDITOR_SAVING.key) },
                        testTag = "folder_editor_saving"
                    ) {
                        SettingChipGroup(
                            label = "Heading Size",
                            options = HeadingSize.entries,
                            selectedOption = settings.headingSize,
                            optionLabel = { it.label },
                            onSelect = viewModel::setHeadingSize
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingToggleRow(
                            title = "Auto-Save Before Leaving & Exit",
                            subtitle = "Save note edits, menus, and changes automatically when leaving",
                            checked = settings.autoSaveOnExit,
                            onCheckedChange = viewModel::setAutoSaveOnExit
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingToggleRow(
                            title = "Strike Through Completed Ticks",
                            subtitle = "Cross out finished checklist items",
                            checked = settings.strikeThroughCompleted,
                            onCheckedChange = viewModel::setStrikeThroughCompleted
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingToggleRow(
                            title = "Confirm Before Deleting",
                            subtitle = "Ask for confirmation before removing a note",
                            checked = settings.confirmBeforeDelete,
                            onCheckedChange = viewModel::setConfirmBeforeDelete
                        )
                    }
                }

                // Folder 5: Privacy & About
                item(key = SettingFolder.ABOUT_PRIVACY.key) {
                    SettingFolderCard(
                        title = "Privacy & About",
                        subtitle = "${stringResource(R.string.app_name)} • By ${stringResource(R.string.developer_name)}",
                        expanded = SettingFolder.ABOUT_PRIVACY.key in settings.expandedFolders,
                        onToggle = { viewModel.toggleFolder(SettingFolder.ABOUT_PRIVACY.key) },
                        testTag = "folder_about_privacy"
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.offline_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        AboutRow(label = "App Name", value = stringResource(R.string.app_name))
                        AboutRow(label = "App Label", value = stringResource(R.string.launcher_label))
                        AboutRow(label = "Developer", value = stringResource(R.string.developer_name))
                        AboutRow(
                            label = "Local Storage",
                            value = "${uiState.textNotesCount} notes, ${uiState.checklistNotesCount} lists, ${uiState.tagsCount} labels"
                        )
                        AboutRow(label = "Version", value = "1.0 (SDK 29–36)")
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingFolderCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "folderChevron"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (expanded) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Filled.FolderOpen
                            } else {
                                Icons.Outlined.Folder
                            },
                            contentDescription = null,
                            tint = if (expanded) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse folder" else "Expand folder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(rotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingChipGroup(
    label: String,
    options: List<T>,
    selectedOption: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val selected = option == selectedOption
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(option) },
                    label = {
                        Text(
                            text = optionLabel(option),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
