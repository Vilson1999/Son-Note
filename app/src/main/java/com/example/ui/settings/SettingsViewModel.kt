package com.example.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.NoteBackupManager
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isBackupBusy: Boolean = false
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val backupManager: NoteBackupManager
) : ViewModel() {

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isBackupBusy = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsState,
        isBackupBusy
    ) { settings, busy ->
        SettingsUiState(
            settings = settings,
            isBackupBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(settings = settingsRepository.settingsState.value)
    )

    fun setMaterialDesignUiEnabled(enabled: Boolean) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.setMaterialDesignUiEnabled(enabled)
            }
        }
        backupManager.trackPendingSave(job)
    }

    fun setMaterialDesignThemeEnabled(enabled: Boolean) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.setMaterialDesignThemeEnabled(enabled)
            }
        }
        backupManager.trackPendingSave(job)
    }

    fun setGridRows(rows: Int) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.setGridRows(rows)
            }
        }
        backupManager.trackPendingSave(job)
    }

    fun setGridColumns(columns: Int) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.setGridColumns(columns)
            }
        }
        backupManager.trackPendingSave(job)
    }

    fun onBackupFolderSelected(context: Context, uri: Uri) {
        isBackupBusy.value = true
        val job = persistScope.launch {
            try {
                withContext(NonCancellable) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }.onFailure {
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                    }
                    val uriStr = uri.toString()
                    val displayName = backupManager.resolveTreeDisplayName(uri)
                    val formattedPath = NoteBackupManager.formatStorageLocationPath(uriStr, displayName)
                    settingsRepository.setBackupLocation(uriStr, formattedPath)
                    backupManager.scanAndImportFromTreeUri(uriStr)
                    backupManager.backupToTreeUri(uriStr)
                }
            } finally {
                isBackupBusy.value = false
            }
        }
        backupManager.trackPendingSave(job)
    }

    fun clearBackupFolder() {
        isBackupBusy.value = true
        val job = persistScope.launch {
            try {
                withContext(NonCancellable) {
                    settingsRepository.setBackupLocation(null, "")
                    backupManager.backupToDownloadsSonNoteFolder()
                }
            } finally {
                isBackupBusy.value = false
            }
        }
        backupManager.trackPendingSave(job)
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
