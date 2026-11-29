package com.example

import android.app.Application
import com.example.data.backup.NoteBackupManager
import com.example.data.export.NoteExporter
import com.example.data.local.FolioDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.NotesRepository

class FolioApplication : Application() {
    val database: FolioDatabase by lazy { FolioDatabase.getInstance(this) }
    val notesRepository: NotesRepository by lazy { NotesRepository(database.noteDao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val backupManager: NoteBackupManager by lazy {
        NoteBackupManager(
            context = this,
            notesRepository = notesRepository,
            settingsRepository = settingsRepository
        )
    }
    val noteExporter: NoteExporter by lazy { NoteExporter(this) }
}
