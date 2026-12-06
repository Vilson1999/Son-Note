package com.example.data.local

enum class NoteTextAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

val AVAILABLE_NOTE_TEXT_SIZES = (12..40 step 2).toList()
const val DEFAULT_HEADING_TEXT_SIZE_SP = 26
const val DEFAULT_NOTE_TEXT_SIZE_SP = 18
val DEFAULT_HEADING_ALIGNMENT = NoteTextAlignment.CENTER
