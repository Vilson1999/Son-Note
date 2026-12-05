package com.example.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.NoteBackupManager
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTextAlignment
import com.example.data.local.NoteType
import com.example.data.local.DEFAULT_HEADING_TEXT_SIZE_SP
import com.example.data.local.DEFAULT_NOTE_TEXT_SIZE_SP
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class EditableChecklistItem(
    val localKey: Long,
    val text: String,
    val isChecked: Boolean
)

data class NoteEditorUiState(
    val isLoading: Boolean = true,
    val noteId: Long = 0L,
    val title: String = "",
    val body: String = "",
    val noteType: NoteType = NoteType.TEXT,
    val checklistItems: List<EditableChecklistItem> = emptyList(),
    val selectedTagIds: Set<Long> = emptySet(),
    val colorIndex: Int = 0,
    val isPinned: Boolean = false,
    val headingTextSizeSp: Int = DEFAULT_HEADING_TEXT_SIZE_SP,
    val textSizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
    val textAlignment: NoteTextAlignment = NoteTextAlignment.LEFT,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val focusNewItemKey: Long? = null
) {
    val hasContent: Boolean
        get() = title.isNotBlank() ||
            selectedTagIds.isNotEmpty() ||
            (noteType == NoteType.TEXT && body.isNotBlank()) ||
            (noteType == NoteType.CHECKLIST && checklistItems.any { it.text.isNotBlank() })
}

