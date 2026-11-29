package com.example.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.data.export.ExportFormat
import com.example.data.export.NoteExporter
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

sealed interface BackupResult {
    data class Success(val noteCount: Int, val tagCount: Int, val timestamp: Long) : BackupResult
    data class Error(val message: String) : BackupResult
}

sealed interface RestoreResult {
    data class Success(val restoredNotes: Int, val restoredTags: Int) : RestoreResult
    data class Error(val message: String) : RestoreResult
}

data class ParsedBackupPayload(
    val tags: List<TagEntity>,
    val notes: List<ParsedBackupNote>
)

data class ParsedBackupNote(
    val title: String,
    val body: String,
    val type: NoteType,
    val colorIndex: Int,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val items: List<ChecklistItemEntity>,
    val tagNames: List<String>
)

class NoteBackupManager(
    private val context: Context,
    private val notesRepository: NotesRepository,
    private val settingsRepository: SettingsRepository
) {
    private val backupMutex = Mutex()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val BACKUP_FILE_NAME = "son_note_backup.json"
        const val BACKUP_MIME_TYPE = "application/json"
        const val DOWNLOADS_FOLDER_NAME = "Son Note"
        const val DOWNLOADS_DISPLAY_PATH = "Download/Son Note"

        fun buildUniqueNoteFileNames(notes: List<NoteWithItems>): List<Pair<NoteWithItems, String>> {
            val used = mutableSetOf<String>()
            return notes.map { entry ->
                val suggested = NoteExporter.buildSuggestedFileName(entry, ExportFormat.TEXT)
                val baseName = suggested.removeSuffix(".txt")
                var candidate = suggested
                if (!used.add(candidate.lowercase())) {
                    candidate = "$baseName (${entry.note.id}).txt"
                    var suffix = 2
                    while (!used.add(candidate.lowercase())) {
                        candidate = "$baseName (${entry.note.id}-$suffix).txt"
                        suffix++
                    }
                }
                entry to candidate
            }
        }

        fun serializeBackupJson(
            notes: List<NoteWithItems>,
            tags: List<TagEntity>,
            exportedAt: Long = System.currentTimeMillis()
        ): String {
            val root = JSONObject().apply {
                put("appName", "Son Note")
                put("developer", "Vilson Sonkar")
                put("formatVersion", 2)
                put("exportedAt", exportedAt)
            }

            val tagsArray = JSONArray()
            tags.forEach { tag ->
                tagsArray.put(
                    JSONObject().apply {
                        put("name", tag.name)
                        put("colorIndex", tag.colorIndex)
                        put("createdAt", tag.createdAt)
                    }
                )
            }
            root.put("tags", tagsArray)

            val notesArray = JSONArray()
            notes.forEach { entry ->
                val noteObj = JSONObject().apply {
                    put("title", entry.note.title)
                    put("body", entry.note.body)
                    put("type", entry.note.type.name)
                    put("colorIndex", entry.note.colorIndex)
                    put("isPinned", entry.note.isPinned)
                    put("createdAt", entry.note.createdAt)
                    put("updatedAt", entry.note.updatedAt)
                }

                val itemsArray = JSONArray()
                entry.sortedItems.forEach { item ->
                    itemsArray.put(
                        JSONObject().apply {
                            put("text", item.text)
                            put("isChecked", item.isChecked)
                            put("sortOrder", item.sortOrder)
                        }
                    )
                }
                noteObj.put("items", itemsArray)

                val noteTagsArray = JSONArray()
                entry.sortedTags.forEach { tag ->
                    noteTagsArray.put(tag.name)
                }
                noteObj.put("tagNames", noteTagsArray)

                notesArray.put(noteObj)
            }
            root.put("notes", notesArray)

            return root.toString(2)
        }

        fun parseBackupJson(jsonString: String): ParsedBackupPayload {
            val root = JSONObject(jsonString)

            val tags = mutableListOf<TagEntity>()
            val tagsArray = root.optJSONArray("tags") ?: JSONArray()
            for (i in 0 until tagsArray.length()) {
                val obj = tagsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isNotEmpty()) {
                    tags.add(
                        TagEntity(
                            name = name,
                            colorIndex = obj.optInt("colorIndex", 0),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val notes = mutableListOf<ParsedBackupNote>()
            val notesArray = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notesArray.length()) {
                val obj = notesArray.optJSONObject(i) ?: continue
                val typeStr = obj.optString("type", NoteType.TEXT.name)
                val noteType = runCatching { NoteType.valueOf(typeStr) }.getOrDefault(NoteType.TEXT)

                val items = mutableListOf<ChecklistItemEntity>()
                val itemsArray = obj.optJSONArray("items") ?: JSONArray()
                for (j in 0 until itemsArray.length()) {
                    val itemObj = itemsArray.optJSONObject(j) ?: continue
                    val text = itemObj.optString("text", "")
                    if (text.isNotBlank()) {
                        items.add(
                            ChecklistItemEntity(
                                text = text,
                                isChecked = itemObj.optBoolean("isChecked", false),
                                sortOrder = itemObj.optInt("sortOrder", j)
                            )
                        )
                    }
                }

                val tagNames = mutableListOf<String>()
                val tagNamesArray = obj.optJSONArray("tagNames") ?: JSONArray()
                for (k in 0 until tagNamesArray.length()) {
                    val tagName = tagNamesArray.optString(k, "").trim()
                    if (tagName.isNotEmpty()) {
                        tagNames.add(tagName)
                    }
                }

                notes.add(
                    ParsedBackupNote(
                        title = obj.optString("title", ""),
                        body = obj.optString("body", ""),
                        type = noteType,
                        colorIndex = obj.optInt("colorIndex", 0),
                        isPinned = obj.optBoolean("isPinned", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        items = items,
                        tagNames = tagNames
                    )
                )
            }

            return ParsedBackupPayload(tags = tags, notes = notes)
        }
    }

    fun resolveTreeDisplayName(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (docId != null) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val queriedName = runCatching {
                context.contentResolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()
            if (!queriedName.isNullOrBlank()) return queriedName

            val afterColon = docId.substringAfter(':', docId)
            if (afterColon.isNotBlank()) return afterColon
        }
        return treeUri.lastPathSegment ?: "Selected Folder"
    }

    fun triggerAutoBackupAsync() {
        backgroundScope.launch {
            performAutoBackupIfEnabled()
        }
    }

    suspend fun performAutoBackupIfEnabled(): BackupResult? {
        val settings = settingsRepository.settingsFlow.first()
        if (!settings.autoBackupOnSaveAndExit) {
            return null
        }
        val folderUri = settings.backupFolderUri
        return if (folderUri.isNullOrBlank()) {
            backupToDownloadsSonNoteFolder()
        } else {
            backupToTreeUri(folderUri)
        }
    }

    suspend fun backupToDownloadsSonNoteFolder(): BackupResult = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            runCatching {
                val notes = notesRepository.allNotesFlow.first()
                val tags = notesRepository.allTagsFlow.first()
                val now = System.currentTimeMillis()
                val json = serializeBackupJson(
                    notes = notes,
                    tags = tags,
                    exportedAt = now
                )

                val existingFiles = queryDownloadsSonNoteFiles()
                val desiredFiles = LinkedHashMap<String, Pair<String, ByteArray>>()
                desiredFiles[BACKUP_FILE_NAME] = BACKUP_MIME_TYPE to json.toByteArray(Charsets.UTF_8)

                buildUniqueNoteFileNames(notes).forEach { (entry, fileName) ->
                    val textBytes = NoteExporter.formatAsPlainText(entry).toByteArray(Charsets.UTF_8)
                    desiredFiles[fileName] = ExportFormat.TEXT.mimeType to textBytes
                }

                // Remove stale files previously created by Son Note that no longer exist
                existingFiles.forEach { (existingName, existingUri) ->
                    if (!desiredFiles.containsKey(existingName)) {
                        runCatching { context.contentResolver.delete(existingUri, null, null) }
                    }
                }

                // Write/update backup JSON and individual note .txt files into Download/Son Note
                desiredFiles.forEach { (fileName, payload) ->
                    writeDownloadsMediaStoreFile(
                        existingFiles = existingFiles,
                        fileName = fileName,
                        mimeType = payload.first,
                        bytes = payload.second
                    )
                }

                settingsRepository.setLastBackupAt(now)
                BackupResult.Success(
                    noteCount = notes.size,
                    tagCount = tags.size,
                    timestamp = now
                )
            }.getOrElse { error ->
                BackupResult.Error(error.localizedMessage ?: "Failed to save in $DOWNLOADS_DISPLAY_PATH.")
            }
        }
    }

    suspend fun restoreFromDownloadsSonNoteFolder(): RestoreResult = withContext(Dispatchers.IO) {
        runCatching {
            val files = queryDownloadsSonNoteFiles()
            val backupUri = files[BACKUP_FILE_NAME]
                ?: return@withContext RestoreResult.Error("No $BACKUP_FILE_NAME found in $DOWNLOADS_DISPLAY_PATH.")
            restoreFromDocumentUri(backupUri)
        }.getOrElse { error ->
            RestoreResult.Error(error.localizedMessage ?: "Restore failed.")
        }
    }

    suspend fun backupToTreeUri(treeUriString: String): BackupResult = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val notes = notesRepository.allNotesFlow.first()
                val tags = notesRepository.allTagsFlow.first()
                val now = System.currentTimeMillis()
                val json = serializeBackupJson(
                    notes = notes,
                    tags = tags,
                    exportedAt = now
                )

                val docUri = findOrCreateBackupFileInTree(treeUri)
                    ?: return@withLock BackupResult.Error("Unable to access the selected storage folder.")

                context.contentResolver.openOutputStream(docUri, "wt")?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: return@withLock BackupResult.Error("Could not open backup file for writing.")

                settingsRepository.setLastBackupAt(now)
                BackupResult.Success(
                    noteCount = notes.size,
                    tagCount = tags.size,
                    timestamp = now
                )
            }.getOrElse { error ->
                BackupResult.Error(error.localizedMessage ?: "Backup failed.")
            }
        }
    }

    suspend fun restoreFromChosenFolder(treeUriString: String): RestoreResult = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val existingDoc = findExistingBackupFileInTree(treeUri)
                ?: return@withContext RestoreResult.Error("No $BACKUP_FILE_NAME found in this folder.")
            restoreFromDocumentUri(existingDoc)
        }.getOrElse { error ->
            RestoreResult.Error(error.localizedMessage ?: "Restore failed.")
        }
    }

    suspend fun restoreFromDocumentUri(uri: Uri): RestoreResult = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(uri)?.use { input ->
                    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
                } ?: return@withLock RestoreResult.Error("Unable to read selected backup file.")

                restoreFromJsonString(jsonText)
            }.getOrElse { error ->
                RestoreResult.Error(error.localizedMessage ?: "Invalid backup file.")
            }
        }
    }

    suspend fun restoreFromJsonString(jsonText: String): RestoreResult {
        val payload = parseBackupJson(jsonText)

        // Ensure tags exist without duplicating by name (case-insensitive)
        val existingTags = notesRepository.allTagsFlow.first()
        val tagMap = existingTags.associateBy { it.name.lowercase() }.toMutableMap()
        var addedTags = 0

        payload.tags.forEach { tag ->
            val key = tag.name.lowercase()
            if (!tagMap.containsKey(key)) {
                val createdId = notesRepository.createTag(tag.name, tag.colorIndex)
                if (createdId > 0L) {
                    tagMap[key] = tag.copy(id = createdId)
                    addedTags++
                }
            }
        }

        // Import notes without clobbering identical timestamps/titles if already present
        val existingNotes = notesRepository.allNotesFlow.first()
        var restoredCount = 0

        payload.notes.forEach { parsed ->
            val alreadyExists = existingNotes.any { existing ->
                existing.note.createdAt == parsed.createdAt &&
                    existing.note.title == parsed.title &&
                    existing.note.type == parsed.type
            }
            if (!alreadyExists) {
                val tagIds = parsed.tagNames.mapNotNull { name ->
                    tagMap[name.lowercase()]?.id
                }
                notesRepository.saveNote(
                    note = NoteEntity(
                        title = parsed.title,
                        body = parsed.body,
                        type = parsed.type,
                        colorIndex = parsed.colorIndex,
                        isPinned = parsed.isPinned,
                        createdAt = parsed.createdAt,
                        updatedAt = parsed.updatedAt
                    ),
                    items = parsed.items,
                    tagIds = tagIds
                )
                restoredCount++
            }
        }

        return RestoreResult.Success(
            restoredNotes = restoredCount,
            restoredTags = addedTags
        )
    }

    private fun findExistingBackupFileInTree(treeUri: Uri): Uri? {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                if (name == BACKUP_FILE_NAME && idIdx >= 0) {
                    val docId = cursor.getString(idIdx)
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    private fun findOrCreateBackupFileInTree(treeUri: Uri): Uri? {
        findExistingBackupFileInTree(treeUri)?.let { return it }
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        return DocumentsContract.createDocument(
            context.contentResolver,
            parentDocUri,
            BACKUP_MIME_TYPE,
            BACKUP_FILE_NAME
        )
    }

    private fun queryDownloadsSonNoteFiles(): Map<String, Uri> {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_FOLDER_NAME"
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} = ? OR ${MediaStore.Downloads.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf("$relativePath/", relativePath)
        val result = LinkedHashMap<String, Uri>()
        runCatching {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Downloads._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idIdx >= 0 && nameIdx >= 0) {
                        val id = cursor.getLong(idIdx)
                        val name = cursor.getString(nameIdx) ?: continue
                        val uri = ContentUris.withAppendedId(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            id
                        )
                        result[name] = uri
                    }
                }
            }
        }
        return result
    }

    private fun writeDownloadsMediaStoreFile(
        existingFiles: Map<String, Uri>,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ) {
        val resolver = context.contentResolver
        val existingUri = existingFiles[fileName]
        if (existingUri != null) {
            val updated = runCatching {
                resolver.openOutputStream(existingUri, "wt")?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: error("Null output stream")
            }.isSuccess
            if (updated) return
            runCatching { resolver.delete(existingUri, null, null) }
        }

        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_FOLDER_NAME"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create $fileName in $DOWNLOADS_DISPLAY_PATH.")
        try {
            resolver.openOutputStream(uri, "w")?.use { stream ->
                stream.write(bytes)
                stream.flush()
            } ?: error("Could not open $fileName for writing.")
            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }
}
