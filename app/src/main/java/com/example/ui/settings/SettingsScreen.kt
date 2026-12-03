package com.example.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.backup.NoteBackupManager
import com.example.data.preferences.AVAILABLE_GRID_COLUMNS
import com.example.data.preferences.AVAILABLE_GRID_ROWS
import com.example.data.preferences.DEFAULT_GRID_COLUMNS
import com.example.data.preferences.DEFAULT_GRID_ROWS
import com.example.data.preferences.SettingFolder
import com.example.ui.components.MaterialAppBackground
import com.example.ui.theme.NewsreaderFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings
    val materialUiEnabled = settings.materialDesignUiEnabled
    val context = LocalContext.current

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onBackupFolderSelected(context, uri)
        }
    }

    MaterialAppBackground(enabled = materialUiEnabled) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = if (materialUiEnabled) {
                            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    navigationIcon = {
                        if (materialUiEnabled) {
                            FilledTonalIconButton(
                                onClick = onNavigateBack,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_cd)
                                )
                            }
                        } else {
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
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
            ) {
                val minBodyHeight = maxHeight
                val scrollState = rememberScrollState()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .heightIn(min = minBodyHeight)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Folder 1: Material Design UI & Theming
                        val materialSummary = when {
                            settings.materialDesignUiEnabled && settings.materialDesignThemeEnabled ->
                                "Material 3 UI & Theming active"
                            settings.materialDesignUiEnabled ->
                                "Material 3 UI only"
                            settings.materialDesignThemeEnabled ->
                                "Material 3 Theming only"
                            else ->
                                "Classic Linen & Ink"
                        }

                        SettingFolderCard(
                            title = "Material Design",
                            subtitle = materialSummary,
                            expanded = SettingFolder.MATERIAL_DESIGN.key in settings.expandedFolders,
                            onToggle = { viewModel.toggleFolder(SettingFolder.MATERIAL_DESIGN.key) },
                            materialUiEnabled = materialUiEnabled,
                            collapsedIcon = if (materialUiEnabled) {
                                Icons.Filled.AutoAwesome
                            } else {
                                Icons.Outlined.Palette
                            },
                            expandedIcon = Icons.Filled.AutoAwesome,
                            testTag = "folder_material_design"
                        ) {
                            MaterialToggleRow(
                                icon = if (materialUiEnabled) {
                                    Icons.Filled.Widgets
                                } else {
                                    Icons.Outlined.Widgets
                                },
                                title = "Material Design UI",
                                subtitle = "Material 3 icons, layout, folders & layered background",
                                checked = settings.materialDesignUiEnabled,
                                onCheckedChange = viewModel::setMaterialDesignUiEnabled,
                                materialUiEnabled = materialUiEnabled,
                                testTag = "toggle_material_design_ui"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            MaterialToggleRow(
                                icon = if (settings.materialDesignThemeEnabled) {
                                    Icons.Filled.Palette
                                } else {
                                    Icons.Outlined.Palette
                                },
                                title = "Material Design Theming",
                                subtitle = "Material You dynamic colors & M3 tonal palette",
                                checked = settings.materialDesignThemeEnabled,
                                onCheckedChange = viewModel::setMaterialDesignThemeEnabled,
                                materialUiEnabled = materialUiEnabled,
                                testTag = "toggle_material_design_theme"
                            )
                        }

                        // Folder 2: Grid View Layout
                        SettingFolderCard(
                            title = "Grid View",
                            subtitle = "${settings.gridColumns} columns × ${settings.gridRows} rows",
                            expanded = SettingFolder.GRID_VIEW.key in settings.expandedFolders,
                            onToggle = { viewModel.toggleFolder(SettingFolder.GRID_VIEW.key) },
                            materialUiEnabled = materialUiEnabled,
                            collapsedIcon = if (materialUiEnabled) Icons.Filled.GridView else Icons.Outlined.Folder,
                            expandedIcon = if (materialUiEnabled) Icons.Filled.GridView else Icons.Filled.FolderOpen,
                            testTag = "folder_grid_view"
                        ) {
                            NumberCountSelectorRow(
                                title = "Columns",
                                subtitle = "Notes columns across grid view (default $DEFAULT_GRID_COLUMNS)",
                                options = AVAILABLE_GRID_COLUMNS,
                                selected = settings.gridColumns,
                                onSelect = viewModel::setGridColumns,
                                materialUiEnabled = materialUiEnabled,
                                tagPrefix = "grid_columns"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            NumberCountSelectorRow(
                                title = "Rows",
                                subtitle = "Notes rows shown in grid view (default $DEFAULT_GRID_ROWS)",
                                options = AVAILABLE_GRID_ROWS,
                                selected = settings.gridRows,
                                onSelect = viewModel::setGridRows,
                                materialUiEnabled = materialUiEnabled,
                                tagPrefix = "grid_rows"
                            )
                        }

                        // Folder 3: Select Storage (where text files are saved & auto-scanned at startup)
                        val isCustomFolder = !settings.backupFolderUri.isNullOrBlank()
                        val activeLocation = settings.backupFolderName
                            .ifBlank { NoteBackupManager.DOWNLOADS_DISPLAY_PATH }

                        SettingFolderCard(
                            title = "Select Storage",
                            subtitle = "Text files: $activeLocation",
                            expanded = SettingFolder.BACKUP_STORAGE.key in settings.expandedFolders,
                            onToggle = { viewModel.toggleFolder(SettingFolder.BACKUP_STORAGE.key) },
                            materialUiEnabled = materialUiEnabled,
                            collapsedIcon = if (materialUiEnabled) Icons.Filled.Folder else Icons.Outlined.Folder,
                            expandedIcon = Icons.Filled.FolderOpen,
                            testTag = "folder_storage"
                        ) {
                            Surface(
                                shape = RoundedCornerShape(if (materialUiEnabled) 16.dp else 14.dp),
                                color = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Text Files Folder (Auto-scanned at startup)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = activeLocation,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("storage_active_location")
                                    )
                                    Text(
                                        text = if (isCustomFolder) {
                                            "Previous notes in this folder auto-load on launch and changes save as .txt files."
                                        } else {
                                            "Default: Son Note folder inside Download (auto-scanned on launch)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (materialUiEnabled) {
                                FilledTonalButton(
                                    enabled = !uiState.isBackupBusy,
                                    onClick = { folderPickerLauncher.launch(null) },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("select_storage_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CreateNewFolder,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Choose Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Button(
                                    enabled = !uiState.isBackupBusy,
                                    onClick = { folderPickerLauncher.launch(null) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("select_storage_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CreateNewFolder,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Choose Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            if (isCustomFolder) {
                                OutlinedButton(
                                    enabled = !uiState.isBackupBusy,
                                    onClick = viewModel::clearBackupFolder,
                                    shape = RoundedCornerShape(if (materialUiEnabled) 16.dp else 14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("reset_storage_folder_button")
                                ) {
                                    Icon(
                                        imageVector = if (materialUiEnabled) {
                                            Icons.Filled.Restore
                                        } else {
                                            Icons.Outlined.Restore
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Use ${NoteBackupManager.DOWNLOADS_DISPLAY_PATH}")
                                }
                            }

                            uiState.backupMessage?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (materialUiEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("storage_status_message")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        SettingsAppFooter(materialUiEnabled = materialUiEnabled)
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    materialUiEnabled: Boolean,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (checked) {
                if (materialUiEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) {
                        if (materialUiEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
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
            onCheckedChange = onCheckedChange,
            thumbContent = {
                Icon(
                    imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                    contentDescription = if (checked) "Enabled" else "Disabled",
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            },
            colors = if (materialUiEnabled) {
                SwitchDefaults.colors()
            } else {
                SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.secondary,
                    checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                    checkedIconColor = MaterialTheme.colorScheme.secondary
                )
            },
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsAppFooter(materialUiEnabled: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp)
            .testTag("settings_footer"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (materialUiEnabled) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surface
            },
            shadowElevation = if (materialUiEnabled) 6.dp else 4.dp,
            border = BorderStroke(
                width = 1.5.dp,
                color = if (materialUiEnabled) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .size(64.dp)
                .testTag("settings_footer_icon")
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_art),
                contentDescription = stringResource(R.string.splash_logo_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.app_name),
            fontFamily = NewsreaderFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("settings_footer_app_name")
        )

        Text(
            text = stringResource(R.string.developer_name),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (materialUiEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.secondary
            },
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("settings_footer_developer")
        )

        Text(
            text = stringResource(R.string.app_version_format, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("settings_footer_version")
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NumberCountSelectorRow(
    title: String,
    subtitle: String,
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    materialUiEnabled: Boolean,
    tagPrefix: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column {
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
        if (materialUiEnabled) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                options.forEachIndexed { index, count ->
                    val isSelected = selected == count
                    SegmentedButton(
                        selected = isSelected,
                        onClick = { onSelect(count) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = options.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_option_$count"),
                        label = {
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { count ->
                    val isSelected = selected == count
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(count) }
                            .testTag("${tagPrefix}_option_$count")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSecondary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingFolderCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    materialUiEnabled: Boolean,
    collapsedIcon: ImageVector,
    expandedIcon: ImageVector,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "folderChevron"
    )

    val containerShape = RoundedCornerShape(if (materialUiEnabled) 24.dp else 20.dp)
    val folderHeaderContent: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(containerShape)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(if (materialUiEnabled) 14.dp else 12.dp),
                    color = if (expanded) {
                        if (materialUiEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    } else {
                        if (materialUiEnabled) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (expanded) expandedIcon else collapsedIcon,
                            contentDescription = null,
                            tint = if (expanded) {
                                if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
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

    if (materialUiEnabled) {
        ElevatedCard(
            shape = containerShape,
            colors = CardDefaults.elevatedCardColors(
                containerColor = if (expanded) {
                    MaterialTheme.colorScheme.surfaceContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            ),
            elevation = CardDefaults.elevatedCardElevation(
                defaultElevation = if (expanded) 3.dp else 1.dp
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            folderHeaderContent()
        }
    } else {
        Surface(
            shape = containerShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            folderHeaderContent()
        }
    }
}
