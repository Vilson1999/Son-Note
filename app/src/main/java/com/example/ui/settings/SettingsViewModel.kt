package com.example.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupResult
import com.example.data.backup.NoteBackupManager
import com.example.data.backup.RestoreResult
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isBackupBusy: Boolean = false,
    val backupMessage: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val backupManager: NoteBackupManager
) : ViewModel() {

    private val isBackupBusy = MutableStateFlow(false)
    private val backupMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        isBackupBusy,
        backupMessage
    ) { settings, busy, message ->
        SettingsUiState(
            settings = settings,
            isBackupBusy = busy,
            backupMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun toggleFolder(folderKey: String) {
        viewModelScope.launch { settingsRepository.toggleSettingFolder(folderKey) }
    }

    fun setMaterialDesignUiEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMaterialDesignUiEnabled(enabled) }
    }

    fun setMaterialDesignThemeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMaterialDesignThemeEnabled(enabled) }
    }

    fun setGridRows(rows: Int) {
        viewModelScope.launch { settingsRepository.setGridRows(rows) }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { settingsRepository.setGridColumns(columns) }
    }

    fun onBackupFolderSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            isBackupBusy.value = true
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            val displayName = backupManager.resolveTreeDisplayName(uri)
            val uriStr = uri.toString()
            settingsRepository.setBackupLocation(uriStr, displayName)

            val importResult = backupManager.scanAndImportFromTreeUri(uriStr)
            val importedCount = (importResult as? RestoreResult.Success)?.restoredNotes ?: 0

            when (val result = backupManager.backupToTreeUri(uriStr)) {
                is BackupResult.Success -> {
                    backupMessage.value = if (importedCount > 0) {
                        "Storage set to \"$displayName\" • Loaded $importedCount & saved ${result.noteCount} text files"
                    } else {
                        "Storage set to \"$displayName\" • Saved ${result.noteCount} text files"
                    }
                }
                is BackupResult.Error -> {
                    backupMessage.value =
                        "Storage set to \"$displayName\" (${result.message})"
                }
            }
            isBackupBusy.value = false
        }
    }

    fun clearBackupFolder() {
        viewModelScope.launch {
            isBackupBusy.value = true
            settingsRepository.setBackupLocation(null, "")
            when (val result = backupManager.backupToDownloadsSonNoteFolder()) {
                is BackupResult.Success -> {
                    backupMessage.value =
                        "Storage set to ${NoteBackupManager.DOWNLOADS_DISPLAY_PATH} • Saved ${result.noteCount} text files"
                }
                is BackupResult.Error -> {
                    backupMessage.value =
                        "Storage set to ${NoteBackupManager.DOWNLOADS_DISPLAY_PATH}"
                }
            }
            isBackupBusy.value = false
        }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val backupManager: NoteBackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsRepository, backupManager) as T
        }
    }
}
