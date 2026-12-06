package com.example.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.NoteBackupManager
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.ContentBlockKind
import com.example.data.local.DEFAULT_HEADING_ALIGNMENT
import com.example.data.local.DEFAULT_HEADING_TEXT_SIZE_SP
import com.example.data.local.DEFAULT_NOTE_TEXT_SIZE_SP
import com.example.data.local.NoteContentBlock
import com.example.data.local.NoteContentCodec
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTextAlignment
import com.example.data.local.NoteType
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

sealed class EditableBlock {
    abstract val localKey: Long

    data class TextBlock(
        override val localKey: Long,
        val text: String,
        val paragraphSizesSp: List<Int> = listOf(DEFAULT_NOTE_TEXT_SIZE_SP),
        val paragraphAlignments: List<NoteTextAlignment> = listOf(NoteTextAlignment.LEFT),
        val selectionStart: Int = text.length,
        val selectionEnd: Int = text.length
    ) : EditableBlock() {
        fun normalizedParagraphSizes(): List<Int> {
            val paraCount = text.split('\n').size.coerceAtLeast(1)
            return List(paraCount) { idx ->
                NoteContentBlock.sanitizeSizeSp(
                    paragraphSizesSp.getOrElse(idx) {
                        paragraphSizesSp.lastOrNull() ?: DEFAULT_NOTE_TEXT_SIZE_SP
                    }
                )
            }
        }

        fun normalizedParagraphAlignments(): List<NoteTextAlignment> {
            val paraCount = text.split('\n').size.coerceAtLeast(1)
            return List(paraCount) { idx ->
                paragraphAlignments.getOrElse(idx) {
                    paragraphAlignments.lastOrNull() ?: NoteTextAlignment.LEFT
                }
            }
        }
    }

    data class TickBlock(
        override val localKey: Long,
        val text: String,
        val isChecked: Boolean = false,
        val textSizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
        val alignment: NoteTextAlignment = NoteTextAlignment.LEFT
    ) : EditableBlock()
}

