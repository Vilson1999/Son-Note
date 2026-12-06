package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String = "",
    val body: String = "",
    val type: NoteType = NoteType.TEXT,
    val colorIndex: Int = 0,
    val isPinned: Boolean = false,
    val headingTextSizeSp: Int = DEFAULT_HEADING_TEXT_SIZE_SP,
    val textSizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
    val textAlignment: NoteTextAlignment = DEFAULT_HEADING_ALIGNMENT,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val contentBlocksJson: String = ""
)
