package com.example.data.repository

import com.example.data.local.ChecklistItemEntity
import com.example.data.local.FolderEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.FolderFilter
import com.example.data.preferences.NoteFilterType
import com.example.data.preferences.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NotesRepository(private val noteDao: NoteDao) {

    val allNotesFlow: Flow<List<NoteWithItems>> = noteDao.observeAllNotes()
    val allTagsFlow: Flow<List<TagEntity>> = noteDao.observeAllTags()
    val allFoldersFlow: Flow<List<FolderEntity>> = noteDao.observeAllFolders()

    fun observeFilteredNotes(
        query: String,
        sortOrder: SortOrder,
        filterType: NoteFilterType,
        selectedTagId: Long? = null,
        folderFilter: FolderFilter = FolderFilter.All
    ): Flow<List<NoteWithItems>> {
        val trimmedQuery = query.trim().lowercase()
        return allNotesFlow.map { list ->
            val filtered = list.filter { entry ->
                val matchesFolder = when (folderFilter) {
                    FolderFilter.All -> true
                    FolderFilter.Unfiled -> entry.note.folderId == null
                    is FolderFilter.Folder -> entry.note.folderId == folderFilter.folderId
                }
                if (!matchesFolder) return@filter false

                val matchesType = when (filterType) {
                    NoteFilterType.ALL -> true
                    NoteFilterType.TEXT -> entry.note.type == NoteType.TEXT
                    NoteFilterType.CHECKLIST -> entry.note.type == NoteType.CHECKLIST
                }
                if (!matchesType) return@filter false

                if (selectedTagId != null && entry.tags.none { it.id == selectedTagId }) {
                    return@filter false
                }

                if (trimmedQuery.isEmpty()) return@filter true

                entry.note.title.lowercase().contains(trimmedQuery) ||
                    entry.note.body.lowercase().contains(trimmedQuery) ||
                    entry.items.any { it.text.lowercase().contains(trimmedQuery) } ||
                    entry.tags.any { it.name.lowercase().contains(trimmedQuery) } ||
                    (entry.folder?.name?.lowercase()?.contains(trimmedQuery) == true)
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

    suspend fun moveNoteToFolder(noteId: Long, folderId: Long?) {
        noteDao.assignNoteToFolder(
            noteId = noteId,
            folderId = folderId,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteNote(noteId: Long) {
        noteDao.deleteNoteById(noteId)
    }

    // Folders / Categories
    suspend fun createFolder(
        name: String,
        iconKey: String = "folder",
        colorIndex: Int = 0
    ): Long {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return 0L
        return noteDao.insertFolder(
            FolderEntity(
                name = cleanName,
                iconKey = iconKey,
                colorIndex = colorIndex,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateFolder(folder: FolderEntity) {
        val cleanName = folder.name.trim()
        if (cleanName.isNotEmpty()) {
            noteDao.updateFolder(folder.copy(name = cleanName))
        }
    }

    suspend fun deleteFolder(folderId: Long) {
        noteDao.deleteFolderById(folderId)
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
}
