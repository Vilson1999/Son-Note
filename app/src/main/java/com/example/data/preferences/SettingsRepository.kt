package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Collections

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "folio_settings"
)

class SettingsRepository(private val context: Context) {

    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val pendingWriteJobs = Collections.synchronizedSet(mutableSetOf<Job>())

    @Volatile
    var onSettingsChanged: (() -> Unit)? = null

    private object Keys {
        val HAS_USER_SETTINGS = booleanPreferencesKey("has_user_settings")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val MATERIAL_DESIGN_UI_ENABLED = booleanPreferencesKey("material_design_ui_enabled")
        val MATERIAL_DESIGN_THEME_ENABLED = booleanPreferencesKey("material_design_theme_enabled")
        val WATER_DROP_UI_ENABLED = booleanPreferencesKey("water_drop_ui_enabled")
        val BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_uri")
        val BACKUP_FOLDER_NAME = stringPreferencesKey("backup_folder_name")
        val MANAGED_BACKUP_TXT_FILES = stringSetPreferencesKey("managed_backup_txt_files")
        val DELETED_NOTE_TOMBSTONES = stringPreferencesKey("deleted_note_tombstones")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            viewMode = prefs[Keys.VIEW_MODE]?.let {
                runCatching { ViewMode.valueOf(it) }.getOrNull()
            } ?: ViewMode.LIST,
            sortOrder = prefs[Keys.SORT_ORDER]?.let {
                runCatching { SortOrder.valueOf(it) }.getOrNull()
            } ?: SortOrder.UPDATED_DESC,
            gridRows = (prefs[Keys.GRID_ROWS] ?: DEFAULT_GRID_ROWS).coerceIn(1, 5),
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: DEFAULT_GRID_COLUMNS).coerceIn(1, 4),
            materialDesignUiEnabled = prefs[Keys.MATERIAL_DESIGN_UI_ENABLED] ?: true,
            materialDesignThemeEnabled = prefs[Keys.MATERIAL_DESIGN_THEME_ENABLED] ?: true,
            waterDropUiEnabled = prefs[Keys.WATER_DROP_UI_ENABLED] ?: true,
            backupFolderUri = prefs[Keys.BACKUP_FOLDER_URI],
            backupFolderName = prefs[Keys.BACKUP_FOLDER_NAME] ?: ""
        )
    }

    val settingsState: StateFlow<AppSettings> = settingsFlow.stateIn(
        scope = writeScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    private suspend fun updateSettings(
        markUserModified: Boolean = true,
        transform: (MutablePreferences) -> Unit
    ) {
        val job = writeScope.launch {
            withContext(NonCancellable) {
                writeMutex.withLock {
                    context.settingsDataStore.edit { prefs ->
                        transform(prefs)
                        if (markUserModified) {
                            prefs[Keys.HAS_USER_SETTINGS] = true
                        }
                    }
                }
            }
        }
        pendingWriteJobs.add(job)
        job.invokeOnCompletion {
            pendingWriteJobs.remove(job)
        }
        job.join()
        onSettingsChanged?.invoke()
    }

    suspend fun awaitPendingWrites() {
        val snapshot = synchronized(pendingWriteJobs) { pendingWriteJobs.toList() }
        snapshot.forEach { job ->
            runCatching { job.join() }
        }
    }

    suspend fun hasUserConfiguredSettings(): Boolean {
        return runCatching {
            context.settingsDataStore.data.first()[Keys.HAS_USER_SETTINGS] == true
        }.getOrDefault(false)
    }

    suspend fun applyBackupSettingsIfUnconfigured(backupSettings: AppSettings) {
        if (hasUserConfiguredSettings()) return
        updateSettings(markUserModified = false) { prefs ->
            if (prefs[Keys.HAS_USER_SETTINGS] == true) return@updateSettings
            prefs[Keys.THEME_MODE] = backupSettings.themeMode.name
            prefs[Keys.VIEW_MODE] = backupSettings.viewMode.name
            prefs[Keys.SORT_ORDER] = backupSettings.sortOrder.name
            prefs[Keys.GRID_ROWS] = backupSettings.gridRows.coerceIn(1, 5)
            prefs[Keys.GRID_COLUMNS] = backupSettings.gridColumns.coerceIn(1, 4)
            prefs[Keys.MATERIAL_DESIGN_UI_ENABLED] = backupSettings.materialDesignUiEnabled
            prefs[Keys.MATERIAL_DESIGN_THEME_ENABLED] = backupSettings.materialDesignThemeEnabled
            prefs[Keys.WATER_DROP_UI_ENABLED] = backupSettings.waterDropUiEnabled
            prefs[Keys.HAS_USER_SETTINGS] = true
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        updateSettings { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setViewMode(mode: ViewMode) {
        updateSettings { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun toggleViewMode(current: ViewMode) {
        val next = if (current == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
        setViewMode(next)
    }

    suspend fun setSortOrder(order: SortOrder) {
        updateSettings { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setGridRows(rows: Int) {
        updateSettings { it[Keys.GRID_ROWS] = rows.coerceIn(1, 5) }
    }

    suspend fun setGridColumns(columns: Int) {
        updateSettings { it[Keys.GRID_COLUMNS] = columns.coerceIn(1, 4) }
    }

    suspend fun setBackupLocation(uri: String?, displayName: String) {
        updateSettings { prefs ->
            if (uri == null) {
                prefs.remove(Keys.BACKUP_FOLDER_URI)
                prefs.remove(Keys.BACKUP_FOLDER_NAME)
            } else {
                prefs[Keys.BACKUP_FOLDER_URI] = uri
                prefs[Keys.BACKUP_FOLDER_NAME] = displayName
            }
        }
    }

    suspend fun setMaterialDesignUiEnabled(enabled: Boolean) {
        updateSettings { it[Keys.MATERIAL_DESIGN_UI_ENABLED] = enabled }
    }

    suspend fun setMaterialDesignThemeEnabled(enabled: Boolean) {
        updateSettings { it[Keys.MATERIAL_DESIGN_THEME_ENABLED] = enabled }
    }

    suspend fun setWaterDropUiEnabled(enabled: Boolean) {
        updateSettings { it[Keys.WATER_DROP_UI_ENABLED] = enabled }
    }

    suspend fun getManagedBackupTxtFiles(): Set<String> {
        return runCatching {
            context.settingsDataStore.data.first()[Keys.MANAGED_BACKUP_TXT_FILES] ?: emptySet()
        }.getOrDefault(emptySet())
    }

    suspend fun setManagedBackupTxtFiles(fileNames: Set<String>) {
        writeInternalMetadata { prefs ->
            prefs[Keys.MANAGED_BACKUP_TXT_FILES] = fileNames
        }
    }

    suspend fun getDeletedNoteTombstonesJson(): String {
        return runCatching {
            context.settingsDataStore.data.first()[Keys.DELETED_NOTE_TOMBSTONES].orEmpty()
        }.getOrDefault("")
    }

    suspend fun setDeletedNoteTombstonesJson(json: String) {
        writeInternalMetadata { prefs ->
            prefs[Keys.DELETED_NOTE_TOMBSTONES] = json
        }
    }

    private suspend fun writeInternalMetadata(transform: (MutablePreferences) -> Unit) {
        val job = writeScope.launch {
            withContext(NonCancellable) {
                writeMutex.withLock {
                    context.settingsDataStore.edit { prefs ->
                        transform(prefs)
                    }
                }
            }
        }
        pendingWriteJobs.add(job)
        job.invokeOnCompletion {
            pendingWriteJobs.remove(job)
        }
        job.join()
    }
}
