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
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isSyncing: Boolean = false
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val backupManager: NoteBackupManager
) : ViewModel() {

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeSyncCount = MutableStateFlow(0)
    private var folderSyncJob: Job? = null

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsState,
        activeSyncCount
    ) { settings, syncCount ->
        SettingsUiState(
            settings = settings,
            isSyncing = syncCount > 0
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

    fun setWaterDropUiEnabled(enabled: Boolean) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.setWaterDropUiEnabled(enabled)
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
        folderSyncJob?.cancel()
        val uriStr = uri.toString()
        val immediatePath = NoteBackupManager.formatStorageLocationPath(uriStr, "")

        val job = persistScope.launch {
            activeSyncCount.update { it + 1 }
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

                    settingsRepository.setBackupLocation(uriStr, immediatePath)

                    val displayName = withTimeoutOrNull(1_500L) {
                        backupManager.resolveTreeDisplayName(uri)
                    }.orEmpty()
                    val formattedPath = NoteBackupManager.formatStorageLocationPath(uriStr, displayName)
                    if (formattedPath != immediatePath) {
                        settingsRepository.setBackupLocation(uriStr, formattedPath)
                    }

                    withTimeoutOrNull(15_000L) {
                        backupManager.scanAndImportFromTreeUri(uriStr)
                        backupManager.backupToTreeUri(uriStr)
                    }
                }
            } finally {
                activeSyncCount.update { (it - 1).coerceAtLeast(0) }
            }
        }
        folderSyncJob = job
        backupManager.trackPendingSave(job)
    }

    fun clearBackupFolder() {
        folderSyncJob?.cancel()
        val job = persistScope.launch {
            activeSyncCount.update { it + 1 }
            try {
                withContext(NonCancellable) {
                    settingsRepository.setBackupLocation(null, "")
                    withTimeoutOrNull(15_000L) {
                        backupManager.backupToDownloadsSonNoteFolder()
                    }
                }
            } finally {
                activeSyncCount.update { (it - 1).coerceAtLeast(0) }
            }
        }
        folderSyncJob = job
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
