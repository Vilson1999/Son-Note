package com.example.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import com.example.ui.components.MaterialAppBackground
import com.example.ui.components.WaterDropIconBadge
import com.example.ui.components.WaterDropIconButton
import com.example.ui.components.waterDropIconRim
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
    val waterDropUiEnabled = settings.waterDropUiEnabled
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
                        if (waterDropUiEnabled) {
                            WaterDropIconButton(
                                onClick = onNavigateBack,
                                waterDropEnabled = true,
                                containerColor = if (materialUiEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_cd)
                                )
                            }
                        } else if (materialUiEnabled) {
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
                        // Direct Settings Card 1: Appearance toggles
                        SettingsSectionCard(
                            title = "Appearance",
                            materialUiEnabled = materialUiEnabled,
                            testTag = "section_appearance"
                        ) {
                            MaterialToggleRow(
                                icon = if (materialUiEnabled) {
                                    Icons.Filled.Widgets
                                } else {
                                    Icons.Outlined.Widgets
                                },
                                title = "Material Design UI",
                                checked = settings.materialDesignUiEnabled,
                                onCheckedChange = viewModel::setMaterialDesignUiEnabled,
                                materialUiEnabled = materialUiEnabled,
                                waterDropUiEnabled = waterDropUiEnabled,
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
                                checked = settings.materialDesignThemeEnabled,
                                onCheckedChange = viewModel::setMaterialDesignThemeEnabled,
                                materialUiEnabled = materialUiEnabled,
                                waterDropUiEnabled = waterDropUiEnabled,
                                testTag = "toggle_material_design_theme"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            MaterialToggleRow(
                                icon = if (waterDropUiEnabled) {
                                    Icons.Filled.WaterDrop
                                } else {
                                    Icons.Outlined.WaterDrop
                                },
                                title = "Water Drop UI",
                                checked = waterDropUiEnabled,
                                onCheckedChange = viewModel::setWaterDropUiEnabled,
                                materialUiEnabled = materialUiEnabled,
                                waterDropUiEnabled = waterDropUiEnabled,
                                testTag = "toggle_water_drop_ui"
                            )
                        }

                        // Direct Settings Card 2: Grid Layout (Columns above Rows)
                        SettingsSectionCard(
                            title = "Grid View",
                            materialUiEnabled = materialUiEnabled,
                            testTag = "section_grid_view"
                        ) {
                            NumberCountSelectorRow(
                                title = "Columns",
                                options = AVAILABLE_GRID_COLUMNS,
                                selected = settings.gridColumns,
                                onSelect = viewModel::setGridColumns,
                                materialUiEnabled = materialUiEnabled,
                                tagPrefix = "grid_columns"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            NumberCountSelectorRow(
                                title = "Rows",
                                options = AVAILABLE_GRID_ROWS,
                                selected = settings.gridRows,
                                onSelect = viewModel::setGridRows,
                                materialUiEnabled = materialUiEnabled,
                                tagPrefix = "grid_rows"
                            )
                        }

                        // Direct Settings Card 3: Select Location (flat slash-separated path)
                        val isCustomFolder = !settings.backupFolderUri.isNullOrBlank()
                        val formattedLocationPath = remember(
                            settings.backupFolderUri,
                            settings.backupFolderName
                        ) {
                            NoteBackupManager.formatStorageLocationPath(
                                treeUriString = settings.backupFolderUri,
                                displayName = settings.backupFolderName
                            )
                        }

                        SettingsSectionCard(
                            title = "Select Location",
                            materialUiEnabled = materialUiEnabled,
                            testTag = "section_storage"
                        ) {
                            StorageLocationRow(
                                pathText = formattedLocationPath,
                                materialUiEnabled = materialUiEnabled,
                                waterDropUiEnabled = waterDropUiEnabled,
                                isSyncing = uiState.isSyncing,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (materialUiEnabled) {
                                FilledTonalButton(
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
                                    Text(NoteBackupManager.DOWNLOADS_DISPLAY_PATH)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        SettingsAppFooter(
                            materialUiEnabled = materialUiEnabled,
                            waterDropUiEnabled = waterDropUiEnabled
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageLocationRow(
    pathText: String,
    materialUiEnabled: Boolean,
    waterDropUiEnabled: Boolean,
    isSyncing: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(if (materialUiEnabled) 16.dp else 14.dp),
        color = if (materialUiEnabled) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (waterDropUiEnabled) {
                WaterDropIconBadge(
                    waterDropEnabled = true,
                    shape = CircleShape,
                    containerColor = if (materialUiEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (materialUiEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = if (materialUiEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = pathText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("storage_active_location")
            )
            if (isSyncing) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    materialUiEnabled: Boolean,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val containerShape = RoundedCornerShape(if (materialUiEnabled) 24.dp else 20.dp)
    val cardContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }

    if (materialUiEnabled) {
        ElevatedCard(
            shape = containerShape,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            cardContent()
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
            cardContent()
        }
    }
}

@Composable
private fun MaterialToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    materialUiEnabled: Boolean,
    waterDropUiEnabled: Boolean,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val badgeBg = if (checked) {
            if (materialUiEnabled) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
        val badgeFg = if (checked) {
            if (materialUiEnabled) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }

        if (waterDropUiEnabled) {
            WaterDropIconBadge(
                waterDropEnabled = true,
                shape = CircleShape,
                containerColor = badgeBg,
                contentColor = badgeFg,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = badgeBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )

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
private fun SettingsAppFooter(
    materialUiEnabled: Boolean,
    waterDropUiEnabled: Boolean
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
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
            shadowElevation = if (waterDropUiEnabled) 10.dp else if (materialUiEnabled) 6.dp else 4.dp,
            border = if (waterDropUiEnabled) {
                null
            } else {
                BorderStroke(
                    width = 1.5.dp,
                    color = if (materialUiEnabled) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            },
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
                    .waterDropIconRim(
                        enabled = waterDropUiEnabled,
                        shape = CircleShape,
                        isDark = isDark,
                        borderWidth = 1.5.dp
                    )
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
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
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

