package com.example.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.NoteBackupManager
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditableChecklistItem(
    val localKey: Long,
    val text: String,
    val isChecked: Boolean
)

enum class SaveStatus {
    IDLE,
    SAVING,
    SAVED
}

data class NoteEditorUiState(
    val isLoading: Boolean = true,
    val noteId: Long = 0L,
    val title: String = "",
    val body: String = "",
    val noteType: NoteType = NoteType.TEXT,
    val checklistItems: List<EditableChecklistItem> = emptyList(),
    val selectedTagIds: Set<Long> = emptySet(),
    val folderId: Long? = null,
    val colorIndex: Int = 0,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val saveStatus: SaveStatus = SaveStatus.IDLE,
    val isDeleted: Boolean = false,
    val focusNewItemKey: Long? = null
) {
    val hasContent: Boolean
        get() = title.isNotBlank() ||
            selectedTagIds.isNotEmpty() ||
            (noteType == NoteType.TEXT && body.isNotBlank()) ||
            (noteType == NoteType.CHECKLIST && checklistItems.any { it.text.isNotBlank() })

    val wordCount: Int
        get() {
            val combined = "$title $body".trim()
            if (combined.isEmpty()) return 0
            return combined.split(Regex("\\s+")).count { it.isNotBlank() }
        }
}

