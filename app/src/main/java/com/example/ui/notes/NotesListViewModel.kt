package com.example.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.NoteBackupManager
import com.example.data.backup.RestoreResult
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ViewMode
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface NotesListUiState {
    data object Loading : NotesListUiState
    data class Ready(
        val notes: List<NoteWithItems>,
        val totalNotesCount: Int,
        val settings: AppSettings,
        val selectedNoteIds: Set<Long> = emptySet(),
        val allTags: List<TagEntity> = emptyList(),
        val isRefreshing: Boolean = false
    ) : NotesListUiState {
        val isSelectionMode: Boolean
            get() = selectedNoteIds.isNotEmpty()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotesListViewModel(
    private val notesRepository: NotesRepository,
    private val settingsRepository: SettingsRepository,
    private val backupManager: NoteBackupManager? = null
) : ViewModel() {

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val selectedNoteIds = MutableStateFlow<Set<Long>>(emptySet())
    private val isRefreshing = MutableStateFlow(false)
    private val _refreshMessages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val refreshMessages: SharedFlow<String> = _refreshMessages.asSharedFlow()

    private val filteredNotesFlow = settingsRepository.settingsState
        .map { it.sortOrder }
        .distinctUntilChanged()
        .flatMapLatest { sortOrder ->
            notesRepository.observeFilteredNotes(sortOrder = sortOrder)
        }

    val uiState: StateFlow<NotesListUiState> = combine(
        filteredNotesFlow,
        notesRepository.allNotesFlow,
        settingsRepository.settingsState,
        selectedNoteIds,
        notesRepository.allTagsFlow,
        isRefreshing
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val filteredNotes = values[0] as List<NoteWithItems>
        @Suppress("UNCHECKED_CAST")
        val allNotes = values[1] as List<NoteWithItems>
        val settings = values[2] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val selectedIds = values[3] as Set<Long>
        @Suppress("UNCHECKED_CAST")
        val allTags = values[4] as List<TagEntity>
        val refreshing = values[5] as Boolean

        val validIds = filteredNotes.mapTo(HashSet()) { it.note.id }
        NotesListUiState.Ready(
            notes = filteredNotes,
            totalNotesCount = allNotes.size,
            settings = settings,
            selectedNoteIds = selectedIds.intersect(validIds),
            allTags = allTags,
            isRefreshing = refreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesListUiState.Loading
    )

    fun refreshNotes() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            val start = System.currentTimeMillis()
            val result = backupManager?.refreshFromStorage()
            val elapsed = System.currentTimeMillis() - start
            if (elapsed < 350L) {
                delay(350L - elapsed)
            }
            isRefreshing.value = false
            when (result) {
                is RestoreResult.Success -> {
                    if (result.restoredNotes > 0) {
                        _refreshMessages.tryEmit("Loaded ${result.restoredNotes} note(s) from storage")
                    } else {
                        _refreshMessages.tryEmit("Notes synced")
                    }
                }
                is RestoreResult.Error -> {
                    _refreshMessages.tryEmit(result.message)
                }
                null -> Unit
            }
        }
    }

    fun cycleThemeMode(current: ThemeMode) {
        val nextMode = when (current) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.setThemeMode(nextMode)
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun toggleViewMode(current: ViewMode) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.toggleViewMode(current)
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun updateSortOrder(order: SortOrder) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                settingsRepository.setSortOrder(order)
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun togglePin(noteId: Long, currentlyPinned: Boolean) {
        val job = viewModelScope.launch {
            withContext(NonCancellable) {
                notesRepository.togglePin(noteId = noteId, currentlyPinned = currentlyPinned)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun deleteNote(noteId: Long) {
        selectedNoteIds.update { it - noteId }
        val job = persistScope.launch {
            withContext(NonCancellable) {
                val target = notesRepository.getNoteWithItems(noteId)
                if (target != null) {
                    backupManager?.recordDeletedNotes(listOf(target))
                }
                notesRepository.deleteNote(noteId)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun startSelection(noteId: Long) {
        selectedNoteIds.update { it + noteId }
    }

    fun toggleNoteSelection(noteId: Long) {
        selectedNoteIds.update { current ->
            if (noteId in current) current - noteId else current + noteId
        }
    }

    fun toggleSelectAll(visibleNoteIds: List<Long>) {
        val visibleSet = visibleNoteIds.toSet()
        selectedNoteIds.update { current ->
            if (visibleSet.isNotEmpty() && visibleSet.all { it in current }) {
                emptySet()
            } else {
                visibleSet
            }
        }
    }

    fun clearSelection() {
        selectedNoteIds.value = emptySet()
    }

    fun deleteSelectedNotes() {
        val idsToDelete = selectedNoteIds.value
        if (idsToDelete.isEmpty()) return
        selectedNoteIds.value = emptySet()
        val job = persistScope.launch {
            withContext(NonCancellable) {
                val targets = idsToDelete.mapNotNull { id -> notesRepository.getNoteWithItems(id) }
                if (targets.isNotEmpty()) {
                    backupManager?.recordDeletedNotes(targets)
                }
                notesRepository.deleteNotes(idsToDelete)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun toggleTagForNote(noteId: Long, tagId: Long, currentlyAssigned: Boolean) {
        val job = viewModelScope.launch {
            withContext(NonCancellable) {
                notesRepository.setTagAssigned(
                    noteId = noteId,
                    tagId = tagId,
                    assigned = !currentlyAssigned
                )
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun createAndAssignTagForNote(noteId: Long, name: String, colorIndex: Int) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val job = viewModelScope.launch {
            withContext(NonCancellable) {
                val newTagId = notesRepository.createTag(cleanName, colorIndex)
                if (newTagId > 0L) {
                    notesRepository.setTagAssigned(
                        noteId = noteId,
                        tagId = newTagId,
                        assigned = true
                    )
                    backupManager?.triggerAutoBackupAsync()
                }
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun updateTag(tag: TagEntity) {
        val job = viewModelScope.launch {
            withContext(NonCancellable) {
                notesRepository.updateTag(tag)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun deleteTag(tagId: Long) {
        val job = viewModelScope.launch {
            withContext(NonCancellable) {
                notesRepository.deleteTag(tagId)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    class Factory(
        private val notesRepository: NotesRepository,
        private val settingsRepository: SettingsRepository,
        private val backupManager: NoteBackupManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotesListViewModel(notesRepository, settingsRepository, backupManager) as T
        }
    }
}