data class NoteEditorUiState(
    val isLoading: Boolean = true,
    val noteId: Long = 0L,
    val title: String = "",
    val blocks: List<EditableBlock> = emptyList(),
    val activeBlockKey: Long? = null,
    val focusBlockKey: Long? = null,
    val selectedTagIds: Set<Long> = emptySet(),
    val colorIndex: Int = 0,
    val isPinned: Boolean = false,
    val headingTextSizeSp: Int = DEFAULT_HEADING_TEXT_SIZE_SP,
    val textSizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
    val headingAlignment: NoteTextAlignment = DEFAULT_HEADING_ALIGNMENT,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    val isPureChecklist: Boolean
        get() = blocks.isNotEmpty() && blocks.all { it is EditableBlock.TickBlock }

    val activeBlock: EditableBlock?
        get() = blocks.firstOrNull { it.localKey == activeBlockKey } ?: blocks.firstOrNull()

    val hasContent: Boolean
        get() = title.isNotBlank() ||
            selectedTagIds.isNotEmpty() ||
            blocks.any { block ->
                when (block) {
                    is EditableBlock.TextBlock -> block.text.isNotBlank()
                    is EditableBlock.TickBlock -> block.text.isNotBlank()
                }
            }

    fun activeBodyTextSizeSp(): Int {
        return when (val target = activeBlock) {
            is EditableBlock.TickBlock -> NoteContentBlock.sanitizeSizeSp(target.textSizeSp)
            is EditableBlock.TextBlock -> {
                val paraIndices = NoteEditorViewModel.coveredParagraphIndices(
                    text = target.text,
                    selStart = target.selectionStart,
                    selEnd = target.selectionEnd
                )
                val sizes = target.normalizedParagraphSizes()
                sizes.getOrElse(paraIndices.first) { NoteContentBlock.sanitizeSizeSp(textSizeSp) }
            }
            null -> NoteContentBlock.sanitizeSizeSp(textSizeSp)
        }
    }

    fun activeBodyAlignment(): NoteTextAlignment {
        return when (val target = activeBlock) {
            is EditableBlock.TickBlock -> target.alignment
            is EditableBlock.TextBlock -> {
                val paraIndices = NoteEditorViewModel.coveredParagraphIndices(
                    text = target.text,
                    selStart = target.selectionStart,
                    selEnd = target.selectionEnd
                )
                target.normalizedParagraphAlignments()
                    .getOrElse(paraIndices.first) { NoteTextAlignment.LEFT }
            }
            null -> NoteTextAlignment.LEFT
        }
    }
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
            noteId = initialNoteId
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
        } else {
            val initialBlock = if (initialNoteType == NoteType.CHECKLIST) {
                createTickBlock()
            } else {
                createTextBlock()
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    blocks = listOf(initialBlock),
                    activeBlockKey = initialBlock.localKey
                )
            }
        }
    }

    private fun createTextBlock(
        text: String = "",
        paragraphSizesSp: List<Int> = listOf(DEFAULT_NOTE_TEXT_SIZE_SP),
        paragraphAlignments: List<NoteTextAlignment> = listOf(NoteTextAlignment.LEFT),
        selectionStart: Int = text.length,
        selectionEnd: Int = text.length
    ): EditableBlock.TextBlock {
        val paraCount = text.split('\n').size.coerceAtLeast(1)
        val normalizedSizes = List(paraCount) { idx ->
            NoteContentBlock.sanitizeSizeSp(
                paragraphSizesSp.getOrElse(idx) {
                    paragraphSizesSp.lastOrNull() ?: DEFAULT_NOTE_TEXT_SIZE_SP
                }
            )
        }
        val normalizedAligns = List(paraCount) { idx ->
            paragraphAlignments.getOrElse(idx) {
                paragraphAlignments.lastOrNull() ?: NoteTextAlignment.LEFT
            }
        }
        return EditableBlock.TextBlock(
            localKey = nextLocalKey++,
            text = text,
            paragraphSizesSp = normalizedSizes,
            paragraphAlignments = normalizedAligns,
            selectionStart = selectionStart.coerceIn(0, text.length),
            selectionEnd = selectionEnd.coerceIn(0, text.length)
        )
    }

    private fun createTickBlock(
        text: String = "",
        isChecked: Boolean = false,
        textSizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
        alignment: NoteTextAlignment = NoteTextAlignment.LEFT
    ): EditableBlock.TickBlock {
        return EditableBlock.TickBlock(
            localKey = nextLocalKey++,
            text = text,
            isChecked = isChecked,
            textSizeSp = NoteContentBlock.sanitizeSizeSp(textSizeSp),
            alignment = alignment
        )
    }

    private fun loadExistingNote(noteId: Long) {
        viewModelScope.launch {
            val existing = notesRepository.getNoteWithItems(noteId)
            if (existing != null) {
                val resolvedContent = NoteContentCodec.resolveBlocks(existing)
                val editableBlocks = resolvedContent.map { contentBlock ->
                    if (contentBlock.kind == ContentBlockKind.TICK) {
                        createTickBlock(
                            text = contentBlock.text,
                            isChecked = contentBlock.isChecked,
                            textSizeSp = contentBlock.textSizeSp,
                            alignment = contentBlock.alignment
                        )
                    } else {
                        createTextBlock(
                            text = contentBlock.text,
                            paragraphSizesSp = contentBlock.normalizedParagraphSizes(),
                            paragraphAlignments = contentBlock.normalizedParagraphAlignments(
                                defaultAlignment = contentBlock.alignment
                            )
                        )
                    }
                }.ifEmpty {
                    if (existing.note.type == NoteType.CHECKLIST) {
                        listOf(
                            createTickBlock(
                                textSizeSp = existing.note.textSizeSp,
                                alignment = NoteTextAlignment.LEFT
                            )
                        )
                    } else {
                        listOf(
                            createTextBlock(
                                text = existing.note.body,
                                paragraphSizesSp = listOf(existing.note.textSizeSp),
                                paragraphAlignments = listOf(NoteTextAlignment.LEFT)
                            )
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        noteId = existing.note.id,
                        title = existing.note.title,
                        blocks = editableBlocks,
                        activeBlockKey = editableBlocks.firstOrNull()?.localKey,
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
                        headingAlignment = existing.note.textAlignment,
                        createdAt = existing.note.createdAt,
                        updatedAt = existing.note.updatedAt
                    )
                }
            } else {
                val fallback = if (initialNoteType == NoteType.CHECKLIST) {
                    createTickBlock()
                } else {
                    createTextBlock()
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        blocks = listOf(fallback),
                        activeBlockKey = fallback.localKey
                    )
                }
            }
        }
    }

    private fun buildPersistedRepresentation(
        state: NoteEditorUiState,
        updatedAtOverride: Long = state.updatedAt
    ): Triple<NoteEntity, List<ChecklistItemEntity>, String> {
        val contentBlocks = state.blocks.map { block ->
            when (block) {
                is EditableBlock.TextBlock -> {
                    val sizes = block.normalizedParagraphSizes()
                    val aligns = block.normalizedParagraphAlignments()
                    NoteContentBlock(
                        kind = ContentBlockKind.TEXT,
                        text = block.text,
                        textSizeSp = sizes.firstOrNull() ?: DEFAULT_NOTE_TEXT_SIZE_SP,
                        paragraphSizesSp = sizes,
                        alignment = aligns.firstOrNull() ?: NoteTextAlignment.LEFT,
                        paragraphAlignments = aligns
                    )
                }
                is EditableBlock.TickBlock -> NoteContentBlock(
                    kind = ContentBlockKind.TICK,
                    text = block.text,
                    isChecked = block.isChecked,
                    textSizeSp = NoteContentBlock.sanitizeSizeSp(block.textSizeSp),
                    alignment = block.alignment
                )
            }
        }

        val allTick = state.blocks.isNotEmpty() && state.blocks.all { it is EditableBlock.TickBlock }
        val allText = state.blocks.isNotEmpty() && state.blocks.all { it is EditableBlock.TextBlock }
        val hasCustomOrMixed = NoteContentCodec.hasMixedOrCustomFormatting(contentBlocks)
        val firstBlockSize = when (val first = state.blocks.firstOrNull()) {
            is EditableBlock.TextBlock -> first.normalizedParagraphSizes().firstOrNull() ?: state.textSizeSp
            is EditableBlock.TickBlock -> first.textSizeSp
            null -> state.textSizeSp
        }.let(NoteContentBlock::sanitizeSizeSp)

        val hasBodyAlignDiff = contentBlocks.any { block ->
            if (block.kind == ContentBlockKind.TEXT) {
                block.normalizedParagraphAlignments().any { it != state.headingAlignment }
            } else {
                block.alignment != state.headingAlignment
            }
        }

        val checklistEntities = if (allTick) {
            state.blocks
                .filterIsInstance<EditableBlock.TickBlock>()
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

        val bodyText = when {
            allTick -> ""
            allText -> state.blocks.filterIsInstance<EditableBlock.TextBlock>()
                .joinToString("\n") { it.text }
            else -> NoteContentCodec.flattenToPlainText(contentBlocks)
        }

        val contentBlocksJson = if (
            hasCustomOrMixed ||
            hasBodyAlignDiff ||
            firstBlockSize != NoteContentBlock.sanitizeSizeSp(state.textSizeSp)
        ) {
            NoteContentCodec.encode(contentBlocks)
        } else {
            ""
        }

        val entity = NoteEntity(
            id = state.noteId,
            title = state.title.trimEnd(),
            body = bodyText,
            type = if (allTick) NoteType.CHECKLIST else NoteType.TEXT,
            colorIndex = state.colorIndex,
            isPinned = state.isPinned,
            headingTextSizeSp = state.headingTextSizeSp,
            textSizeSp = firstBlockSize,
            textAlignment = state.headingAlignment,
            contentBlocksJson = contentBlocksJson,
            createdAt = state.createdAt,
            updatedAt = updatedAtOverride
        )
        return Triple(entity, checklistEntities, contentBlocksJson)
    }

    fun toNoteWithItemsSnapshot(): NoteWithItems {
        val state = _uiState.value
        val tags = allTagsState.value.filter { it.id in state.selectedTagIds }
        val (entity, items, _) = buildPersistedRepresentation(state)
        return NoteWithItems(
            note = entity,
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

    fun setActiveBlock(localKey: Long) {
        _uiState.update { state ->
            if (state.activeBlockKey == localKey) state else state.copy(activeBlockKey = localKey)
        }
    }

    fun consumeFocusBlockKey() {
        _uiState.update { it.copy(focusBlockKey = null) }
    }

    fun onTextBlockChanged(
        localKey: Long,
        newText: String,
        selectionStart: Int,
        selectionEnd: Int
    ) {
        var textModified = false
        _uiState.update { state ->
            val updatedBlocks = state.blocks.map { block ->
                if (block is EditableBlock.TextBlock && block.localKey == localKey) {
                    val normSelStart = selectionStart.coerceIn(0, newText.length)
                    val normSelEnd = selectionEnd.coerceIn(0, newText.length)
                    if (newText == block.text) {
                        block.copy(
                            selectionStart = normSelStart,
                            selectionEnd = normSelEnd
                        )
                    } else {
                        textModified = true
                        val remappedSizes = remapParagraphValues(
                            oldText = block.text,
                            oldValues = block.normalizedParagraphSizes(),
                            newText = newText,
                            defaultValue = DEFAULT_NOTE_TEXT_SIZE_SP
                        )
                        val remappedAligns = remapParagraphValues(
                            oldText = block.text,
                            oldValues = block.normalizedParagraphAlignments(),
                            newText = newText,
                            defaultValue = NoteTextAlignment.LEFT
                        )
                        block.copy(
                            text = newText,
                            paragraphSizesSp = remappedSizes,
                            paragraphAlignments = remappedAligns,
                            selectionStart = normSelStart,
                            selectionEnd = normSelEnd
                        )
                    }
                } else {
                    block
                }
            }
            state.copy(
                blocks = updatedBlocks,
                activeBlockKey = localKey,
                updatedAt = if (textModified) System.currentTimeMillis() else state.updatedAt
            )
        }
        if (textModified) {
            scheduleAutoSave()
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
            state.copy(selectedTagIds = state.selectedTagIds - tagId)
        }
        val job = persistScope.launch {
            withContext(NonCancellable) {
                notesRepository.deleteTag(tagId)
                backupManager?.triggerAutoBackupAsync()
            }
        }
        backupManager?.trackPendingSave(job)
    }

    fun onTickBlockTextChange(localKey: Long, newText: String) {
        _uiState.update { state ->
            state.copy(
                blocks = state.blocks.map { block ->
                    if (block is EditableBlock.TickBlock && block.localKey == localKey) {
                        block.copy(text = newText)
                    } else {
                        block
                    }
                },
                activeBlockKey = localKey,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun onTickBlockCheckedChange(localKey: Long, isChecked: Boolean) {
        _uiState.update { state ->
            val updated = state.blocks.map { block ->
                if (block is EditableBlock.TickBlock && block.localKey == localKey) {
                    block.copy(isChecked = isChecked)
                } else {
                    block
                }
            }
            val finalBlocks = if (updated.all { it is EditableBlock.TickBlock }) {
                val ticks = updated.filterIsInstance<EditableBlock.TickBlock>()
                ticks.filterNot { it.isChecked } + ticks.filter { it.isChecked }
            } else {
                updated
            }
            state.copy(
                blocks = finalBlocks,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun addTickBlock(afterLocalKey: Long? = null) {
        val newTick = createTickBlock()
        _uiState.update { state ->
            val mutable = state.blocks.toMutableList()
            val insertIndex = if (afterLocalKey != null) {
                val idx = mutable.indexOfFirst { it.localKey == afterLocalKey }
                if (idx >= 0) idx + 1 else mutable.size
            } else if (state.isPureChecklist) {
                val firstChecked = mutable.indexOfFirst {
                    it is EditableBlock.TickBlock && it.isChecked
                }
                if (firstChecked >= 0) firstChecked else mutable.size
            } else {
                mutable.size
            }
            mutable.add(insertIndex, newTick)
            state.copy(
                blocks = mutable,
                activeBlockKey = newTick.localKey,
                focusBlockKey = newTick.localKey,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun removeTickBlock(localKey: Long) {
        _uiState.update { state ->
            val filtered = state.blocks.filterNot { it.localKey == localKey }
            val resultBlocks = when {
                filtered.isEmpty() -> listOf(createTickBlock())
                else -> mergeAdjacentTextBlocks(filtered)
            }
            val nextActive = if (state.activeBlockKey == localKey) {
                resultBlocks.firstOrNull()?.localKey
            } else {
                state.activeBlockKey
            }
            state.copy(
                blocks = resultBlocks,
                activeBlockKey = nextActive,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun clearCompletedChecklistItems() {
        _uiState.update { state ->
            val remaining = state.blocks.filterNot {
                it is EditableBlock.TickBlock && it.isChecked
            }
            val finalBlocks = if (remaining.isEmpty()) listOf(createTickBlock()) else mergeAdjacentTextBlocks(remaining)
            state.copy(
                blocks = finalBlocks,
                activeBlockKey = finalBlocks.firstOrNull()?.localKey,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun convertAll() {
        _uiState.update { state ->
            val currentBlocks = state.blocks
            val active = state.activeBlock
            val convertToPlainText = currentBlocks.isNotEmpty() &&
                (currentBlocks.all { it is EditableBlock.TickBlock } || active is EditableBlock.TickBlock)

            val newBlocks: List<EditableBlock>
            val newActiveKey: Long
            if (convertToPlainText) {
                val lineEntries = mutableListOf<Triple<String, Int, NoteTextAlignment>>()
                currentBlocks.forEach { block ->
                    when (block) {
                        is EditableBlock.TextBlock -> {
                            val lines = block.text.split('\n')
                            val sizes = block.normalizedParagraphSizes()
                            val aligns = block.normalizedParagraphAlignments()
                            lines.forEachIndexed { idx, line ->
                                if (line.isNotEmpty()) {
                                    lineEntries.add(
                                        Triple(
                                            line,
                                            sizes.getOrElse(idx) { DEFAULT_NOTE_TEXT_SIZE_SP },
                                            aligns.getOrElse(idx) { NoteTextAlignment.LEFT }
                                        )
                                    )
                                }
                            }
                        }
                        is EditableBlock.TickBlock -> {
                            if (block.text.isNotBlank()) {
                                lineEntries.add(
                                    Triple(
                                        block.text.trim(),
                                        NoteContentBlock.sanitizeSizeSp(block.textSizeSp),
                                        block.alignment
                                    )
                                )
                            }
                        }
                    }
                }
                val textBlock = if (lineEntries.isEmpty()) {
                    createTextBlock()
                } else {
                    createTextBlock(
                        text = lineEntries.joinToString("\n") { it.first },
                        paragraphSizesSp = lineEntries.map { it.second },
                        paragraphAlignments = lineEntries.map { it.third }
                    )
                }
                newBlocks = listOf(textBlock)
                newActiveKey = textBlock.localKey
            } else {
                val tickList = mutableListOf<EditableBlock.TickBlock>()
                currentBlocks.forEach { block ->
                    when (block) {
                        is EditableBlock.TickBlock -> {
                            if (block.text.isNotBlank()) {
                                tickList.add(block)
                            }
                        }
                        is EditableBlock.TextBlock -> {
                            val lines = block.text.split('\n')
                            val sizes = block.normalizedParagraphSizes()
                            val aligns = block.normalizedParagraphAlignments()
                            lines.forEachIndexed { idx, line ->
                                val trimmed = line.trim()
                                if (trimmed.isNotEmpty()) {
                                    tickList.add(
                                        createTickBlock(
                                            text = trimmed,
                                            isChecked = false,
                                            textSizeSp = sizes.getOrElse(idx) { DEFAULT_NOTE_TEXT_SIZE_SP },
                                            alignment = aligns.getOrElse(idx) { NoteTextAlignment.LEFT }
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                val finalTicks = if (tickList.isEmpty()) listOf(createTickBlock()) else tickList
                newBlocks = finalTicks
                newActiveKey = finalTicks.first().localKey
            }

            state.copy(
                blocks = newBlocks,
                activeBlockKey = newActiveKey,
                focusBlockKey = newActiveKey,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun convertSelected() {
        _uiState.update { state ->
            val currentBlocks = state.blocks
            if (currentBlocks.isEmpty()) return@update state
            val targetIdx = currentBlocks.indexOfFirst { it.localKey == state.activeBlockKey }
                .let { if (it >= 0) it else 0 }
            val target = currentBlocks[targetIdx]

            val updatedBlocks = mutableListOf<EditableBlock>()
            var nextActiveKey: Long? = null
            var nextFocusKey: Long? = null

            when (target) {
                is EditableBlock.TextBlock -> {
                    val lines = target.text.split('\n')
                    val sizes = target.normalizedParagraphSizes()
                    val aligns = target.normalizedParagraphAlignments()
                    val covered = coveredParagraphIndices(
                        text = target.text,
                        selStart = target.selectionStart,
                        selEnd = target.selectionEnd
                    )
                    val pStart = covered.first.coerceIn(0, lines.lastIndex)
                    val pEnd = covered.last.coerceIn(pStart, lines.lastIndex)

                    for (i in 0 until targetIdx) {
                        updatedBlocks.add(currentBlocks[i])
                    }
                    if (pStart > 0) {
                        updatedBlocks.add(
                            createTextBlock(
                                text = lines.subList(0, pStart).joinToString("\n"),
                                paragraphSizesSp = sizes.subList(0, pStart),
                                paragraphAlignments = aligns.subList(0, pStart)
                            )
                        )
                    }
                    for (p in pStart..pEnd) {
                        val tick = createTickBlock(
                            text = lines[p].trim(),
                            isChecked = false,
                            textSizeSp = sizes.getOrElse(p) { DEFAULT_NOTE_TEXT_SIZE_SP },
                            alignment = aligns.getOrElse(p) { NoteTextAlignment.LEFT }
                        )
                        if (nextActiveKey == null) {
                            nextActiveKey = tick.localKey
                            nextFocusKey = tick.localKey
                        }
                        updatedBlocks.add(tick)
                    }
                    if (pEnd + 1 < lines.size) {
                        updatedBlocks.add(
                            createTextBlock(
                                text = lines.subList(pEnd + 1, lines.size).joinToString("\n"),
                                paragraphSizesSp = sizes.subList(pEnd + 1, sizes.size),
                                paragraphAlignments = aligns.subList(pEnd + 1, aligns.size)
                            )
                        )
                    }
                    for (i in (targetIdx + 1) until currentBlocks.size) {
                        updatedBlocks.add(currentBlocks[i])
                    }
                }
                is EditableBlock.TickBlock -> {
                    val convertedText = createTextBlock(
                        text = target.text.trim(),
                        paragraphSizesSp = listOf(NoteContentBlock.sanitizeSizeSp(target.textSizeSp)),
                        paragraphAlignments = listOf(target.alignment)
                    )
                    val rawList = currentBlocks.toMutableList()
                    rawList[targetIdx] = convertedText

                    val mergedResult = mergeAdjacentTextBlocksWithCursorTarget(
                        blocks = rawList,
                        targetTextBlockKey = convertedText.localKey
                    )
                    updatedBlocks.addAll(mergedResult.first)
                    nextActiveKey = mergedResult.second
                    nextFocusKey = mergedResult.second
                }
            }

            val finalBlocks = if (updatedBlocks.isEmpty()) listOf(createTextBlock()) else updatedBlocks
            state.copy(
                blocks = finalBlocks,
                activeBlockKey = nextActiveKey ?: finalBlocks.first().localKey,
                focusBlockKey = nextFocusKey,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    private fun mergeAdjacentTextBlocks(blocks: List<EditableBlock>): List<EditableBlock> {
        if (blocks.isEmpty()) return emptyList()
        val result = mutableListOf<EditableBlock>()
        for (block in blocks) {
            val prev = result.lastOrNull()
            if (block is EditableBlock.TextBlock && prev is EditableBlock.TextBlock) {
                val combinedText = "${prev.text}\n${block.text}"
                val combinedSizes = prev.normalizedParagraphSizes() + block.normalizedParagraphSizes()
                val combinedAligns = prev.normalizedParagraphAlignments() + block.normalizedParagraphAlignments()
                result[result.lastIndex] = prev.copy(
                    text = combinedText,
                    paragraphSizesSp = combinedSizes,
                    paragraphAlignments = combinedAligns,
                    selectionStart = combinedText.length,
                    selectionEnd = combinedText.length
                )
            } else {
                result.add(block)
            }
        }
        return result
    }

    private fun mergeAdjacentTextBlocksWithCursorTarget(
        blocks: List<EditableBlock>,
        targetTextBlockKey: Long
    ): Pair<List<EditableBlock>, Long> {
        val result = mutableListOf<EditableBlock>()
        var landedKey = targetTextBlockKey
        for (block in blocks) {
            val prev = result.lastOrNull()
            if (block is EditableBlock.TextBlock && prev is EditableBlock.TextBlock) {
                val combinedText = "${prev.text}\n${block.text}"
                val combinedSizes = prev.normalizedParagraphSizes() + block.normalizedParagraphSizes()
                val combinedAligns = prev.normalizedParagraphAlignments() + block.normalizedParagraphAlignments()
                val isTargetInPrev = prev.localKey == landedKey
                val isTargetThis = block.localKey == targetTextBlockKey
                val cursorOffset = when {
                    isTargetThis -> prev.text.length + 1 + block.text.length
                    isTargetInPrev -> prev.selectionEnd.coerceIn(0, combinedText.length)
                    else -> combinedText.length
                }
                if (isTargetThis) {
                    landedKey = prev.localKey
                }
                result[result.lastIndex] = prev.copy(
                    text = combinedText,
                    paragraphSizesSp = combinedSizes,
                    paragraphAlignments = combinedAligns,
                    selectionStart = cursorOffset,
                    selectionEnd = cursorOffset
                )
            } else {
                result.add(block)
            }
        }
        return result to landedKey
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

    fun setBodyTextSizeSp(sizeSp: Int) {
        val safeSize = NoteContentBlock.sanitizeSizeSp(sizeSp)
        _uiState.update { state ->
            val targetKey = state.activeBlockKey ?: state.blocks.firstOrNull()?.localKey
            val updatedBlocks = state.blocks.map { block ->
                if (block.localKey != targetKey) {
                    block
                } else {
                    when (block) {
                        is EditableBlock.TickBlock -> block.copy(textSizeSp = safeSize)
                        is EditableBlock.TextBlock -> {
                            val currentSizes = block.normalizedParagraphSizes().toMutableList()
                            val covered = coveredParagraphIndices(
                                text = block.text,
                                selStart = block.selectionStart,
                                selEnd = block.selectionEnd
                            )
                            for (p in covered) {
                                if (p in currentSizes.indices) {
                                    currentSizes[p] = safeSize
                                }
                            }
                            block.copy(paragraphSizesSp = currentSizes)
                        }
                    }
                }
            }
            state.copy(
                blocks = updatedBlocks,
                textSizeSp = if (updatedBlocks.size == 1 && updatedBlocks.first() is EditableBlock.TextBlock &&
                    (updatedBlocks.first() as EditableBlock.TextBlock).normalizedParagraphSizes().distinct().size == 1
                ) {
                    safeSize
                } else {
                    state.textSizeSp
                },
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun setHeadingAlignment(alignment: NoteTextAlignment) {
        _uiState.update {
            it.copy(
                headingAlignment = alignment,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    fun setBodyAlignment(alignment: NoteTextAlignment) {
        _uiState.update { state ->
            val targetKey = state.activeBlockKey ?: state.blocks.firstOrNull()?.localKey
            val updatedBlocks = state.blocks.map { block ->
                if (block.localKey != targetKey) {
                    block
                } else {
                    when (block) {
                        is EditableBlock.TickBlock -> block.copy(alignment = alignment)
                        is EditableBlock.TextBlock -> {
                            val currentAligns = block.normalizedParagraphAlignments().toMutableList()
                            val covered = coveredParagraphIndices(
                                text = block.text,
                                selStart = block.selectionStart,
                                selEnd = block.selectionEnd
                            )
                            for (p in covered) {
                                if (p in currentAligns.indices) {
                                    currentAligns[p] = alignment
                                }
                            }
                            block.copy(paragraphAlignments = currentAligns)
                        }
                    }
                }
            }
            state.copy(
                blocks = updatedBlocks,
                updatedAt = System.currentTimeMillis()
            )
        }
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        if (_uiState.value.isDeleted) return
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
        if (_uiState.value.isDeleted) return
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
        if (_uiState.value.isDeleted) return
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
                val (entity, itemEntities, _) = buildPersistedRepresentation(state, updatedAtOverride = now)

                val savedId = notesRepository.saveNote(
                    note = entity,
                    items = itemEntities,
                    tagIds = state.selectedTagIds.toList()
                )
                persistedVersion = targetVersion
                _uiState.update {
                    if (it.isDeleted) it else it.copy(noteId = savedId, updatedAt = now)
                }
                if (!_uiState.value.isDeleted) {
                    backupManager?.clearMatchingTombstones(
                        note = entity.copy(id = savedId),
                        items = itemEntities
                    )
                    backupManager?.triggerAutoBackupAsync()
                }
            }
        }
    }

    fun deleteCurrentNote(onDeleted: () -> Unit) {
        autoSaveJob?.cancel()
        val snapshot = toNoteWithItemsSnapshot()
        val idAtCall = _uiState.value.noteId
        _uiState.update { it.copy(isDeleted = true) }
        persistedVersion = editVersion
        val deleteJob = persistScope.launch {
            withContext(NonCancellable) {
                persistMutex.withLock {
                    val latestId = _uiState.value.noteId.takeIf { it > 0L } ?: idAtCall
                    if (latestId > 0L) {
                        val existing = notesRepository.getNoteWithItems(latestId) ?: snapshot
                        backupManager?.recordDeletedNotes(listOf(existing))
                        notesRepository.deleteNote(latestId)
                        backupManager?.triggerAutoBackupAsync()
                    }
                }
            }
        }
        backupManager?.trackPendingSave(deleteJob)
        viewModelScope.launch {
            deleteJob.join()
            onDeleted()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!_uiState.value.isDeleted && editVersion != persistedVersion) {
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

    companion object {
        internal fun paragraphRangesFor(text: String): List<IntRange> {
            val result = mutableListOf<IntRange>()
            var lineStart = 0
            for (i in text.indices) {
                if (text[i] == '\n') {
                    result.add(lineStart..i)
                    lineStart = i + 1
                }
            }
            result.add(lineStart..text.length)
            return result
        }

        internal fun coveredParagraphIndices(
            text: String,
            selStart: Int,
            selEnd: Int
        ): IntRange {
            val ranges = paragraphRangesFor(text)
            if (ranges.isEmpty()) return 0..0
            val normStart = minOf(selStart, selEnd).coerceIn(0, text.length)
            val normEnd = maxOf(selStart, selEnd).coerceIn(0, text.length)
            if (normStart == normEnd) {
                val idx = ranges.indexOfFirst { normStart in it }.let { if (it >= 0) it else 0 }
                return idx..idx
            }
            val matched = ranges.indices.filter { idx ->
                val range = ranges[idx]
                (range.first in normStart until normEnd) ||
                    (range.last > normStart && range.first < normEnd)
            }
            if (matched.isEmpty()) {
                val idx = ranges.indexOfFirst { normStart in it }.let { if (it >= 0) it else 0 }
                return idx..idx
            }
            return matched.first()..matched.last()
        }

        internal fun <T> remapParagraphValues(
            oldText: String,
            oldValues: List<T>,
            newText: String,
            defaultValue: T
        ): List<T> {
            val oldLines = oldText.split('\n')
            val newLines = newText.split('\n')
            val normOld = List(oldLines.size) { idx -> oldValues.getOrElse(idx) { defaultValue } }
            if (oldLines.size == newLines.size) return normOld

            var lead = 0
            val minSize = minOf(oldLines.size, newLines.size)
            while (lead < minSize && oldLines[lead] == newLines[lead]) {
                lead++
            }
            var trail = 0
            while (
                lead + trail < minSize &&
                oldLines[oldLines.size - 1 - trail] == newLines[newLines.size - 1 - trail]
            ) {
                trail++
            }

            val result = MutableList(newLines.size) { defaultValue }
            for (i in 0 until lead) {
                result[i] = normOld[i]
            }
            for (t in 0 until trail) {
                result[newLines.size - 1 - t] = normOld[oldLines.size - 1 - t]
            }

            val oldMidStart = lead
            val oldMidEnd = oldLines.size - trail
            val newMidStart = lead
            val newMidEnd = newLines.size - trail

            val midAnchor = if (oldMidStart < oldMidEnd) normOld[oldMidStart] else defaultValue
            val oldMidJoined = if (oldMidStart < oldMidEnd) {
                oldLines.subList(oldMidStart, oldMidEnd).joinToString("")
            } else {
                ""
            }

            for (i in newMidStart until newMidEnd) {
                val lineText = newLines[i]
                result[i] = when {
                    newMidEnd - newMidStart <= oldMidEnd - oldMidStart -> {
                        val oldIdx = (oldMidStart + (i - newMidStart)).coerceAtMost(normOld.lastIndex)
                        normOld[oldIdx]
                    }
                    lineText.isEmpty() && oldMidJoined.isNotEmpty() -> defaultValue
                    oldMidStart < oldMidEnd && (i - newMidStart) == 0 -> normOld[oldMidStart]
                    lineText.isNotEmpty() && oldMidStart < oldMidEnd -> midAnchor
                    else -> defaultValue
                }
            }
            return result
        }
    }
}
