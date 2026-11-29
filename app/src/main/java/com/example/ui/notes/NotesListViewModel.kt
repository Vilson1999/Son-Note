package com.example.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolderEntity
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.FolderFilter
import com.example.data.preferences.NoteFilterType
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ViewMode
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface NotesListUiState {
    data object Loading : NotesListUiState
    data class Ready(
        val notes: List<NoteWithItems>,
        val allTags: List<TagEntity>,
        val allFolders: List<FolderEntity>,
        val folderCounts: Map<Long, Int>,
        val unfiledCount: Int,
        val totalNotesCount: Int,
        val searchQuery: String,
        val filterType: NoteFilterType,
        val selectedTagId: Long?,
        val selectedFolderFilter: FolderFilter,
        val settings: AppSettings
    ) : NotesListUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotesListViewModel(
    private val notesRepository: NotesRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val filterType = MutableStateFlow(NoteFilterType.ALL)
    private val selectedTagId = MutableStateFlow<Long?>(null)
    private val selectedFolderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)

    private data class FilterCriteria(
        val query: String,
        val sortOrder: SortOrder,
        val filterType: NoteFilterType,
        val tagId: Long?,
        val folderFilter: FolderFilter
    )

    private val filteredNotesFlow = combine(
        searchQuery,
        settingsRepository.settingsFlow,
        filterType,
        selectedTagId,
        selectedFolderFilter
    ) { query, settings, filter, tagId, folder ->
        FilterCriteria(query, settings.sortOrder, filter, tagId, folder)
    }.flatMapLatest { criteria ->
        notesRepository.observeFilteredNotes(
            query = criteria.query,
            sortOrder = criteria.sortOrder,
            filterType = criteria.filterType,
            selectedTagId = criteria.tagId,
            folderFilter = criteria.folderFilter
        )
    }

    private data class RepoSnapshot(
        val filteredNotes: List<NoteWithItems>,
        val allNotes: List<NoteWithItems>,
        val allTags: List<TagEntity>,
        val allFolders: List<FolderEntity>
    )

    private val repoMetaFlow = combine(
        filteredNotesFlow,
        notesRepository.allNotesFlow,
        notesRepository.allTagsFlow,
        notesRepository.allFoldersFlow
    ) { filteredNotes, allNotes, allTags, allFolders ->
        RepoSnapshot(filteredNotes, allNotes, allTags, allFolders)
    }

    private data class FilterAndSettings(
        val query: String,
        val filter: NoteFilterType,
        val tagId: Long?,
        val folderFilter: FolderFilter,
        val settings: AppSettings
    )

    private val queryCriteriaFlow = combine(
        searchQuery,
        filterType,
        selectedTagId,
        selectedFolderFilter,
        settingsRepository.settingsFlow
    ) { query, filter, tagId, folderFilter, settings ->
        FilterAndSettings(query, filter, tagId, folderFilter, settings)
    }

    val uiState: StateFlow<NotesListUiState> = combine(
        repoMetaFlow,
        queryCriteriaFlow
    ) { snapshot, meta ->
        val validTagId = meta.tagId?.takeIf { id -> snapshot.allTags.any { it.id == id } }
        val validFolderFilter = when (val f = meta.folderFilter) {
            is FolderFilter.Folder -> {
                if (snapshot.allFolders.any { it.id == f.folderId }) f else FolderFilter.All
            }
            else -> f
        }
        val counts = snapshot.allNotes
            .mapNotNull { it.note.folderId }
            .groupingBy { it }
            .eachCount()
        val unfiledCount = snapshot.allNotes.count { it.note.folderId == null }

        NotesListUiState.Ready(
            notes = snapshot.filteredNotes,
            allTags = snapshot.allTags,
            allFolders = snapshot.allFolders,
            folderCounts = counts,
            unfiledCount = unfiledCount,
            totalNotesCount = snapshot.allNotes.size,
            searchQuery = meta.query,
            filterType = meta.filter,
            selectedTagId = validTagId,
            selectedFolderFilter = validFolderFilter,
            settings = meta.settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesListUiState.Loading
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun clearSearch() {
        searchQuery.value = ""
    }

    fun onFilterTypeSelected(type: NoteFilterType) {
        filterType.value = type
    }

    fun onTagFilterSelected(tagId: Long?) {
        selectedTagId.value = if (selectedTagId.value == tagId) null else tagId
    }

    fun onFolderFilterSelected(filter: FolderFilter) {
        selectedFolderFilter.value = if (selectedFolderFilter.value == filter && filter != FolderFilter.All) {
            FolderFilter.All
        } else {
            filter
        }
    }

    fun clearAllFilters() {
        searchQuery.value = ""
        filterType.value = NoteFilterType.ALL
        selectedTagId.value = null
        selectedFolderFilter.value = FolderFilter.All
    }

    fun createFolder(name: String, iconKey: String, colorIndex: Int) {
        viewModelScope.launch {
            notesRepository.createFolder(name = name, iconKey = iconKey, colorIndex = colorIndex)
        }
    }

    fun updateFolder(folder: FolderEntity) {
        viewModelScope.launch {
            notesRepository.updateFolder(folder)
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            val current = selectedFolderFilter.value
            if (current is FolderFilter.Folder && current.folderId == folderId) {
                selectedFolderFilter.value = FolderFilter.All
            }
            notesRepository.deleteFolder(folderId)
        }
    }

    fun moveNoteToFolder(noteId: Long, folderId: Long?) {
        viewModelScope.launch {
            notesRepository.moveNoteToFolder(noteId = noteId, folderId = folderId)
        }
    }

    fun createTag(name: String, colorIndex: Int) {
        viewModelScope.launch {
            notesRepository.createTag(name, colorIndex)
        }
    }

    fun updateTag(tag: TagEntity) {
        viewModelScope.launch {
            notesRepository.updateTag(tag)
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            if (selectedTagId.value == tagId) {
                selectedTagId.value = null
            }
            notesRepository.deleteTag(tagId)
        }
    }

    fun toggleLightDark(currentlyDark: Boolean) {
        viewModelScope.launch {
            settingsRepository.toggleLightDark(currentlyDark)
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
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            notesRepository.deleteNote(noteId)
        }
    }

    class Factory(
        private val notesRepository: NotesRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotesListViewModel(notesRepository, settingsRepository) as T
        }
    }
}
