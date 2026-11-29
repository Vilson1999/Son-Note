package com.example.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.FolderEntity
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
    val folders: List<FolderEntity>,
    val notes: List<ParsedBackupNote>
)

data class ParsedBackupNote(
    val title: String,
    val body: String,
    val type: NoteType,
    val colorIndex: Int,
    val isPinned: Boolean,
    val folderName: String?,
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

        fun serializeBackupJson(
            notes: List<NoteWithItems>,
            tags: List<TagEntity>,
            folders: List<FolderEntity> = emptyList(),
            exportedAt: Long = System.currentTimeMillis()
        ): String {
            val root = JSONObject().apply {
                put("appName", "Son Note")
                put("developer", "Vilson Sonkar")
                put("formatVersion", 2)
                put("exportedAt", exportedAt)
            }

            val foldersArray = JSONArray()
            folders.forEach { folder ->
                foldersArray.put(
                    JSONObject().apply {
                        put("name", folder.name)
                        put("iconKey", folder.iconKey)
                        put("colorIndex", folder.colorIndex)
                        put("sortOrder", folder.sortOrder)
                        put("createdAt", folder.createdAt)
                    }
                )
            }
            root.put("folders", foldersArray)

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
                    entry.folder?.name?.let { put("folderName", it) }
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

            val folders = mutableListOf<FolderEntity>()
            val foldersArray = root.optJSONArray("folders") ?: JSONArray()
            for (i in 0 until foldersArray.length()) {
                val obj = foldersArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isNotEmpty()) {
                    folders.add(
                        FolderEntity(
                            name = name,
                            iconKey = obj.optString("iconKey", "folder").ifBlank { "folder" },
                            colorIndex = obj.optInt("colorIndex", 0),
                            sortOrder = obj.optInt("sortOrder", i),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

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

                val folderName = obj.optString("folderName", "").trim().ifEmpty { null }

                notes.add(
                    ParsedBackupNote(
                        title = obj.optString("title", ""),
                        body = obj.optString("body", ""),
                        type = noteType,
                        colorIndex = obj.optInt("colorIndex", 0),
                        isPinned = obj.optBoolean("isPinned", false),
                        folderName = folderName,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        items = items,
                        tagNames = tagNames
                    )
                )
            }

            return ParsedBackupPayload(tags = tags, folders = folders, notes = notes)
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
        val folderUri = settings.backupFolderUri
        if (!settings.autoBackupOnSaveAndExit || folderUri.isNullOrBlank()) {
            return null
        }
        return backupToTreeUri(folderUri)
    }

    suspend fun backupToTreeUri(treeUriString: String): BackupResult = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val notes = notesRepository.allNotesFlow.first()
                val tags = notesRepository.allTagsFlow.first()
                val folders = notesRepository.allFoldersFlow.first()
                val now = System.currentTimeMillis()
                val json = serializeBackupJson(
                    notes = notes,
                    tags = tags,
                    folders = folders,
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

        // Ensure folders exist without duplicating by name (case-insensitive)
        val existingFolders = notesRepository.allFoldersFlow.first()
        val folderMap = existingFolders.associateBy { it.name.lowercase() }.toMutableMap()
        payload.folders.forEach { folder ->
            val key = folder.name.lowercase()
            if (!folderMap.containsKey(key)) {
                val createdId = notesRepository.createFolder(
                    name = folder.name,
                    iconKey = folder.iconKey,
                    colorIndex = folder.colorIndex
                )
                if (createdId > 0L) {
                    folderMap[key] = folder.copy(id = createdId)
                }
            }
        }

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
                val folderId = parsed.folderName?.let { name ->
                    val key = name.lowercase()
                    folderMap[key]?.id ?: notesRepository.createFolder(name = name).takeIf { it > 0L }?.also { newId ->
                        folderMap[key] = FolderEntity(id = newId, name = name)
                    }
                }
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
                        folderId = folderId,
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
}
