package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.NoteBackupManager
import com.example.data.backup.RestoreResult
import com.example.data.export.ExportFormat
import com.example.data.export.NoteExporter
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.FolioDatabase
import com.example.data.local.NoteEntity
import com.example.data.local.NoteType
import com.example.data.preferences.NoteFilterType
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.SortOrder
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FolioNotesTest {

    private lateinit var context: Context
    private lateinit var db: FolioDatabase
    private lateinit var repository: NotesRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = NotesRepository(db.noteDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `manifest declares zero internet or notification permissions`() {
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = packageInfo.requestedPermissions?.toList().orEmpty()
        assertFalse(permissions.contains(android.Manifest.permission.INTERNET))
        assertFalse(permissions.contains(android.Manifest.permission.ACCESS_NETWORK_STATE))
        assertFalse(permissions.contains("android.permission.POST_NOTIFICATIONS"))
    }

    @Test
    fun `save normal note and tick list note sorted by date`() = runTest {
        val olderNoteId = repository.saveNote(
            note = NoteEntity(
                title = "Morning Journal",
                body = "Quiet coffee and planning.",
                type = NoteType.TEXT,
                createdAt = 1000L,
                updatedAt = 1000L
            ),
            items = emptyList()
        )
        val newerChecklistId = repository.saveNote(
            note = NoteEntity(
                title = "Groceries",
                type = NoteType.CHECKLIST,
                createdAt = 2000L,
                updatedAt = 2000L
            ),
            items = listOf(
                ChecklistItemEntity(text = "Oat milk", isChecked = false),
                ChecklistItemEntity(text = "Sourdough", isChecked = true)
            )
        )

        val sortedNewest = repository.observeFilteredNotes(
            sortOrder = SortOrder.UPDATED_DESC,
            filterType = NoteFilterType.ALL
        ).first()

        assertEquals(2, sortedNewest.size)
        assertEquals(newerChecklistId, sortedNewest[0].note.id)
        assertEquals(olderNoteId, sortedNewest[1].note.id)
        assertEquals(1, sortedNewest[0].checkedCount)
    }

    @Test
    fun `assign colored tags and filter by tag`() = runTest {
        val workTagId = repository.createTag(name = "Work", colorIndex = 2)
        val personalTagId = repository.createTag(name = "Personal", colorIndex = 1)

        val workNoteId = repository.saveNote(
            note = NoteEntity(
                title = "Sprint Notes",
                body = "Review API design",
                type = NoteType.TEXT
            ),
            items = emptyList(),
            tagIds = listOf(workTagId)
        )
        repository.saveNote(
            note = NoteEntity(
                title = "Grocery Run",
                type = NoteType.CHECKLIST
            ),
            items = listOf(ChecklistItemEntity(text = "Apples", isChecked = false)),
            tagIds = listOf(personalTagId)
        )

        val workFiltered = repository.observeFilteredNotes(
            sortOrder = SortOrder.UPDATED_DESC,
            filterType = NoteFilterType.ALL,
            selectedTagId = workTagId
        ).first()

        assertEquals(1, workFiltered.size)
        assertEquals(workNoteId, workFiltered.first().note.id)
        assertEquals(listOf("Work"), workFiltered.first().tags.map { it.name })

        repository.deleteTag(workTagId)
        val afterTagDelete = repository.getNoteWithItems(workNoteId)
        assertTrue(afterTagDelete != null)
        assertTrue(afterTagDelete!!.tags.isEmpty())
    }

    @Test
    fun `backup json serialization and restore roundtrip preserves notes checklists and tags`() = runTest {
        val tagId = repository.createTag(name = "Travel", colorIndex = 5)
        repository.saveNote(
            note = NoteEntity(
                title = "Packing List",
                type = NoteType.CHECKLIST,
                isPinned = true,
                createdAt = 5000L,
                updatedAt = 6000L
            ),
            items = listOf(
                ChecklistItemEntity(text = "Passport", isChecked = true, sortOrder = 0),
                ChecklistItemEntity(text = "Charger", isChecked = false, sortOrder = 1)
            ),
            tagIds = listOf(tagId)
        )

        val notesBefore = repository.allNotesFlow.first()
        val tagsBefore = repository.allTagsFlow.first()
        val json = NoteBackupManager.serializeBackupJson(notesBefore, tagsBefore)

        // Restore into a fresh database
        val freshDb = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val freshRepo = NotesRepository(freshDb.noteDao())
        val freshSettings = SettingsRepository(context)
        val backupManager = NoteBackupManager(context, freshRepo, freshSettings)

        val restoreResult = backupManager.restoreFromJsonString(json)
        assertTrue(restoreResult is RestoreResult.Success)
        val success = restoreResult as RestoreResult.Success
        assertEquals(1, success.restoredNotes)
        assertEquals(1, success.restoredTags)

        val restoredNotes = freshRepo.allNotesFlow.first()
        assertEquals(1, restoredNotes.size)
        assertEquals("Packing List", restoredNotes.first().note.title)
        assertEquals(2, restoredNotes.first().items.size)
        assertEquals(listOf("Travel"), restoredNotes.first().tags.map { it.name })
        freshDb.close()
    }

    @Test
    fun `export renders valid plain text pdf and png image outputs`() = runTest {
        val tagId = repository.createTag(name = "Urgent", colorIndex = 0)
        val noteId = repository.saveNote(
            note = NoteEntity(
                title = "Launch Checklist",
                type = NoteType.CHECKLIST,
                colorIndex = 1
            ),
            items = listOf(
                ChecklistItemEntity(text = "Verify offline export", isChecked = false, sortOrder = 0),
                ChecklistItemEntity(text = "Finalize app icon", isChecked = true, sortOrder = 1)
            ),
            tagIds = listOf(tagId)
        )

        val loaded = repository.getNoteWithItems(noteId)!!

        // Plain Text (checklist items only, heading belongs in filename)
        val plainText = NoteExporter.formatAsPlainText(loaded)
        assertFalse(plainText.contains("Launch Checklist"))
        assertFalse(plainText.contains("Labels: Urgent"))
        assertTrue(plainText.contains("[ ] Verify offline export"))
        assertTrue(plainText.contains("[x] Finalize app icon"))

        // PDF
        val pdfBytes = NoteExporter.renderPdfBytes(loaded)
        assertTrue(pdfBytes.size > 100)
        val pdfHeader = String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII)
        assertEquals("%PDF-", pdfHeader)

        // PNG Image
        val pngBytes = NoteExporter.renderImageBytes(loaded, isDark = false)
        assertTrue(pngBytes.size > 100)
        assertEquals(0x89.toByte(), pngBytes[0])
        assertEquals(0x50.toByte(), pngBytes[1]) // 'P'
        assertEquals(0x4E.toByte(), pngBytes[2]) // 'N'
        assertEquals(0x47.toByte(), pngBytes[3]) // 'G'

        // Filename suggestion
        assertEquals(
            "Launch Checklist.pdf",
            NoteExporter.buildSuggestedFileName(loaded, ExportFormat.PDF)
        )
        assertEquals(
            "Launch Checklist.txt",
            NoteExporter.buildSuggestedFileName(loaded, ExportFormat.TEXT)
        )
    }

    @Test
    fun `completed checklist items move below uncompleted items`() = runTest {
        val noteId = repository.saveNote(
            note = NoteEntity(
                title = "Daily Tasks",
                type = NoteType.CHECKLIST
            ),
            items = listOf(
                ChecklistItemEntity(text = "Done task", isChecked = true, sortOrder = 0),
                ChecklistItemEntity(text = "Pending task", isChecked = false, sortOrder = 1)
            )
        )

        val loaded = repository.getNoteWithItems(noteId)!!
        assertEquals(listOf("Pending task", "Done task"), loaded.sortedItems.map { it.text })
    }

    @Test
    fun `pinned notes stay at top regardless of creation date or sort order`() = runTest {
        val oldestId = repository.saveNote(
            note = NoteEntity(
                title = "Alpha Old Important",
                body = "Pin me",
                type = NoteType.TEXT,
                isPinned = false,
                createdAt = 100L,
                updatedAt = 100L
            ),
            items = emptyList()
        )
        val middleId = repository.saveNote(
            note = NoteEntity(
                title = "Beta Recent",
                body = "Normal note",
                type = NoteType.TEXT,
                isPinned = false,
                createdAt = 5000L,
                updatedAt = 5000L
            ),
            items = emptyList()
        )
        val newestId = repository.saveNote(
            note = NoteEntity(
                title = "Gamma Newest",
                body = "Latest note",
                type = NoteType.TEXT,
                isPinned = false,
                createdAt = 9000L,
                updatedAt = 9000L
            ),
            items = emptyList()
        )

        // Pin the oldest note
        repository.togglePin(noteId = oldestId, currentlyPinned = false)

        SortOrder.entries.forEach { order ->
            val sorted = repository.observeFilteredNotes(
                sortOrder = order,
                filterType = NoteFilterType.ALL
            ).first()

            assertEquals(3, sorted.size)
            assertEquals("Pinned note should stay first for $order", oldestId, sorted[0].note.id)
            assertTrue(sorted[0].note.isPinned)
            assertTrue(sorted[1].note.id == middleId || sorted[1].note.id == newestId)
        }
    }

    @Test
    fun `batch delete removes only selected notes`() = runTest {
        val id1 = repository.saveNote(
            note = NoteEntity(title = "Keep Note", body = "Stay", type = NoteType.TEXT),
            items = emptyList()
        )
        val id2 = repository.saveNote(
            note = NoteEntity(title = "Delete One", body = "Remove", type = NoteType.TEXT),
            items = emptyList()
        )
        val id3 = repository.saveNote(
            note = NoteEntity(title = "Delete Two", type = NoteType.CHECKLIST),
            items = listOf(ChecklistItemEntity(text = "Task", isChecked = false))
        )

        repository.deleteNotes(setOf(id2, id3))

        val remaining = repository.allNotesFlow.first()
        assertEquals(1, remaining.size)
        assertEquals(id1, remaining.first().note.id)
    }

    @Test
    fun `parsePlainTextNote and importPlainTextFiles auto-add previous notes without duplicates`() = runTest {
        val freshDb = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val freshRepo = NotesRepository(freshDb.noteDao())
        val freshSettings = SettingsRepository(context)
        val backupManager = NoteBackupManager(context, freshRepo, freshSettings)

        val checklistText = """
            Weekend Errands
            ===============
            Edited: Dec 1, 2026
            Labels: Home, Personal

            [ ] Pick up coffee beans
            [x] Mail package
        """.trimIndent()

        val rawPlainText = "Call Alex at 4 PM about design review."

        val firstImport = backupManager.importPlainTextFiles(
            listOf(
                "Weekend Errands.txt" to checklistText,
                "Quick_Reminder.txt" to rawPlainText
            )
        ) as RestoreResult.Success

        assertEquals(2, firstImport.restoredNotes)
        assertEquals(2, firstImport.restoredTags)

        val savedNotes = freshRepo.allNotesFlow.first()
        assertEquals(2, savedNotes.size)
        val checklist = savedNotes.first { it.note.type == NoteType.CHECKLIST }
        assertEquals("Weekend Errands", checklist.note.title)
        assertEquals(2, checklist.items.size)
        assertEquals(listOf("Home", "Personal"), checklist.tags.map { it.name })

        val plainNote = savedNotes.first { it.note.type == NoteType.TEXT }
        assertEquals("Quick Reminder", plainNote.note.title)
        assertEquals(rawPlainText, plainNote.note.body)

        // Second scan of the same folder files should not duplicate existing notes
        val secondImport = backupManager.importPlainTextFiles(
            listOf(
                "Weekend Errands.txt" to checklistText,
                "Quick_Reminder.txt" to rawPlainText
            )
        ) as RestoreResult.Success
        assertEquals(0, secondImport.restoredNotes)
        assertEquals(2, freshRepo.allNotesFlow.first().size)
        freshDb.close()
    }

    @Test
    fun `appearance toggles default to true and persist changes`() = runTest {
        val settingsRepo = SettingsRepository(context)
        val initial = settingsRepo.settingsFlow.first()
        assertTrue(initial.materialDesignUiEnabled)
        assertTrue(initial.materialDesignThemeEnabled)
        assertTrue(initial.waterDropUiEnabled)

        settingsRepo.setMaterialDesignUiEnabled(false)
        settingsRepo.setMaterialDesignThemeEnabled(false)
        settingsRepo.setWaterDropUiEnabled(false)
        val disabled = settingsRepo.settingsFlow.first()
        assertFalse(disabled.materialDesignUiEnabled)
        assertFalse(disabled.materialDesignThemeEnabled)
        assertFalse(disabled.waterDropUiEnabled)

        settingsRepo.setMaterialDesignUiEnabled(true)
        settingsRepo.setMaterialDesignThemeEnabled(true)
        settingsRepo.setWaterDropUiEnabled(true)
        val reEnabled = settingsRepo.settingsFlow.first()
        assertTrue(reEnabled.materialDesignUiEnabled)
        assertTrue(reEnabled.materialDesignThemeEnabled)
        assertTrue(reEnabled.waterDropUiEnabled)
    }

    @Test
    fun `backup json roundtrip preserves saved settings`() = runTest {
        val customSettings = com.example.data.preferences.AppSettings(
            themeMode = com.example.data.preferences.ThemeMode.DARK,
            viewMode = com.example.data.preferences.ViewMode.GRID,
            sortOrder = SortOrder.TITLE_ASC,
            gridRows = 3,
            gridColumns = 3,
            materialDesignUiEnabled = false,
            materialDesignThemeEnabled = false,
            waterDropUiEnabled = false
        )

        val json = NoteBackupManager.serializeBackupJson(
            notes = emptyList(),
            tags = emptyList(),
            exportedAt = 123456L,
            settings = customSettings
        )
        val parsed = NoteBackupManager.parseBackupJson(json)
        val restored = parsed.settings!!

        assertEquals(com.example.data.preferences.ThemeMode.DARK, restored.themeMode)
        assertEquals(com.example.data.preferences.ViewMode.GRID, restored.viewMode)
        assertEquals(SortOrder.TITLE_ASC, restored.sortOrder)
        assertEquals(3, restored.gridRows)
        assertEquals(3, restored.gridColumns)
        assertFalse(restored.materialDesignUiEnabled)
        assertFalse(restored.materialDesignThemeEnabled)
        assertFalse(restored.waterDropUiEnabled)
    }

    @Test
    fun `importSharedPlainText imports new note once and opens existing duplicate without creating copy`() = runTest {
        val freshDb = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val freshRepo = NotesRepository(freshDb.noteDao())
        val freshSettings = SettingsRepository(context)
        val backupManager = NoteBackupManager(context, freshRepo, freshSettings)

        val firstId = backupManager.importSharedPlainText(
            subject = "Meeting Notes",
            body = "Confirm release signing and swipe refresh."
        ).getOrThrow()

        val duplicateId = backupManager.importSharedPlainText(
            subject = "Meeting Notes",
            body = "Confirm release signing and swipe refresh."
        ).getOrThrow()

        assertEquals(firstId, duplicateId)
        val allNotes = freshRepo.allNotesFlow.first()
        assertEquals(1, allNotes.size)
        assertEquals("Meeting Notes", allNotes.first().note.title)
        freshDb.close()
    }

    @Test
    fun `formatStorageLocationPath formats internal and SD card external paths with slashes`() {
        assertEquals(
            "internal/download/Son Note",
            NoteBackupManager.formatStorageLocationPath(null, "")
        )

        assertEquals(
            "internal/download/Son Note",
            NoteBackupManager.formatStorageLocationPath(
                "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FSon%20Note",
                "Son Note"
            )
        )

        assertEquals(
            "external",
            NoteBackupManager.formatStorageLocationPath(
                "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3A",
                "SD card"
            )
        )

        assertEquals(
            "external/download/Son Note",
            NoteBackupManager.formatStorageLocationPath(
                "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3ADownload%2FSon%20Note",
                "Son Note"
            )
        )

        assertEquals(
            "external/Notes/Personal",
            NoteBackupManager.formatStorageLocationPath(
                "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3ANotes%2FPersonal",
                "Personal"
            )
        )
    }

    @Test
    fun `importExternalTextUri opens text file in editor with filename as heading and body as note text`() = runTest {
        val freshDb = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val freshRepo = NotesRepository(freshDb.noteDao())
        val freshSettings = SettingsRepository(context)
        val backupManager = NoteBackupManager(context, freshRepo, freshSettings)

        val tempDir = java.io.File(context.cacheDir, "external_txt_test").apply { mkdirs() }
        val sampleFile = java.io.File(tempDir, "Project_Brief.txt")
        sampleFile.writeText("[ ] This should stay plain text\nLine two notes.", Charsets.UTF_8)
        val emptyFile = java.io.File(tempDir, "Blank Draft.TXT")
        emptyFile.writeText("", Charsets.UTF_8)

        val importedId = backupManager.importExternalTextUri(android.net.Uri.fromFile(sampleFile)).getOrThrow()
        val emptyId = backupManager.importExternalTextUri(android.net.Uri.fromFile(emptyFile)).getOrThrow()

        val imported = freshRepo.getNoteWithItems(importedId)!!
        assertEquals(NoteType.TEXT, imported.note.type)
        assertEquals("Project_Brief", imported.note.title)
        assertEquals("[ ] This should stay plain text\nLine two notes.", imported.note.body)

        val blankImported = freshRepo.getNoteWithItems(emptyId)!!
        assertEquals(NoteType.TEXT, blankImported.note.type)
        assertEquals("Blank Draft", blankImported.note.title)
        assertEquals("", blankImported.note.body)

        // Exporting saved note uses heading as filename and omits heading inside .txt content
        assertEquals("Project_Brief.txt", NoteExporter.buildSuggestedFileName(imported, ExportFormat.TEXT))
        assertEquals("[ ] This should stay plain text\nLine two notes.", NoteExporter.formatAsPlainText(imported))

        tempDir.deleteRecursively()
        freshDb.close()
    }

    @Test
    fun `includeHeading option controls heading in text pdf and image exports while preserving heading filenames`() = runTest {
        val noteId = repository.saveNote(
            note = NoteEntity(
                title = "Release Roadmap",
                body = "Ship v1.0.2 with offline notes.",
                type = NoteType.TEXT
            ),
            items = emptyList()
        )
        val loaded = repository.getNoteWithItems(noteId)!!

        // Filenames always default to heading across PDF, IMAGE, TEXT
        assertEquals("Release Roadmap.pdf", NoteExporter.buildSuggestedFileName(loaded, ExportFormat.PDF))
        assertEquals("Release Roadmap.png", NoteExporter.buildSuggestedFileName(loaded, ExportFormat.IMAGE))
        assertEquals("Release Roadmap.txt", NoteExporter.buildSuggestedFileName(loaded, ExportFormat.TEXT))

        // Plain text includes heading at top only when includeHeading = true
        val txtWithHeading = NoteExporter.formatAsPlainText(loaded, includeHeading = true)
        assertTrue(txtWithHeading.startsWith("Release Roadmap"))
        assertTrue(txtWithHeading.contains("Ship v1.0.2 with offline notes."))

        val txtWithoutHeading = NoteExporter.formatAsPlainText(loaded, includeHeading = false)
        assertFalse(txtWithoutHeading.contains("Release Roadmap"))
        assertEquals("Ship v1.0.2 with offline notes.", txtWithoutHeading)

        // PDF & PNG produce valid outputs for both includeHeading = true and false
        val pdfWithHeading = NoteExporter.renderPdfBytes(loaded, includeHeading = true)
        val pdfWithoutHeading = NoteExporter.renderPdfBytes(loaded, includeHeading = false)
        assertTrue(pdfWithHeading.size > 100 && pdfWithoutHeading.size > 100)
        assertEquals("%PDF-", String(pdfWithoutHeading.copyOfRange(0, 5), Charsets.US_ASCII))

        val imgWithHeading = NoteExporter.renderImageBytes(loaded, isDark = false, includeHeading = true)
        val imgWithoutHeading = NoteExporter.renderImageBytes(loaded, isDark = false, includeHeading = false)
        assertTrue(imgWithHeading.size > 100 && imgWithoutHeading.size > 100)
    }

    @Test
    fun `default heading size is 26 centered and note or tick text size is 18 left aligned`() = runTest {
        val defaultTextNote = NoteEntity(title = "Text", body = "Body", type = NoteType.TEXT)
        val defaultChecklist = NoteEntity(title = "Ticks", type = NoteType.CHECKLIST)

        assertEquals(26, defaultTextNote.headingTextSizeSp)
        assertEquals(18, defaultTextNote.textSizeSp)
        assertEquals(com.example.data.local.NoteTextAlignment.CENTER, defaultTextNote.textAlignment)
        assertEquals(26, defaultChecklist.headingTextSizeSp)
        assertEquals(18, defaultChecklist.textSizeSp)
        assertEquals(com.example.data.local.NoteTextAlignment.CENTER, defaultChecklist.textAlignment)
        assertTrue(com.example.data.local.AVAILABLE_NOTE_TEXT_SIZES.contains(26))
        assertTrue(com.example.data.local.AVAILABLE_NOTE_TEXT_SIZES.contains(18))

        val settingsRepo = SettingsRepository(context)
        val editorVm = com.example.ui.editor.NoteEditorViewModel(
            initialNoteId = 0L,
            initialNoteType = NoteType.TEXT,
            notesRepository = repository,
            settingsRepository = settingsRepo
        )
        assertEquals(26, editorVm.uiState.value.headingTextSizeSp)
        assertEquals(com.example.data.local.NoteTextAlignment.CENTER, editorVm.uiState.value.headingAlignment)
        assertEquals(18, editorVm.uiState.value.activeBodyTextSizeSp())
        assertEquals(com.example.data.local.NoteTextAlignment.LEFT, editorVm.uiState.value.activeBodyAlignment())
    }

    @Test
    fun `per paragraph and per row text size only updates active row leaving others unchanged`() = runTest {
        val settingsRepo = SettingsRepository(context)
        val viewModel = com.example.ui.editor.NoteEditorViewModel(
            initialNoteId = 0L,
            initialNoteType = NoteType.TEXT,
            notesRepository = repository,
            settingsRepository = settingsRepo
        )

        val textKey = viewModel.uiState.value.blocks.first().localKey
        val threeParagraphs = "First line\nSecond line\nThird line"
        // Place cursor inside "Second line" (offset 14)
        viewModel.onTextBlockChanged(
            localKey = textKey,
            newText = threeParagraphs,
            selectionStart = 14,
            selectionEnd = 14
        )
        viewModel.setBodyTextSizeSp(26)

        val afterResize = viewModel.uiState.value.blocks.first() as com.example.ui.editor.EditableBlock.TextBlock
        assertEquals(listOf(18, 26, 18), afterResize.normalizedParagraphSizes())
        assertEquals(26, viewModel.uiState.value.activeBodyTextSizeSp())

        // Moving cursor to first paragraph shows 18 as active size without touching paragraph 2
        viewModel.onTextBlockChanged(
            localKey = textKey,
            newText = threeParagraphs,
            selectionStart = 2,
            selectionEnd = 2
        )
        assertEquals(18, viewModel.uiState.value.activeBodyTextSizeSp())
        assertEquals(listOf(18, 26, 18), (viewModel.uiState.value.blocks.first() as com.example.ui.editor.EditableBlock.TextBlock).normalizedParagraphSizes())

        // Convert all to ticks, resize only the second tick row
        viewModel.convertAll()
        val ticks = viewModel.uiState.value.blocks.filterIsInstance<com.example.ui.editor.EditableBlock.TickBlock>()
        assertEquals(3, ticks.size)
        assertEquals(listOf(18, 26, 18), ticks.map { it.textSizeSp })

        viewModel.setActiveBlock(ticks[0].localKey)
        viewModel.setBodyTextSizeSp(14)
        val updatedTicks = viewModel.uiState.value.blocks.filterIsInstance<com.example.ui.editor.EditableBlock.TickBlock>()
        assertEquals(listOf(14, 26, 18), updatedTicks.map { it.textSizeSp })
    }

    @Test
    fun `convertSelected converts only cursor row and convertAll converts everything`() = runTest {
        val settingsRepo = SettingsRepository(context)
        val viewModel = com.example.ui.editor.NoteEditorViewModel(
            initialNoteId = 0L,
            initialNoteType = NoteType.TEXT,
            notesRepository = repository,
            settingsRepository = settingsRepo
        )

        val initialKey = viewModel.uiState.value.blocks.first().localKey
        val body = "Intro note\nBuy milk\nOutro note"
        // Cursor sits inside "Buy milk"
        viewModel.onTextBlockChanged(
            localKey = initialKey,
            newText = body,
            selectionStart = 13,
            selectionEnd = 13
        )
        viewModel.convertSelected()

        val mixedBlocks = viewModel.uiState.value.blocks
        assertEquals(3, mixedBlocks.size)
        assertTrue(mixedBlocks[0] is com.example.ui.editor.EditableBlock.TextBlock)
        assertEquals("Intro note", (mixedBlocks[0] as com.example.ui.editor.EditableBlock.TextBlock).text)
        assertTrue(mixedBlocks[1] is com.example.ui.editor.EditableBlock.TickBlock)
        assertEquals("Buy milk", (mixedBlocks[1] as com.example.ui.editor.EditableBlock.TickBlock).text)
        assertTrue(mixedBlocks[2] is com.example.ui.editor.EditableBlock.TextBlock)
        assertEquals("Outro note", (mixedBlocks[2] as com.example.ui.editor.EditableBlock.TextBlock).text)

        // Converting the selected tick row back merges adjacent TextBlocks cleanly
        viewModel.setActiveBlock(mixedBlocks[1].localKey)
        viewModel.convertSelected()
        val reMerged = viewModel.uiState.value.blocks
        assertEquals(1, reMerged.size)
        assertEquals(body, (reMerged.first() as com.example.ui.editor.EditableBlock.TextBlock).text)

        // ConvertSelected on "Buy milk", save, and verify mixed backup + export
        val mergedKey = reMerged.first().localKey
        viewModel.onTextBlockChanged(mergedKey, body, 13, 13)
        viewModel.convertSelected()
        viewModel.onTitleChange("Mixed Note")
        viewModel.saveAndAwait()

        val savedId = viewModel.uiState.value.noteId
        assertTrue(savedId > 0L)
        val persisted = repository.getNoteWithItems(savedId)!!
        val decoded = com.example.data.local.NoteContentCodec.resolveBlocks(persisted)
        assertEquals(3, decoded.size)
        assertEquals(com.example.data.local.ContentBlockKind.TICK, decoded[1].kind)

        val plainOut = NoteExporter.formatAsPlainText(persisted, includeHeading = false)
        assertTrue(plainOut.contains("Intro note"))
        assertTrue(plainOut.contains("[ ] Buy milk"))
        assertTrue(plainOut.contains("Outro note"))
        assertTrue(NoteExporter.renderPdfBytes(persisted).size > 100)
        assertTrue(NoteExporter.renderImageBytes(persisted, isDark = false).size > 100)

        val backupJson = NoteBackupManager.serializeBackupJson(listOf(persisted), emptyList())
        assertTrue(backupJson.contains("contentBlocksJson"))
    }

    @Test
    fun `heading note paragraphs and tick rows align independently and persist`() = runTest {
        val settingsRepo = SettingsRepository(context)
        val viewModel = com.example.ui.editor.NoteEditorViewModel(
            initialNoteId = 0L,
            initialNoteType = NoteType.TEXT,
            notesRepository = repository,
            settingsRepository = settingsRepo
        )

        viewModel.onTitleChange("Centered Title")
        viewModel.setHeadingAlignment(com.example.data.local.NoteTextAlignment.CENTER)

        val textKey = viewModel.uiState.value.blocks.first().localKey
        val body = "Left line\nRight line\nCenter tick line"
        // Put cursor inside "Right line" (offset 12)
        viewModel.onTextBlockChanged(textKey, body, 12, 12)
        viewModel.setBodyAlignment(com.example.data.local.NoteTextAlignment.RIGHT)

        val tbAfterRight = viewModel.uiState.value.blocks.first() as com.example.ui.editor.EditableBlock.TextBlock
        assertEquals(com.example.data.local.NoteTextAlignment.CENTER, viewModel.uiState.value.headingAlignment)
        assertEquals(
            listOf(
                com.example.data.local.NoteTextAlignment.LEFT,
                com.example.data.local.NoteTextAlignment.RIGHT,
                com.example.data.local.NoteTextAlignment.LEFT
            ),
            tbAfterRight.normalizedParagraphAlignments()
        )

        // Convert line 3 ("Center tick line") to TickBlock and align it Center independently
        viewModel.onTextBlockChanged(textKey, body, 25, 25)
        viewModel.convertSelected()
        viewModel.setBodyAlignment(com.example.data.local.NoteTextAlignment.CENTER)
        viewModel.saveAndAwait()

        val savedId = viewModel.uiState.value.noteId
        val reloaded = repository.getNoteWithItems(savedId)!!
        assertEquals(com.example.data.local.NoteTextAlignment.CENTER, reloaded.note.textAlignment)

        val blocks = com.example.data.local.NoteContentCodec.resolveBlocks(reloaded)
        assertEquals(2, blocks.size)
        assertEquals(
            listOf(
                com.example.data.local.NoteTextAlignment.LEFT,
                com.example.data.local.NoteTextAlignment.RIGHT
            ),
            blocks[0].normalizedParagraphAlignments()
        )
        assertEquals(com.example.data.local.NoteTextAlignment.CENTER, blocks[1].alignment)
    }

    @Test
    fun `deleted notes are never auto-restored from stale json or plain txt backups`() = runTest {
        val settingsRepo = SettingsRepository(context)
        val backupManager = NoteBackupManager(context, repository, settingsRepo)

        val id1 = repository.saveNote(
            note = NoteEntity(
                title = "Temporary Secret",
                body = "Do not come back",
                type = NoteType.TEXT,
                createdAt = 10_000L,
                updatedAt = 10_000L
            ),
            items = emptyList()
        )
        val id2 = repository.saveNote(
            note = NoteEntity(
                title = "Keep Me",
                body = "Permanent content",
                type = NoteType.TEXT,
                createdAt = 20_000L,
                updatedAt = 20_000L
            ),
            items = emptyList()
        )

        val beforeAll = repository.allNotesFlow.first()
        val staleBackupJson = NoteBackupManager.serializeBackupJson(beforeAll, emptyList())
        val note1Entry = repository.getNoteWithItems(id1)!!
        val note1FileName = NoteExporter.buildSuggestedFileName(note1Entry, com.example.data.export.ExportFormat.TEXT)
        val note1PlainText = NoteExporter.formatAsPlainText(note1Entry)

        // Verify managedTxtFiles metadata is included and parsed cleanly
        val parsed = NoteBackupManager.parseBackupJson(staleBackupJson)
        assertTrue(parsed.managedTxtFiles.contains(note1FileName.lowercase()))

        // Delete note 1 through NotesListViewModel
        val listViewModel = com.example.ui.notes.NotesListViewModel(
            notesRepository = repository,
            settingsRepository = settingsRepo,
            backupManager = backupManager
        )
        listViewModel.deleteNote(id1)
        backupManager.awaitPendingLocalFlushes()

        assertEquals(listOf(id2), repository.allNotesFlow.first().map { it.note.id })

        // Even if stale backup JSON or stale plain-text .txt file still exists on disk and scans run,
        // the deleted note must NOT be auto-restored.
        val jsonRestore = backupManager.restoreFromJsonString(staleBackupJson) as RestoreResult.Success
        assertEquals(0, jsonRestore.restoredNotes)

        val txtRestore = backupManager.importPlainTextFiles(
            listOf(note1FileName to note1PlainText)
        ) as RestoreResult.Success
        assertEquals(0, txtRestore.restoredNotes)

        // Also simulate an "Include Heading" text export sitting in the folder for the deleted note
        val txtRestoreWithHeading = backupManager.importPlainTextFiles(
            listOf(
                note1FileName to NoteExporter.formatAsPlainText(
                    note1Entry,
                    includeHeading = true
                )
            )
        ) as RestoreResult.Success
        assertEquals(0, txtRestoreWithHeading.restoredNotes)

        // Pull-to-refresh must leave only "Keep Me"
        backupManager.refreshFromStorage()
        val remaining = repository.allNotesFlow.first()
        assertEquals(1, remaining.size)
        assertEquals("Keep Me", remaining.first().note.title)
    }

    @Test
    fun `deleteCurrentNote from editor cancels pending edits and does not resurrect on refresh`() = runTest {
        val settingsRepo = SettingsRepository(context)
        val backupManager = NoteBackupManager(context, repository, settingsRepo)

        val editorVm = com.example.ui.editor.NoteEditorViewModel(
            initialNoteId = 0L,
            initialNoteType = NoteType.TEXT,
            notesRepository = repository,
            settingsRepository = settingsRepo,
            backupManager = backupManager
        )
        editorVm.onTitleChange("Ephemeral Note")
        val blockKey = editorVm.uiState.value.blocks.first().localKey
        editorVm.onTextBlockChanged(blockKey, "Line to delete", 14, 14)
        editorVm.saveAndAwait()

        val savedId = editorVm.uiState.value.noteId
        assertTrue(savedId > 0L)
        val savedEntry = repository.getNoteWithItems(savedId)!!

        // Edit and delete via NoteEditorViewModel
        var deletedCallbackInvoked = false
        editorVm.onTextBlockChanged(blockKey, "Edited just before delete", 25, 25)
        editorVm.deleteCurrentNote {
            deletedCallbackInvoked = true
        }
        backupManager.awaitPendingLocalFlushes()
        editorVm.saveImmediately(force = true)
        backupManager.awaitPendingLocalFlushes()

        assertTrue(editorVm.uiState.value.isDeleted)
        assertTrue(repository.allNotesFlow.first().isEmpty())

        // Even re-scanning the previously saved plain-text file must not bring it back
        val fileName = NoteExporter.buildSuggestedFileName(savedEntry, com.example.data.export.ExportFormat.TEXT)
        val txtResult = backupManager.importPlainTextFiles(
            listOf(fileName to NoteExporter.formatAsPlainText(savedEntry))
        ) as RestoreResult.Success
        assertEquals(0, txtResult.restoredNotes)

        backupManager.refreshFromStorage()
        assertTrue(repository.allNotesFlow.first().isEmpty())
    }
}
