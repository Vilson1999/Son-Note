package com.example.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.NoteBackupManager
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ViewMode
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface NotesListUiState {
    data object Loading : NotesListUiState
    data class Ready(
        val notes: List<NoteWithItems>,
        val totalNotesCount: Int,
        val settings: AppSettings,
        val selectedNoteIds: Set<Long> = emptySet(),
        val allTags: List<TagEntity> = emptyList()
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

    private val selectedNoteIds = MutableStateFlow<Set<Long>>(emptySet())

    private val filteredNotesFlow = settingsRepository.settingsFlow
        .map { it.sortOrder }
        .distinctUntilChanged()
        .flatMapLatest { sortOrder ->
            notesRepository.observeFilteredNotes(sortOrder = sortOrder)
        }

    val uiState: StateFlow<NotesListUiState> = combine(
        filteredNotesFlow,
        notesRepository.allNotesFlow,
        settingsRepository.settingsFlow,
        selectedNoteIds,
        notesRepository.allTagsFlow
    ) { filteredNotes, allNotes, settings, selectedIds, allTags ->
        val validIds = filteredNotes.mapTo(HashSet()) { it.note.id }
        NotesListUiState.Ready(
            notes = filteredNotes,
            totalNotesCount = allNotes.size,
            settings = settings,
            selectedNoteIds = selectedIds.intersect(validIds),
            allTags = allTags
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesListUiState.Loading
    )

    fun cycleThemeMode(current: ThemeMode) {
        val nextMode = when (current) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        viewModelScope.launch {
            settingsRepository.setThemeMode(nextMode)
        }
    }

    fun toggleViewMode(current: ViewMode) {
        viewModelScope.launch {
            settingsRepository.toggleViewMode(current)
        }
    }

    fun updateSortOrder(order: SortOrder) {
        viewModelScope.launch {
            settingsRepository.setSortOrder(order)
        }
    }

    fun togglePin(noteId: Long, currentlyPinned: Boolean) {
        viewModelScope.launch {
            notesRepository.togglePin(noteId = noteId, currentlyPinned = currentlyPinned)
            backupManager?.triggerAutoBackupAsync()
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            notesRepository.deleteNote(noteId)
            selectedNoteIds.update { it - noteId }
            backupManager?.triggerAutoBackupAsync()
        }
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
        viewModelScope.launch {
            notesRepository.deleteNotes(idsToDelete)
            backupManager?.triggerAutoBackupAsync()
        }
    }

    fun toggleTagForNote(noteId: Long, tagId: Long, currentlyAssigned: Boolean) {
        viewModelScope.launch {
            notesRepository.setTagAssigned(
                noteId = noteId,
                tagId = tagId,
                assigned = !currentlyAssigned
            )
            backupManager?.triggerAutoBackupAsync()
        }
    }

    fun createAndAssignTagForNote(noteId: Long, name: String, colorIndex: Int) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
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

    fun updateTag(tag: TagEntity) {
        viewModelScope.launch {
            notesRepository.updateTag(tag)
            backupManager?.triggerAutoBackupAsync()
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            notesRepository.deleteTag(tagId)
            backupManager?.triggerAutoBackupAsync()
        }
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
