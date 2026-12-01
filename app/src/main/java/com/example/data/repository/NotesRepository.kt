package com.example.data.repository

import com.example.data.local.ChecklistItemEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTagCrossRef
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.NoteFilterType
import com.example.data.preferences.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NotesRepository(private val noteDao: NoteDao) {

    val allNotesFlow: Flow<List<NoteWithItems>> = noteDao.observeAllNotes()
    val allTagsFlow: Flow<List<TagEntity>> = noteDao.observeAllTags()

    fun observeFilteredNotes(
        sortOrder: SortOrder,
        filterType: NoteFilterType = NoteFilterType.ALL,
        selectedTagId: Long? = null
    ): Flow<List<NoteWithItems>> {
        return allNotesFlow.map { list ->
            val filtered = list.filter { entry ->
                val matchesType = when (filterType) {
                    NoteFilterType.ALL -> true
                    NoteFilterType.NOTES -> entry.note.type == NoteType.TEXT
                    NoteFilterType.CHECKLISTS -> entry.note.type == NoteType.CHECKLIST
                }
                val matchesTag = selectedTagId == null || entry.tags.any { it.id == selectedTagId }
                matchesType && matchesTag
            }

            filtered.sortedWith(
                compareByDescending<NoteWithItems> { it.note.isPinned }
                    .then(
                        when (sortOrder) {
                            SortOrder.UPDATED_DESC -> compareByDescending { it.note.updatedAt }
                            SortOrder.UPDATED_ASC -> compareBy { it.note.updatedAt }
                            SortOrder.CREATED_DESC -> compareByDescending { it.note.createdAt }
                            SortOrder.TITLE_ASC -> compareBy {
                                it.note.title.ifBlank { "\uFFFF" }.lowercase()
                            }
                        }
                    )
            )
        }
    }

    suspend fun getNoteWithItems(noteId: Long): NoteWithItems? {
        return noteDao.getNoteWithItems(noteId)
    }

    suspend fun saveNote(
        note: NoteEntity,
        items: List<ChecklistItemEntity>,
        tagIds: List<Long> = emptyList()
    ): Long {
        return noteDao.saveNoteWithItems(note, items, tagIds)
    }

    suspend fun togglePin(noteId: Long, currentlyPinned: Boolean) {
        noteDao.updatePinState(noteId = noteId, isPinned = !currentlyPinned)
    }

    suspend fun deleteNote(noteId: Long) {
        noteDao.deleteNoteById(noteId)
    }

    suspend fun deleteNotes(noteIds: Set<Long>) {
        if (noteIds.isNotEmpty()) {
            noteDao.deleteNotesByIds(noteIds.toList())
        }
    }

    // Tags / Labels
    suspend fun createTag(name: String, colorIndex: Int): Long {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return 0L
        return noteDao.insertTag(
            TagEntity(
                name = cleanName,
                colorIndex = colorIndex,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateTag(tag: TagEntity) {
        val cleanName = tag.name.trim()
        if (cleanName.isNotEmpty()) {
            noteDao.updateTag(tag.copy(name = cleanName))
        }
    }

    suspend fun deleteTag(tagId: Long) {
        noteDao.deleteTagById(tagId)
    }

    suspend fun setTagAssigned(noteId: Long, tagId: Long, assigned: Boolean) {
        if (assigned) {
            noteDao.insertNoteTagCrossRef(NoteTagCrossRef(noteId = noteId, tagId = tagId))
        } else {
            noteDao.deleteNoteTagCrossRef(noteId = noteId, tagId = tagId)
        }
    }
}
