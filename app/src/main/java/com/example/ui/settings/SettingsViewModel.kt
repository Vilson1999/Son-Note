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
import com.example.data.local.NoteType
import com.example.data.preferences.AppSettings
import com.example.data.preferences.HeadingSize
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ViewMode
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val textNotesCount: Int = 0,
    val checklistNotesCount: Int = 0,
    val tagsCount: Int = 0,
    val isBackupBusy: Boolean = false,
    val backupMessage: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    notesRepository: NotesRepository,
    private val backupManager: NoteBackupManager
) : ViewModel() {

    private val isBackupBusy = MutableStateFlow(false)
    private val backupMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        notesRepository.allNotesFlow,
        notesRepository.allTagsFlow,
        isBackupBusy,
        backupMessage
    ) { settings, notes, tags, busy, message ->
        SettingsUiState(
            settings = settings,
            textNotesCount = notes.count { it.note.type == NoteType.TEXT },
            checklistNotesCount = notes.count { it.note.type == NoteType.CHECKLIST },
            tagsCount = tags.size,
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

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setShowPaperTints(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowPaperTints(enabled) }
    }

    fun setShowTagsOnCards(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowTagsOnCards(enabled) }
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch { settingsRepository.setViewMode(mode) }
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch { settingsRepository.setSortOrder(order) }
    }

    fun setShowChecklistPreview(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowChecklistPreview(enabled) }
    }

    fun setHeadingSize(size: HeadingSize) {
        viewModelScope.launch { settingsRepository.setHeadingSize(size) }
    }

    fun setAutoSaveOnExit(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSaveOnExit(enabled) }
    }

    fun setConfirmBeforeDelete(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setConfirmBeforeDelete(enabled) }
    }

    fun setStrikeThroughCompleted(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setStrikeThroughCompleted(enabled) }
    }

    fun setAutoBackupOnSaveAndExit(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoBackupOnSaveAndExit(enabled) }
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

            when (val result = backupManager.backupToTreeUri(uriStr)) {
                is BackupResult.Success -> {
                    backupMessage.value =
                        "Location set to \"$displayName\" • Backed up ${result.noteCount} notes"
                }
                is BackupResult.Error -> {
                    backupMessage.value =
                        "Location set to \"$displayName\" (${result.message})"
                }
            }
            isBackupBusy.value = false
        }
    }

    fun clearBackupFolder() {
        viewModelScope.launch {
            settingsRepository.setBackupLocation(null, "")
            backupMessage.value = "Using default folder: ${NoteBackupManager.DOWNLOADS_DISPLAY_PATH}"
        }
    }

    fun backupNow() {
        val currentUri = uiState.value.settings.backupFolderUri
        viewModelScope.launch {
            isBackupBusy.value = true
            val result = if (currentUri.isNullOrBlank()) {
                backupManager.backupToDownloadsSonNoteFolder()
            } else {
                backupManager.backupToTreeUri(currentUri)
            }
            when (result) {
                is BackupResult.Success -> {
                    val targetName = uiState.value.settings.backupFolderName
                        .ifBlank { NoteBackupManager.DOWNLOADS_DISPLAY_PATH }
                    backupMessage.value =
                        "Saved ${result.noteCount} notes & ${result.tagCount} labels to $targetName"
                }
                is BackupResult.Error -> {
                    backupMessage.value = result.message
                }
            }
            isBackupBusy.value = false
        }
    }

    fun restoreFromChosenFolder() {
        val currentUri = uiState.value.settings.backupFolderUri
        viewModelScope.launch {
            isBackupBusy.value = true
            val result = if (currentUri.isNullOrBlank()) {
                backupManager.restoreFromDownloadsSonNoteFolder()
            } else {
                backupManager.restoreFromChosenFolder(currentUri)
            }
            when (result) {
                is RestoreResult.Success -> {
                    backupMessage.value = if (result.restoredNotes == 0 && result.restoredTags == 0) {
                        "All backup notes are already up to date"
                    } else {
                        "Restored ${result.restoredNotes} notes & ${result.restoredTags} labels"
                    }
                }
                is RestoreResult.Error -> {
                    backupMessage.value = result.message
                }
            }
            isBackupBusy.value = false
        }
    }

    fun restoreFromDocumentUri(uri: Uri) {
        viewModelScope.launch {
            isBackupBusy.value = true
            when (val result = backupManager.restoreFromDocumentUri(uri)) {
                is RestoreResult.Success -> {
                    backupMessage.value = if (result.restoredNotes == 0 && result.restoredTags == 0) {
                        "All backup notes are already up to date"
                    } else {
                        "Restored ${result.restoredNotes} notes & ${result.restoredTags} labels"
                    }
                }
                is RestoreResult.Error -> {
                    backupMessage.value = result.message
                }
            }
            isBackupBusy.value = false
        }
    }

    fun clearBackupMessage() {
        backupMessage.value = null
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val notesRepository: NotesRepository,
        private val backupManager: NoteBackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsRepository, notesRepository, backupManager) as T
        }
    }
}