class NoteEditorViewModel(
    private val initialNoteId: Long,
    private val initialNoteType: NoteType,
    private val notesRepository: NotesRepository,
    settingsRepository: SettingsRepository,
    private val backupManager: NoteBackupManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NoteEditorUiState(
            isLoading = initialNoteId > 0L,
            noteId = initialNoteId,
            noteType = initialNoteType
        )
    )
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    val allTagsState: StateFlow<List<TagEntity>> = notesRepository.allTagsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val settingsState: StateFlow<AppSettings> = settingsRepository.settingsState

    private var nextLocalKey = 1L
    private var autoSaveJob: Job? = null
    @Volatile
    private var editVersion = 0L
    @Volatile
    private var persistedVersion = 0L
    private val persistMutex = Mutex()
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
                        colorIndex = existing.note.colorIndex,
                        isPinned = existing.note.isPinned,
                        headingTextSizeSp = if (existing.note.headingTextSizeSp > 0) {
                            existing.note.headingTextSizeSp
                        } else {
                            DEFAULT_HEADING_TEXT_SIZE_SP
                        },
                        textSizeSp = if (existing.note.textSizeSp > 0) {
                            existing.note.textSizeSp
                        } else {
                            DEFAULT_NOTE_TEXT_SIZE_SP
                        },
                        textAlignment = existing.note.textAlignment,
                        createdAt = existing.note.createdAt,
                        updatedAt = existing.note.updatedAt
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun toNoteWithItemsSnapshot(): NoteWithItems {
        val state = _uiState.value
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
                headingTextSizeSp = state.headingTextSizeSp,
                textSizeSp = state.textSizeSp,
                textAlignment = state.textAlignment,
                createdAt = state.createdAt,
                updatedAt = state.updatedAt
            ),
            items = items,
            tags = tags
        )
    }

    fun onTitleChange(newTitle: String) {
        _uiState.update {
            it.copy(
                title = newTitle,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun onBodyChange(newBody: String) {
        _uiState.update {
            it.copy(
                body = newBody,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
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
                updatedAt = System.currentTimeMillis()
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
                        updatedAt = System.currentTimeMillis()
                    )
                }
                scheduleAutoSave()
            }
        }
    }

    fun updateTag(tag: TagEntity) {
        val job = persistScope.launch {
            withContext(NonCancellable) {
                notesRepository.updateTag(tag)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun deleteTag(tagId: Long) {
        _uiState.update { state ->
            state.copy(
                selectedTagIds = state.selectedTagIds - tagId
            )
        }
        val job = persistScope.launch {
            withContext(NonCancellable) {
                notesRepository.deleteTag(tagId)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun onChecklistItemTextChange(localKey: Long, newText: String) {
        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.map { item ->
                    if (item.localKey == localKey) item.copy(text = newText) else item
                },
                updatedAt = System.currentTimeMillis()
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
                updatedAt = System.currentTimeMillis()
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
                updatedAt = System.currentTimeMillis()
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
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun clearCompletedChecklistItems() {
        _uiState.update { state ->
            val remaining = state.checklistItems.filterNot { it.isChecked }
            state.copy(
                checklistItems = if (remaining.isEmpty()) listOf(createEmptyItem()) else remaining,
                updatedAt = System.currentTimeMillis()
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
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                val joinedBody = state.checklistItems
                    .filter { it.text.isNotBlank() }
                    .joinToString("\n") { it.text.trim() }
                state.copy(
                    noteType = NoteType.TEXT,
                    body = joinedBody,
                    updatedAt = System.currentTimeMillis()
                )
            }
        }
        scheduleAutoSave()
    }

    fun togglePin() {
        _uiState.update {
            it.copy(
                isPinned = !it.isPinned,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun setHeadingTextSizeSp(sizeSp: Int) {
        _uiState.update {
            it.copy(
                headingTextSizeSp = sizeSp,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun setTextSizeSp(sizeSp: Int) {
        _uiState.update {
            it.copy(
                textSizeSp = sizeSp,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun setTextAlignment(alignment: NoteTextAlignment) {
        _uiState.update {
            it.copy(
                textAlignment = alignment,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        editVersion++
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(320L)
            withContext(NonCancellable) {
                persistNow()
            }
        }
    }

    fun saveImmediately(force: Boolean = false) {
        autoSaveJob?.cancel()
        if (force || editVersion != persistedVersion) {
            val job = persistScope.launch {
                withContext(NonCancellable) {
                    persistNow(force = force)
                }
            }
            backupManager?.trackPendingSave(job)
        }
    }

    suspend fun saveAndAwait() {
        autoSaveJob?.cancel()
        withContext(NonCancellable) {
            persistNow()
        }
    }

    private suspend fun persistNow(force: Boolean = false) {
        withContext(NonCancellable) {
            persistMutex.withLock {
                val targetVersion = editVersion
                if (!force && targetVersion == persistedVersion) return@withLock

                val state = _uiState.value
                if (state.isLoading || state.isDeleted) return@withLock

                if (state.noteId == 0L && !state.hasContent) {
                    persistedVersion = targetVersion
                    return@withLock
                }

                val now = System.currentTimeMillis()
                val entity = NoteEntity(
                    id = state.noteId,
                    title = state.title.trimEnd(),
                    body = if (state.noteType == NoteType.TEXT) state.body else "",
                    type = state.noteType,
                    colorIndex = state.colorIndex,
                    isPinned = state.isPinned,
                    headingTextSizeSp = state.headingTextSizeSp,
                    textSizeSp = state.textSizeSp,
                    textAlignment = state.textAlignment,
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
                persistedVersion = targetVersion
                _uiState.update {
                    it.copy(
                        noteId = savedId,
                        updatedAt = now
                    )
                }
                backupManager?.triggerAutoBackupAsync()
            }
        }
    }

    fun deleteCurrentNote(onDeleted: () -> Unit) {
        autoSaveJob?.cancel()
        persistedVersion = editVersion
        val idToDelete = _uiState.value.noteId
        _uiState.update { it.copy(isDeleted = true) }
        viewModelScope.launch {
            if (idToDelete > 0L) {
                notesRepository.deleteNote(idToDelete)
                backupManager?.triggerAutoBackupAsync()
            }
            onDeleted()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (editVersion != persistedVersion) {
            saveImmediately(force = true)
        }
    }

    class Factory(
        private val noteId: Long,
        private val noteType: NoteType,
        private val notesRepository: NotesRepository,
        private val settingsRepository: SettingsRepository,
        private val backupManager: NoteBackupManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NoteEditorViewModel(
                initialNoteId = noteId,
                initialNoteType = noteType,
                notesRepository = notesRepository,
                settingsRepository = settingsRepository,
                backupManager = backupManager
            ) as T
        }
    }
}
