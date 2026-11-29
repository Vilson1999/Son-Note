package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Transaction
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    suspend fun getNoteWithItems(noteId: Long): NoteWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Query("UPDATE notes SET isPinned = :isPinned WHERE id = :noteId")
    suspend fun updatePinState(noteId: Long, isPinned: Boolean)

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :noteId")
    suspend fun assignNoteToFolder(noteId: Long, folderId: Long?, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklistItems(items: List<ChecklistItemEntity>)

    @Query("DELETE FROM checklist_items WHERE noteId = :noteId")
    suspend fun deleteChecklistItemsForNote(noteId: Long)

    // Folder / Category Queries
    @Query("SELECT * FROM folders ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :folderId LIMIT 1")
    suspend fun getFolderById(folderId: Long): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("UPDATE notes SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromNotes(folderId: Long)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderRecord(folderId: Long)

    @Transaction
    suspend fun deleteFolderById(folderId: Long) {
        clearFolderFromNotes(folderId)
        deleteFolderRecord(folderId)
    }

    // Tag & Label Queries
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id IN (:tagIds)")
    suspend fun getTagsByIds(tagIds: List<Long>): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: TagEntity): Long

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTagById(tagId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteTagCrossRefs(refs: List<NoteTagCrossRef>)

    @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId")
    suspend fun deleteTagsForNote(noteId: Long)

    @Transaction
    suspend fun saveNoteWithItems(
        note: NoteEntity,
        items: List<ChecklistItemEntity>,
        tagIds: List<Long> = emptyList()
    ): Long {
        val validFolderId = note.folderId?.let { id ->
            if (getFolderById(id) != null) id else null
        }
        val normalizedNote = note.copy(folderId = validFolderId)

        val persistedNoteId = if (normalizedNote.id == 0L) {
            insertNote(normalizedNote)
        } else {
            updateNote(normalizedNote)
            normalizedNote.id
        }

        deleteChecklistItemsForNote(persistedNoteId)
        if (items.isNotEmpty()) {
            val mappedItems = items.mapIndexed { index, item ->
                item.copy(
                    id = 0L,
                    noteId = persistedNoteId,
                    sortOrder = index
                )
            }
            insertChecklistItems(mappedItems)
        }

        deleteTagsForNote(persistedNoteId)
        if (tagIds.isNotEmpty()) {
            val existingValidIds = getTagsByIds(tagIds).map { it.id }
            if (existingValidIds.isNotEmpty()) {
                insertNoteTagCrossRefs(
                    existingValidIds.distinct().map { tagId ->
                        NoteTagCrossRef(noteId = persistedNoteId, tagId = tagId)
                    }
                )
            }
        }
        return persistedNoteId
    }
}
