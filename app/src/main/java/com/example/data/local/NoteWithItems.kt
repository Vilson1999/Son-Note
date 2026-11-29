package com.example.data.local

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class NoteWithItems(
    @Embedded val note: NoteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "noteId"
    )
    val items: List<ChecklistItemEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = NoteTagCrossRef::class,
            parentColumn = "noteId",
            entityColumn = "tagId"
        )
    )
    val tags: List<TagEntity> = emptyList(),
    @Relation(
        parentColumn = "folderId",
        entityColumn = "id"
    )
    val folder: FolderEntity? = null
) {
    val sortedItems: List<ChecklistItemEntity>
        get() = items.sortedWith(
            compareBy<ChecklistItemEntity> { it.isChecked }.thenBy { it.sortOrder }
        )

    val sortedTags: List<TagEntity>
        get() = tags.sortedBy { it.name.lowercase() }

    val checkedCount: Int
        get() = items.count { it.isChecked }
}
