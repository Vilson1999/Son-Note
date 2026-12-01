package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "folio_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SHOW_TAGS_ON_CARDS = booleanPreferencesKey("show_tags_on_cards")
        val SHOW_CHECKLIST_PREVIEW = booleanPreferencesKey("show_checklist_preview")
        val HEADING_SIZE = stringPreferencesKey("heading_size")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val AUTO_SAVE_ON_EXIT = booleanPreferencesKey("auto_save_on_exit")
        val CONFIRM_BEFORE_DELETE = booleanPreferencesKey("confirm_before_delete")
        val STRIKE_THROUGH_COMPLETED = booleanPreferencesKey("strike_through_completed")
        val BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_uri")
        val BACKUP_FOLDER_NAME = stringPreferencesKey("backup_folder_name")
        val AUTO_BACKUP_ON_SAVE_EXIT = booleanPreferencesKey("auto_backup_on_save_exit")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val EXPANDED_FOLDERS = stringSetPreferencesKey("expanded_folders")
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
            showTagsOnCards = prefs[Keys.SHOW_TAGS_ON_CARDS] ?: true,
            showChecklistPreview = prefs[Keys.SHOW_CHECKLIST_PREVIEW] ?: true,
            headingSize = prefs[Keys.HEADING_SIZE]?.let {
                runCatching { HeadingSize.valueOf(it) }.getOrNull()
            } ?: HeadingSize.EXTRA_LARGE,
            gridRows = (prefs[Keys.GRID_ROWS] ?: DEFAULT_GRID_ROWS).coerceIn(1, 5),
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: DEFAULT_GRID_COLUMNS).coerceIn(1, 4),
            autoSaveOnExit = prefs[Keys.AUTO_SAVE_ON_EXIT] ?: true,
            confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
            strikeThroughCompleted = prefs[Keys.STRIKE_THROUGH_COMPLETED] ?: true,
            backupFolderUri = prefs[Keys.BACKUP_FOLDER_URI],
            backupFolderName = prefs[Keys.BACKUP_FOLDER_NAME] ?: "",
            autoBackupOnSaveAndExit = prefs[Keys.AUTO_BACKUP_ON_SAVE_EXIT] ?: true,
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            expandedFolders = prefs[Keys.EXPANDED_FOLDERS] ?: setOf(
                SettingFolder.GRID_VIEW.key,
                SettingFolder.BACKUP_STORAGE.key
            )
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setViewMode(mode: ViewMode) {
        context.settingsDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun toggleViewMode(current: ViewMode) {
        val next = if (current == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
        setViewMode(next)
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.settingsDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setGridRows(rows: Int) {
        context.settingsDataStore.edit { it[Keys.GRID_ROWS] = rows.coerceIn(1, 5) }
    }

    suspend fun setGridColumns(columns: Int) {
        context.settingsDataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(1, 4) }
    }

    suspend fun setBackupLocation(uri: String?, displayName: String) {
        context.settingsDataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(Keys.BACKUP_FOLDER_URI)
                prefs.remove(Keys.BACKUP_FOLDER_NAME)
            } else {
                prefs[Keys.BACKUP_FOLDER_URI] = uri
                prefs[Keys.BACKUP_FOLDER_NAME] = displayName
            }
        }
    }

    suspend fun setLastBackupAt(timestamp: Long) {
        context.settingsDataStore.edit { it[Keys.LAST_BACKUP_AT] = timestamp }
    }

    suspend fun toggleSettingFolder(folderKey: String) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.EXPANDED_FOLDERS] ?: setOf(
                SettingFolder.GRID_VIEW.key,
                SettingFolder.BACKUP_STORAGE.key
            )
            val updated = if (folderKey in current) {
                current - folderKey
            } else {
                current + folderKey
            }
            prefs[Keys.EXPANDED_FOLDERS] = updated
        }
    }
}