class NoteEditorViewModel(
    private val initialNoteId: Long,
    private val initialNoteType: NoteType,
    private val initialFolderId: Long?,
    private val notesRepository: NotesRepository,
    settingsRepository: SettingsRepository,
    private val backupManager: NoteBackupManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NoteEditorUiState(
            isLoading = initialNoteId > 0L,
            noteId = initialNoteId,
            noteType = initialNoteType,
            folderId = initialFolderId
        )
    )
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    val allTagsState: StateFlow<List<TagEntity>> = notesRepository.allTagsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allFoldersState: StateFlow<List<FolderEntity>> = notesRepository.allFoldersFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val settingsState: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    private var nextLocalKey = 1L
    private var autoSaveJob: Job? = null
    private var isDirty = false
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        if (initialNoteId > 0L) {
            loadExistingNote(initialNoteId)
        } else if (initialNoteType == NoteType.CHECKLIST) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    checklistItems = listOf(createEmptyItem())
                )
            }
        } else {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    private fun createEmptyItem(text: String = "", isChecked: Boolean = false): EditableChecklistItem {
        return EditableChecklistItem(
            localKey = nextLocalKey++,
            text = text,
            isChecked = isChecked
        )
    }

    private fun loadExistingNote(noteId: Long) {
        viewModelScope.launch {
            val existing = notesRepository.getNoteWithItems(noteId)
            if (existing != null) {
                val mappedItems = existing.sortedItems.map { entity ->
                    createEmptyItem(text = entity.text, isChecked = entity.isChecked)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        noteId = existing.note.id,
                        title = existing.note.title,
                        body = existing.note.body,
                        noteType = existing.note.type,
                        checklistItems = if (existing.note.type == NoteType.CHECKLIST && mappedItems.isEmpty()) {
                            listOf(createEmptyItem())
                        } else {
                            mappedItems
                        },
                        selectedTagIds = existing.tags.map { tag -> tag.id }.toSet(),
                        folderId = existing.note.folderId,
                        colorIndex = existing.note.colorIndex,
                        isPinned = existing.note.isPinned,
                        createdAt = existing.note.createdAt,
                        updatedAt = existing.note.updatedAt,
                        saveStatus = SaveStatus.SAVED
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun toNoteWithItemsSnapshot(): NoteWithItems {
        val state = _uiState.value
        val folder = allFoldersState.value.firstOrNull { it.id == state.folderId }
        val tags = allTagsState.value.filter { it.id in state.selectedTagIds }
        val items = if (state.noteType == NoteType.CHECKLIST) {
            state.checklistItems
                .filter { it.text.isNotBlank() }
                .mapIndexed { index, item ->
                    ChecklistItemEntity(
                        noteId = state.noteId,
                        text = item.text.trim(),
                        isChecked = item.isChecked,
                        sortOrder = index
                    )
                }
        } else {
            emptyList()
        }
        return NoteWithItems(
            note = NoteEntity(
                id = state.noteId,
                title = state.title.trimEnd(),
                body = if (state.noteType == NoteType.TEXT) state.body else "",
                type = state.noteType,
                colorIndex = state.colorIndex,
                isPinned = state.isPinned,
                folderId = state.folderId,
                createdAt = state.createdAt,
                updatedAt = state.updatedAt
            ),
            items = items,
            tags = tags,
            folder = folder
        )
    }

    fun onTitleChange(newTitle: String) {
        _uiState.update {
            it.copy(
                title = newTitle,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onBodyChange(newBody: String) {
        _uiState.update {
            it.copy(
                body = newBody,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun setFolder(folderId: Long?) {
        _uiState.update {
            it.copy(
                folderId = folderId,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun createAndAssignFolder(name: String, iconKey: String, colorIndex: Int) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val newFolderId = notesRepository.createFolder(cleanName, iconKey, colorIndex)
            if (newFolderId > 0L) {
                _uiState.update {
                    it.copy(
                        folderId = newFolderId,
                        updatedAt = System.currentTimeMillis(),
                        saveStatus = SaveStatus.SAVING
                    )
                }
                scheduleAutoSave()
            }
        }
    }

    fun updateFolder(folder: FolderEntity) {
        viewModelScope.launch {
            notesRepository.updateFolder(folder)
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            _uiState.update { state ->
                if (state.folderId == folderId) {
                    state.copy(folderId = null)
                } else {
                    state
                }
            }
            notesRepository.deleteFolder(folderId)
        }
    }

    fun toggleTagAssignment(tagId: Long) {
        _uiState.update { state ->
            val updated = if (tagId in state.selectedTagIds) {
                state.selectedTagIds - tagId
            } else {
                state.selectedTagIds + tagId
            }
            state.copy(
                selectedTagIds = updated,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun createAndAssignTag(name: String, colorIndex: Int) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val newTagId = notesRepository.createTag(cleanName, colorIndex)
            if (newTagId > 0L) {
                _uiState.update { state ->
                    state.copy(
                        selectedTagIds = state.selectedTagIds + newTagId,
                        updatedAt = System.currentTimeMillis(),
                        saveStatus = SaveStatus.SAVING
                    )
                }
                scheduleAutoSave()
            }
        }
    }

    fun updateTag(tag: TagEntity) {
        viewModelScope.launch {
            notesRepository.updateTag(tag)
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    selectedTagIds = state.selectedTagIds - tagId
                )
            }
            notesRepository.deleteTag(tagId)
        }
    }

    fun onChecklistItemTextChange(localKey: Long, newText: String) {
        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.map { item ->
                    if (item.localKey == localKey) item.copy(text = newText) else item
                },
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun onChecklistItemCheckedChange(localKey: Long, isChecked: Boolean) {
        _uiState.update { state ->
            val updated = state.checklistItems.map { item ->
                if (item.localKey == localKey) item.copy(isChecked = isChecked) else item
            }
            val uncompleted = updated.filterNot { it.isChecked }
            val completed = updated.filter { it.isChecked }
            state.copy(
                checklistItems = uncompleted + completed,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun addChecklistItem(afterLocalKey: Long? = null) {
        val newItem = createEmptyItem()
        _uiState.update { state ->
            val currentList = state.checklistItems.toMutableList()
            val insertIndex = if (afterLocalKey != null) {
                val idx = currentList.indexOfFirst { it.localKey == afterLocalKey }
                if (idx >= 0) idx + 1 else currentList.indexOfFirst { it.isChecked }.let {
                    if (it >= 0) it else currentList.size
                }
            } else {
                currentList.indexOfFirst { it.isChecked }.let {
                    if (it >= 0) it else currentList.size
                }
            }
            currentList.add(insertIndex, newItem)
            state.copy(
                checklistItems = currentList,
                focusNewItemKey = newItem.localKey,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun consumeFocusNewItemKey() {
        _uiState.update { it.copy(focusNewItemKey = null) }
    }

    fun removeChecklistItem(localKey: Long) {
        _uiState.update { state ->
            val filtered = state.checklistItems.filterNot { it.localKey == localKey }
            state.copy(
                checklistItems = if (filtered.isEmpty()) listOf(createEmptyItem()) else filtered,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun toggleNoteType() {
        _uiState.update { state ->
            if (state.noteType == NoteType.TEXT) {
                val lines = state.body
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val items = if (lines.isEmpty()) {
                    listOf(createEmptyItem())
                } else {
                    lines.map { createEmptyItem(text = it, isChecked = false) }
                }
                state.copy(
                    noteType = NoteType.CHECKLIST,
                    checklistItems = items,
                    updatedAt = System.currentTimeMillis(),
                    saveStatus = SaveStatus.SAVING
                )
            } else {
                val joinedBody = state.checklistItems
                    .filter { it.text.isNotBlank() }
                    .joinToString("\n") { it.text.trim() }
                state.copy(
                    noteType = NoteType.TEXT,
                    body = joinedBody,
                    updatedAt = System.currentTimeMillis(),
                    saveStatus = SaveStatus.SAVING
                )
            }
        }
        scheduleAutoSave()
    }

    fun setColorIndex(colorIndex: Int) {
        _uiState.update {
            it.copy(
                colorIndex = colorIndex,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    fun togglePin() {
        _uiState.update {
            it.copy(
                isPinned = !it.isPinned,
                updatedAt = System.currentTimeMillis(),
                saveStatus = SaveStatus.SAVING
            )
        }
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        isDirty = true
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(320L)
            persistNow()
        }
    }

    fun saveImmediately(force: Boolean = false) {
        autoSaveJob?.cancel()
        if (force || isDirty) {
            persistScope.launch {
                persistNow()
            }
        }
    }

    suspend fun saveAndAwait() {
        autoSaveJob?.cancel()
        if (isDirty) {
            persistNow()
        }
    }

    private suspend fun persistNow() {
        val state = _uiState.value
        if (state.isLoading || state.isDeleted) return

        if (state.noteId == 0L && !state.hasContent) {
            isDirty = false
            _uiState.update { it.copy(saveStatus = SaveStatus.IDLE) }
            return
        }

        val now = System.currentTimeMillis()
        val entity = NoteEntity(
            id = state.noteId,
            title = state.title.trimEnd(),
            body = if (state.noteType == NoteType.TEXT) state.body else "",
            type = state.noteType,
            colorIndex = state.colorIndex,
            isPinned = state.isPinned,
            folderId = state.folderId,
            createdAt = state.createdAt,
            updatedAt = now
        )
        val itemEntities = if (state.noteType == NoteType.CHECKLIST) {
            state.checklistItems
                .filter { it.text.isNotBlank() }
                .mapIndexed { index, item ->
                    ChecklistItemEntity(
                        noteId = state.noteId,
                        text = item.text.trim(),
                        isChecked = item.isChecked,
                        sortOrder = index
                    )
                }
        } else {
            emptyList()
        }

        val savedId = notesRepository.saveNote(
            note = entity,
            items = itemEntities,
            tagIds = state.selectedTagIds.toList()
        )
        isDirty = false
        _uiState.update {
            it.copy(
                noteId = savedId,
                updatedAt = now,
                saveStatus = SaveStatus.SAVED
            )
        }
        backupManager?.triggerAutoBackupAsync()
    }

    fun deleteCurrentNote(onDeleted: () -> Unit) {
        autoSaveJob?.cancel()
        isDirty = false
        val idToDelete = _uiState.value.noteId
        _uiState.update { it.copy(isDeleted = true) }
        viewModelScope.launch {
            if (idToDelete > 0L) {
                notesRepository.deleteNote(idToDelete)
            }
            onDeleted()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (isDirty && settingsState.value.autoSaveOnExit) {
            saveImmediately(force = true)
        }
    }

    class Factory(
        private val noteId: Long,
        private val noteType: NoteType,
        private val initialFolderId: Long? = null,
        private val notesRepository: NotesRepository,
        private val settingsRepository: SettingsRepository,
        private val backupManager: NoteBackupManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NoteEditorViewModel(
                initialNoteId = noteId,
                initialNoteType = noteType,
                initialFolderId = initialFolderId,
                notesRepository = notesRepository,
                settingsRepository = settingsRepository,
                backupManager = backupManager
            ) as T
        }
    }
}
