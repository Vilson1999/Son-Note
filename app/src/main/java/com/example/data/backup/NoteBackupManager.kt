package com.example.data.backup

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.export.ExportFormat
import com.example.data.export.NoteExporter
import com.example.data.local.AVAILABLE_NOTE_TEXT_SIZES
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.DEFAULT_HEADING_ALIGNMENT
import com.example.data.local.DEFAULT_HEADING_TEXT_SIZE_SP
import com.example.data.local.DEFAULT_NOTE_TEXT_SIZE_SP
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTextAlignment
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.data.local.TagEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DEFAULT_GRID_COLUMNS
import com.example.data.preferences.DEFAULT_GRID_ROWS
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ViewMode
import com.example.data.repository.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Collections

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
    val notes: List<ParsedBackupNote>,
    val settings: AppSettings? = null,
    val managedTxtFiles: Set<String> = emptySet()
)

data class ParsedBackupNote(
    val title: String,
    val body: String,
    val type: NoteType,
    val colorIndex: Int,
    val isPinned: Boolean,
    val headingTextSizeSp: Int = DEFAULT_HEADING_TEXT_SIZE_SP,
    val textSizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
    val textAlignment: NoteTextAlignment = DEFAULT_HEADING_ALIGNMENT,
    val createdAt: Long,
    val updatedAt: Long,
    val items: List<ChecklistItemEntity>,
    val tagNames: List<String>,
    val contentBlocksJson: String = ""
)

internal data class DeletedNoteTombstone(
    val createdAt: Long,
    val type: String,
    val title: String,
    val contentHash: String,
    val txtFileName: String,
    val plainTextHash: String,
    val deletedAt: Long
)

class NoteBackupManager(
    private val context: Context,
    private val notesRepository: NotesRepository,
    private val settingsRepository: SettingsRepository
) {
    private val backupMutex = Mutex()
    private val tombstoneMutex = Mutex()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingSaveJobs = Collections.synchronizedSet(mutableSetOf<Job>())
    private val pendingBackupJobs = Collections.synchronizedSet(mutableSetOf<Job>())
    private val inMemoryTombstones = Collections.synchronizedList(mutableListOf<DeletedNoteTombstone>())
    @Volatile
    private var tombstonesLoaded = false
    @Volatile
    private var hasCompletedStartupScan = false

    fun trackPendingSave(job: Job) {
        if (job.isCompleted) return
        pendingSaveJobs.add(job)
        job.invokeOnCompletion {
            pendingSaveJobs.remove(job)
        }
    }

    private suspend fun awaitPendingSaves() {
        val snapshot = synchronized(pendingSaveJobs) { pendingSaveJobs.toList() }
        snapshot.forEach { job ->
            runCatching { job.join() }
        }
    }

    private suspend fun awaitPendingBackups() {
        val snapshot = synchronized(pendingBackupJobs) { pendingBackupJobs.toList() }
        snapshot.forEach { job ->
            runCatching { job.join() }
        }
    }

    companion object {
        const val BACKUP_FILE_NAME = "son_note_backup.json"
        const val BACKUP_MIME_TYPE = "application/json"
        const val DOWNLOADS_FOLDER_NAME = "Son Note"
        const val DOWNLOADS_DISPLAY_PATH = "internal/download/$DOWNLOADS_FOLDER_NAME"

        fun serializeBackupJson(
            notes: List<NoteWithItems>,
            tags: List<TagEntity>,
            exportedAt: Long = System.currentTimeMillis(),
            settings: AppSettings? = null
        ): String {
            val root = JSONObject().apply {
                put("appName", "Son Note")
                put("developer", "Vilson Sonkar")
                put("formatVersion", 3)
                put("exportedAt", exportedAt)
            }

            if (settings != null) {
                val settingsObj = JSONObject().apply {
                    put("themeMode", settings.themeMode.name)
                    put("viewMode", settings.viewMode.name)
                    put("sortOrder", settings.sortOrder.name)
                    put("gridRows", settings.gridRows)
                    put("gridColumns", settings.gridColumns)
                    put("materialDesignUiEnabled", settings.materialDesignUiEnabled)
                    put("materialDesignThemeEnabled", settings.materialDesignThemeEnabled)
                    put("waterDropUiEnabled", settings.waterDropUiEnabled)
                }
                root.put("settings", settingsObj)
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
                    put(
                        "headingTextSizeSp",
                        if (entry.note.headingTextSizeSp > 0) entry.note.headingTextSizeSp else DEFAULT_HEADING_TEXT_SIZE_SP
                    )
                    put(
                        "textSizeSp",
                        if (entry.note.textSizeSp > 0) entry.note.textSizeSp else DEFAULT_NOTE_TEXT_SIZE_SP
                    )
                    put("textAlignment", entry.note.textAlignment.name)
                    if (entry.note.contentBlocksJson.isNotBlank()) {
                        put("contentBlocksJson", entry.note.contentBlocksJson)
                    }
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

            val usedTxtNames = mutableSetOf<String>()
            val managedTxtArray = JSONArray()
            notes.forEach { entry ->
                val txtName = NoteExporter.assignUniqueFileName(usedTxtNames, entry, ExportFormat.TEXT)
                managedTxtArray.put(txtName.lowercase())
            }
            root.put("managedTxtFiles", managedTxtArray)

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

                val rawHeadingSize = obj.optInt("headingTextSizeSp", DEFAULT_HEADING_TEXT_SIZE_SP)
                val safeHeadingSize = if (rawHeadingSize in AVAILABLE_NOTE_TEXT_SIZES) {
                    rawHeadingSize
                } else {
                    DEFAULT_HEADING_TEXT_SIZE_SP
                }
                val rawTextSize = obj.optInt("textSizeSp", DEFAULT_NOTE_TEXT_SIZE_SP)
                val safeTextSize = if (rawTextSize in AVAILABLE_NOTE_TEXT_SIZES) {
                    rawTextSize
                } else {
                    DEFAULT_NOTE_TEXT_SIZE_SP
                }
                val alignStr = obj.optString("textAlignment", DEFAULT_HEADING_ALIGNMENT.name)
                val safeAlign = runCatching { NoteTextAlignment.valueOf(alignStr) }
                    .getOrDefault(DEFAULT_HEADING_ALIGNMENT)

                notes.add(
                    ParsedBackupNote(
                        title = obj.optString("title", ""),
                        body = obj.optString("body", ""),
                        type = noteType,
                        colorIndex = obj.optInt("colorIndex", 0),
                        isPinned = obj.optBoolean("isPinned", false),
                        headingTextSizeSp = safeHeadingSize,
                        textSizeSp = safeTextSize,
                        textAlignment = safeAlign,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        items = items,
                        tagNames = tagNames,
                        contentBlocksJson = obj.optString("contentBlocksJson", "")
                    )
                )
            }

            val parsedSettings = root.optJSONObject("settings")?.let { sObj ->
                val defaults = AppSettings()
                AppSettings(
                    themeMode = runCatching {
                        ThemeMode.valueOf(sObj.optString("themeMode", defaults.themeMode.name))
                    }.getOrDefault(defaults.themeMode),
                    viewMode = runCatching {
                        ViewMode.valueOf(sObj.optString("viewMode", defaults.viewMode.name))
                    }.getOrDefault(defaults.viewMode),
                    sortOrder = runCatching {
                        SortOrder.valueOf(sObj.optString("sortOrder", defaults.sortOrder.name))
                    }.getOrDefault(defaults.sortOrder),
                    gridRows = sObj.optInt("gridRows", DEFAULT_GRID_ROWS).coerceIn(1, 5),
                    gridColumns = sObj.optInt("gridColumns", DEFAULT_GRID_COLUMNS).coerceIn(1, 4),
                    materialDesignUiEnabled = sObj.optBoolean("materialDesignUiEnabled", true),
                    materialDesignThemeEnabled = sObj.optBoolean("materialDesignThemeEnabled", true),
                    waterDropUiEnabled = sObj.optBoolean("waterDropUiEnabled", true)
                )
            }

            val managedTxtFiles = mutableSetOf<String>()
            val managedTxtArray = root.optJSONArray("managedTxtFiles")
            if (managedTxtArray != null) {
                for (i in 0 until managedTxtArray.length()) {
                    val fileName = managedTxtArray.optString(i, "").trim().lowercase()
                    if (fileName.isNotEmpty()) {
                        managedTxtFiles.add(fileName)
                    }
                }
            } else {
                // Backward compatibility: derive expected .txt names from pre-upgrade backups
                notes.forEach { parsed ->
                    val rawTitle = parsed.title.trim().ifEmpty { "Untitled Note" }
                    val safeTitle = rawTitle
                        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                        .replace(Regex("\\s+"), " ")
                        .take(100)
                        .trim()
                        .ifEmpty { "Note" }
                    managedTxtFiles.add("$safeTitle.${ExportFormat.TEXT.extension}".lowercase())
                }
            }

            return ParsedBackupPayload(
                tags = tags,
                notes = notes,
                settings = parsedSettings,
                managedTxtFiles = managedTxtFiles
            )
        }

        private val SON_NOTE_UNDERLINE_REGEX = Regex("^={6,40}$")
        private val CHECKLIST_LINE_REGEX = Regex("^\\[( |x|X)]\\s+(.*)$")

        internal fun isSonNoteFormattedText(content: String): Boolean {
            val lines = content.replace("\r\n", "\n").lines()
            return lines.size >= 3 &&
                SON_NOTE_UNDERLINE_REGEX.matches(lines[1].trimEnd()) &&
                lines[2].startsWith("Edited:")
        }

        fun parsePlainTextNote(
            fileName: String,
            rawContent: String,
            fallbackTimestamp: Long = System.currentTimeMillis()
        ): ParsedBackupNote? {
            val normalized = rawContent.replace("\r\n", "\n").trimEnd()
            if (normalized.isBlank()) return null

            val lines = normalized.lines()
            val fallbackTitle = fileName
                .removeSuffix(".txt")
                .removeSuffix(".TXT")
                .replace('_', ' ')
                .trim()

            var title = fallbackTitle
            val tagNames = mutableListOf<String>()
            var contentStartIdx = 0

            if (lines.size >= 2 && SON_NOTE_UNDERLINE_REGEX.matches(lines[1].trimEnd())) {
                title = lines[0].trim().ifEmpty { fallbackTitle }
                var idx = 2
                if (idx < lines.size && lines[idx].startsWith("Edited:")) {
                    idx++
                }
                if (idx < lines.size && lines[idx].startsWith("Labels:")) {
                    val rawTags = lines[idx].removePrefix("Labels:")
                    rawTags.split(",").mapNotNullTo(tagNames) { part ->
                        part.trim().takeIf { it.isNotEmpty() }
                    }
                    idx++
                }
                while (idx < lines.size && lines[idx].isBlank()) {
                    idx++
                }
                contentStartIdx = idx
            }

            val contentLines = if (contentStartIdx < lines.size) {
                lines.subList(contentStartIdx, lines.size)
            } else {
                emptyList()
            }

            val nonBlankContent = contentLines.filter { it.isNotBlank() }
            val hasChecklistLine = nonBlankContent.any { CHECKLIST_LINE_REGEX.matches(it.trim()) }
            val allNonBlankAreChecklistOrHeader = nonBlankContent.isNotEmpty() && nonBlankContent.all { line ->
                val trimmed = line.trim()
                CHECKLIST_LINE_REGEX.matches(trimmed) || trimmed.matches(Regex("^Completed \\(\\d+\\):$"))
            }

            return if (hasChecklistLine && allNonBlankAreChecklistOrHeader) {
                val items = mutableListOf<ChecklistItemEntity>()
                contentLines.forEach { line ->
                    val match = CHECKLIST_LINE_REGEX.matchEntire(line.trim())
                    if (match != null) {
                        val isChecked = match.groupValues[1].equals("x", ignoreCase = true)
                        val itemText = match.groupValues[2].trim()
                        if (itemText.isNotEmpty()) {
                            items.add(
                                ChecklistItemEntity(
                                    text = itemText,
                                    isChecked = isChecked,
                                    sortOrder = items.size
                                )
                            )
                        }
                    }
                }
                ParsedBackupNote(
                    title = if (title == "Untitled") "" else title,
                    body = "",
                    type = NoteType.CHECKLIST,
                    colorIndex = 0,
                    isPinned = false,
                    createdAt = fallbackTimestamp,
                    updatedAt = fallbackTimestamp,
                    items = items,
                    tagNames = tagNames
                )
            } else {
                val body = contentLines.joinToString("\n").trimEnd()
                ParsedBackupNote(
                    title = if (title == "Untitled") "" else title,
                    body = body,
                    type = NoteType.TEXT,
                    colorIndex = 0,
                    isPinned = false,
                    createdAt = fallbackTimestamp,
                    updatedAt = fallbackTimestamp,
                    items = emptyList(),
                    tagNames = tagNames
                )
            }
        }

        private fun normalizeRelPathSegments(rawRelPath: String): List<String> {
            return rawRelPath.split('/').mapNotNull { part ->
                val clean = part.trim()
                when {
                    clean.isEmpty() -> null
                    clean.equals("Download", ignoreCase = true) ||
                        clean.equals("Downloads", ignoreCase = true) -> "download"
                    else -> clean
                }
            }
        }

        fun formatStorageLocationPath(
            treeUriString: String?,
            displayName: String = ""
        ): String {
            if (treeUriString.isNullOrBlank()) {
                return DOWNLOADS_DISPLAY_PATH
            }

            val parsedUri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            val treeDocId = parsedUri?.let { uri ->
                runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
                    ?: uri.pathSegments
                        .dropWhile { it != "tree" }
                        .drop(1)
                        .firstOrNull()
            }

            if (!treeDocId.isNullOrBlank()) {
                val decoded = Uri.decode(treeDocId).trim()
                if (':' in decoded) {
                    val volume = decoded.substringBefore(':').trim()
                    val relPath = decoded.substringAfter(':', "").trim('/')

                    if (volume.equals("raw", ignoreCase = true) ||
                        relPath.startsWith("storage/", ignoreCase = true)
                    ) {
                        val rawParts = relPath.split('/').filter { it.isNotBlank() }
                        if (rawParts.size >= 3 && rawParts[0].equals("storage", ignoreCase = true)) {
                            return if (rawParts[1].equals("emulated", ignoreCase = true)) {
                                val sub = normalizeRelPathSegments(rawParts.drop(3).joinToString("/"))
                                (listOf("internal") + sub).joinToString("/")
                            } else {
                                val sub = normalizeRelPathSegments(rawParts.drop(2).joinToString("/"))
                                (listOf("external") + sub).joinToString("/")
                            }
                        }
                    }

                    val isInternalVolume = volume.equals("primary", ignoreCase = true) ||
                        volume.equals("home", ignoreCase = true) ||
                        volume.equals("downloads", ignoreCase = true) ||
                        volume.startsWith("emulated", ignoreCase = true)

                    val rootLabel = if (isInternalVolume) "internal" else "external"
                    val parts = mutableListOf(rootLabel)
                    if (volume.equals("home", ignoreCase = true)) {
                        parts.add("Documents")
                    } else if (volume.equals("downloads", ignoreCase = true)) {
                        parts.add("download")
                    }

                    val subParts = normalizeRelPathSegments(relPath)
                    if (subParts.isNotEmpty()) {
                        parts.addAll(subParts)
                    } else if (
                        !isInternalVolume &&
                        displayName.isNotBlank() &&
                        !displayName.equals(volume, ignoreCase = true) &&
                        !displayName.contains("sd", ignoreCase = true) &&
                        !displayName.contains("external", ignoreCase = true) &&
                        !displayName.contains("usb", ignoreCase = true)
                    ) {
                        parts.addAll(normalizeRelPathSegments(displayName))
                    }
                    return parts.joinToString("/")
                }

                if (decoded.equals("downloads", ignoreCase = true) ||
                    decoded.startsWith("msd:", ignoreCase = true) ||
                    decoded.startsWith("msf:", ignoreCase = true)
                ) {
                    return if (displayName.isNotBlank()) {
                        "internal/download/${displayName.trim()}"
                    } else {
                        "internal/download"
                    }
                }
            }

            val cleanDisplay = displayName.trim().trim('/')
            if (cleanDisplay.isBlank()) return "external"
            val fallbackParts = normalizeRelPathSegments(cleanDisplay)
            return when {
                fallbackParts.firstOrNull().equals("internal", ignoreCase = true) ||
                    fallbackParts.firstOrNull().equals("external", ignoreCase = true) -> {
                    fallbackParts.joinToString("/")
                }
                else -> (listOf("external") + fallbackParts).joinToString("/")
            }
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

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun computeContentHash(
        type: NoteType,
        body: String,
        items: List<ChecklistItemEntity>
    ): String {
        val canonical = if (type == NoteType.CHECKLIST) {
            items.sortedBy { it.sortOrder }
                .filter { it.text.isNotBlank() }
                .joinToString("\n") { "${it.isChecked}:${it.text.trim()}" }
        } else {
            body.trim()
        }
        return sha256Hex(canonical)
    }

    private fun buildTombstoneForNote(entry: NoteWithItems): DeletedNoteTombstone {
        val plainText = NoteExporter.formatAsPlainText(entry).trim()
        val txtFileName = NoteExporter.buildSuggestedFileName(entry, ExportFormat.TEXT).lowercase()
        return DeletedNoteTombstone(
            createdAt = entry.note.createdAt,
            type = entry.note.type.name,
            title = entry.note.title.trim(),
            contentHash = computeContentHash(entry.note.type, entry.note.body, entry.sortedItems),
            txtFileName = txtFileName,
            plainTextHash = sha256Hex(plainText),
            deletedAt = System.currentTimeMillis()
        )
    }

    private fun parseTombstonesJson(json: String): List<DeletedNoteTombstone> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        DeletedNoteTombstone(
                            createdAt = obj.optLong("createdAt", 0L),
                            type = obj.optString("type", NoteType.TEXT.name),
                            title = obj.optString("title", ""),
                            contentHash = obj.optString("contentHash", ""),
                            txtFileName = obj.optString("txtFileName", "").lowercase(),
                            plainTextHash = obj.optString("plainTextHash", ""),
                            deletedAt = obj.optLong("deletedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeTombstonesJson(list: List<DeletedNoteTombstone>): String {
        val array = JSONArray()
        list.forEach { t ->
            array.put(
                JSONObject().apply {
                    put("createdAt", t.createdAt)
                    put("type", t.type)
                    put("title", t.title)
                    put("contentHash", t.contentHash)
                    put("txtFileName", t.txtFileName)
                    put("plainTextHash", t.plainTextHash)
                    put("deletedAt", t.deletedAt)
                }
            )
        }
        return array.toString()
    }

    private suspend fun ensureTombstonesLoadedLocked() {
        if (tombstonesLoaded) return
        val persisted = parseTombstonesJson(settingsRepository.getDeletedNoteTombstonesJson())
        if (persisted.isNotEmpty()) {
            synchronized(inMemoryTombstones) {
                val existingSet = inMemoryTombstones.toSet()
                persisted.forEach { item ->
                    if (item !in existingSet) {
                        inMemoryTombstones.add(item)
                    }
                }
            }
        }
        tombstonesLoaded = true
    }

    suspend fun recordDeletedNotes(notes: List<NoteWithItems>) {
        if (notes.isEmpty()) return
        val newTombstones = notes.map { buildTombstoneForNote(it) }
        tombstoneMutex.withLock {
            ensureTombstonesLoadedLocked()
            val updated = synchronized(inMemoryTombstones) {
                inMemoryTombstones.removeAll { existing ->
                    newTombstones.any { candidate ->
                        existing.txtFileName == candidate.txtFileName &&
                            existing.contentHash == candidate.contentHash &&
                            existing.title == candidate.title &&
                            existing.type == candidate.type
                    }
                }
                inMemoryTombstones.addAll(newTombstones)
                if (inMemoryTombstones.size > 500) {
                    val trimmed = inMemoryTombstones
                        .sortedByDescending { it.deletedAt }
                        .take(500)
                    inMemoryTombstones.clear()
                    inMemoryTombstones.addAll(trimmed)
                }
                inMemoryTombstones.toList()
            }
            settingsRepository.setDeletedNoteTombstonesJson(serializeTombstonesJson(updated))
        }
    }

    suspend fun clearMatchingTombstones(note: NoteEntity, items: List<ChecklistItemEntity>) {
        val cleanTitle = note.title.trim()
        val contentHash = computeContentHash(note.type, note.body, items)
        tombstoneMutex.withLock {
            ensureTombstonesLoadedLocked()
            val changedAndSnapshot: List<DeletedNoteTombstone>? = synchronized(inMemoryTombstones) {
                val removed = inMemoryTombstones.removeAll { t ->
                    t.type == note.type.name &&
                        t.title == cleanTitle &&
                        t.contentHash == contentHash
                }
                if (removed) inMemoryTombstones.toList() else null
            }
            if (changedAndSnapshot != null) {
                settingsRepository.setDeletedNoteTombstonesJson(serializeTombstonesJson(changedAndSnapshot))
            }
        }
    }

    private suspend fun getTombstonesSnapshot(): List<DeletedNoteTombstone> {
        return tombstoneMutex.withLock {
            ensureTombstonesLoadedLocked()
            synchronized(inMemoryTombstones) { inMemoryTombstones.toList() }
        }
    }

    private fun isBackupNoteTombstoned(
        parsed: ParsedBackupNote,
        tombstones: List<DeletedNoteTombstone>
    ): Boolean {
        if (tombstones.isEmpty()) return false
        val cleanTitle = parsed.title.trim()
        val contentHash = computeContentHash(parsed.type, parsed.body, parsed.items)
        return tombstones.any { t ->
            (t.createdAt > 0L && t.createdAt == parsed.createdAt && t.type == parsed.type.name && t.title == cleanTitle) ||
                (t.type == parsed.type.name && t.title == cleanTitle && t.contentHash == contentHash)
        }
    }

    private fun isPlainTextFileTombstoned(
        fileName: String,
        rawContent: String,
        parsed: ParsedBackupNote,
        tombstones: List<DeletedNoteTombstone>
    ): Boolean {
        if (tombstones.isEmpty()) return false
        val lowerFileName = fileName.lowercase()
        val rawHash = sha256Hex(rawContent.trim())
        val parsedTitle = parsed.title.trim()
        val parsedContentHash = computeContentHash(parsed.type, parsed.body, parsed.items)
        return tombstones.any { t ->
            if (t.txtFileName == lowerFileName && t.plainTextHash == rawHash) {
                return@any true
            }
            if (t.txtFileName == lowerFileName && t.title.isNotEmpty()) {
                val trimmed = rawContent.trim()
                val prefix = "${t.title}\n\n"
                if (trimmed.startsWith(prefix)) {
                    val bodyWithoutHeadingHash = sha256Hex(trimmed.removePrefix(prefix).trim())
                    if (bodyWithoutHeadingHash == t.plainTextHash) {
                        return@any true
                    }
                }
            }
            t.type == parsed.type.name && t.title == parsedTitle && t.contentHash == parsedContentHash
        }
    }

    suspend fun awaitPendingLocalFlushes() {
        settingsRepository.awaitPendingWrites()
        awaitPendingSaves()
    }

    private suspend fun awaitPendingBackupsAndSaves() {
        awaitPendingLocalFlushes()
        awaitPendingBackups()
    }

    fun triggerAutoBackupAsync(): Job {
        val job = backgroundScope.launch {
            performAutoBackupIfEnabled()
        }
        pendingBackupJobs.add(job)
        job.invokeOnCompletion {
            pendingBackupJobs.remove(job)
        }
        return job
    }

    suspend fun syncOnStartup(): RestoreResult = withContext(Dispatchers.IO) {
        if (hasCompletedStartupScan) {
            return@withContext RestoreResult.Success(restoredNotes = 0, restoredTags = 0)
        }
        awaitPendingBackupsAndSaves()
        backupMutex.withLock {
            if (hasCompletedStartupScan) {
                return@withLock RestoreResult.Success(restoredNotes = 0, restoredTags = 0)
            }
            runCatching {
                val result = scanConfiguredFolderInternal()
                hasCompletedStartupScan = true
                result
            }.getOrElse { error ->
                hasCompletedStartupScan = true
                RestoreResult.Error(error.localizedMessage ?: "Startup scan failed.")
            }
        }
    }

    suspend fun refreshFromStorage(): RestoreResult = withContext(Dispatchers.IO) {
        awaitPendingBackupsAndSaves()
        backupMutex.withLock {
            runCatching {
                val restoreResult = scanConfiguredFolderInternal()
                hasCompletedStartupScan = true
                if (restoreResult is RestoreResult.Success) {
                    val settings = settingsRepository.settingsFlow.first()
                    val folderUri = settings.backupFolderUri
                    runCatching {
                        if (folderUri.isNullOrBlank()) {
                            writeBackupToDownloadsLocked(settings)
                        } else {
                            writeBackupToTreeLocked(folderUri, settings)
                        }
                    }
                }
                restoreResult
            }.getOrElse { error ->
                hasCompletedStartupScan = true
                RestoreResult.Error(error.localizedMessage ?: "Refresh failed.")
            }
        }
    }

    suspend fun scanAndImportFromTreeUri(treeUriString: String): RestoreResult = withContext(Dispatchers.IO) {
        awaitPendingBackupsAndSaves()
        backupMutex.withLock {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val files = queryTreeFiles(treeUri)
                importFromFileMap(files)
            }.getOrElse { error ->
                RestoreResult.Error(error.localizedMessage ?: "Failed to scan selected folder.")
            }
        }
    }

    suspend fun importExternalTextUri(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveContentDisplayName(uri)
            val rawContent = readTextFromUri(uri)
                ?: error("Unable to read selected text file.")
            val heading = fileName
                .substringAfterLast('/')
                .substringAfterLast(':')
                .replace(Regex("\\.txt$", RegexOption.IGNORE_CASE), "")
                .trim()
            val body = rawContent
                .removePrefix("\uFEFF")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
            saveExternalTextNote(title = heading, body = body)
        }
    }

    suspend fun importSharedPlainText(subject: String?, body: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBody = body
                .removePrefix("\uFEFF")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .trimEnd()
            val cleanSubject = subject?.trim().orEmpty()
            if (cleanBody.isBlank() && cleanSubject.isBlank()) {
                error("Shared text is empty.")
            }
            val heading = cleanSubject.ifBlank { "Shared Note" }
            saveExternalTextNote(title = heading, body = cleanBody)
        }
    }

    private suspend fun saveExternalTextNote(
        title: String,
        body: String
    ): Long {
        val now = System.currentTimeMillis()
        val existingNotes = notesRepository.allNotesFlow.first()
        val matchingExisting = existingNotes.firstOrNull { existing ->
            existing.note.type == NoteType.TEXT &&
                existing.note.title.trim() == title.trim() &&
                existing.note.body.trimEnd() == body.trimEnd()
        }
        if (matchingExisting != null) {
            return matchingExisting.note.id
        }

        val savedId = notesRepository.saveNote(
            note = NoteEntity(
                title = title,
                body = body,
                type = NoteType.TEXT,
                colorIndex = 0,
                isPinned = false,
                createdAt = now,
                updatedAt = now
            ),
            items = emptyList(),
            tagIds = emptyList()
        )
        clearMatchingTombstones(
            note = NoteEntity(
                id = savedId,
                title = title,
                body = body,
                type = NoteType.TEXT
            ),
            items = emptyList()
        )
        triggerAutoBackupAsync()
        return savedId
    }

    private fun resolveContentDisplayName(uri: Uri): String {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).name }?.takeIf { it.isNotBlank() } ?: "Text Note.txt"
        }
        val queried = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        val cleanQueried = queried
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        val cleanLastSegment = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        return cleanQueried ?: cleanLastSegment ?: "Text Note.txt"
    }

    private suspend fun scanConfiguredFolderInternal(): RestoreResult {
        val settings = settingsRepository.settingsFlow.first()
        val folderUri = settings.backupFolderUri
        val files = if (!folderUri.isNullOrBlank()) {
            queryTreeFiles(Uri.parse(folderUri)).ifEmpty { queryDownloadsFiles() }
        } else {
            queryDownloadsFiles()
        }
        return importFromFileMap(files)
    }

    suspend fun performAutoBackupIfEnabled(): BackupResult {
        awaitPendingLocalFlushes()
        val settings = settingsRepository.settingsFlow.first()
        val folderUri = settings.backupFolderUri
        return if (folderUri.isNullOrBlank()) {
            backupToDownloadsSonNoteFolder()
        } else {
            backupToTreeUri(folderUri)
        }
    }

    suspend fun backupToDownloadsSonNoteFolder(): BackupResult = withContext(Dispatchers.IO) {
        awaitPendingLocalFlushes()
        backupMutex.withLock {
            runCatching {
                if (!hasCompletedStartupScan) {
                    runCatching { scanConfiguredFolderInternal() }
                    hasCompletedStartupScan = true
                }
                writeBackupToDownloadsLocked(settingsRepository.settingsFlow.first())
            }.getOrElse { error ->
                BackupResult.Error(error.localizedMessage ?: "Failed to save in $DOWNLOADS_DISPLAY_PATH.")
            }
        }
    }

    private suspend fun writeBackupToDownloadsLocked(settings: AppSettings): BackupResult {
        val (notes, tags, now, desiredFiles) = buildBackupFiles(settings)
        val existingEntries = queryDownloadsFileEntries()
        val existingFiles = existingEntries.associate { it.first to it.second }

        // Remove stale files previously created by Son Note that no longer exist
        existingEntries.forEach { (existingName, existingUri) ->
            if (!desiredFiles.containsKey(existingName)) {
                if (existingUri.scheme == "file") {
                    runCatching { existingUri.path?.let { File(it).delete() } }
                } else {
                    runCatching { context.contentResolver.delete(existingUri, null, null) }
                }
            }
        }

        // Write/update backup JSON and individual note .txt files into Download/Son Note
        desiredFiles.forEach { (fileName, payload) ->
            NoteExporter.writeDownloadsFile(
                context = context,
                fileName = fileName,
                mimeType = payload.first,
                bytes = payload.second,
                existingUri = existingFiles[fileName]
            )
        }

        settingsRepository.setManagedBackupTxtFiles(
            desiredFiles.keys
                .filter { it.endsWith(".txt", ignoreCase = true) }
                .mapTo(HashSet()) { it.lowercase() }
        )

        return BackupResult.Success(
            noteCount = notes.size,
            tagCount = tags.size,
            timestamp = now
        )
    }

    suspend fun backupToTreeUri(treeUriString: String): BackupResult = withContext(Dispatchers.IO) {
        awaitPendingLocalFlushes()
        backupMutex.withLock {
            runCatching {
                if (!hasCompletedStartupScan) {
                    runCatching { scanConfiguredFolderInternal() }
                    hasCompletedStartupScan = true
                }
                writeBackupToTreeLocked(treeUriString, settingsRepository.settingsFlow.first())
            }.getOrElse { error ->
                BackupResult.Error(error.localizedMessage ?: "Backup failed.")
            }
        }
    }

    private suspend fun writeBackupToTreeLocked(
        treeUriString: String,
        settings: AppSettings
    ): BackupResult {
        val treeUri = Uri.parse(treeUriString)
        val (notes, tags, now, desiredFiles) = buildBackupFiles(settings)
        val existingFiles = queryTreeFiles(treeUri)
        val managedTxtNames = settingsRepository.getManagedBackupTxtFiles()
            .mapTo(HashSet()) { it.lowercase() }

        existingFiles[BACKUP_FILE_NAME]?.let { prevJsonUri ->
            val prevJson = readTextFromUri(prevJsonUri)
            if (!prevJson.isNullOrBlank()) {
                runCatching { parseBackupJson(prevJson) }.getOrNull()?.let { prevPayload ->
                    managedTxtNames.addAll(prevPayload.managedTxtFiles)
                }
            }
        }

        val tombstones = getTombstonesSnapshot()
        tombstones.forEach { t ->
            if (t.txtFileName.isNotBlank()) {
                managedTxtNames.add(t.txtFileName.lowercase())
            }
        }

        // Clean up stale Son Note .txt files for notes deleted in-app without touching unrelated user files
        existingFiles.forEach { (existingName, existingUri) ->
            if (!desiredFiles.containsKey(existingName) &&
                existingName.endsWith(".txt", ignoreCase = true)
            ) {
                val lowerName = existingName.lowercase()
                val shouldDelete = if (lowerName in managedTxtNames) {
                    true
                } else {
                    val content = readTextFromUri(existingUri, maxBytes = 64 * 1024)
                    content != null && (
                        isSonNoteFormattedText(content) ||
                            parsePlainTextNote(existingName, content)?.let { parsed ->
                                isPlainTextFileTombstoned(existingName, content, parsed, tombstones)
                            } == true
                        )
                }
                if (shouldDelete) {
                    runCatching {
                        DocumentsContract.deleteDocument(context.contentResolver, existingUri)
                    }
                }
            }
        }

        desiredFiles.forEach { (fileName, payload) ->
            writeTreeFile(
                treeUri = treeUri,
                fileName = fileName,
                mimeType = payload.first,
                bytes = payload.second,
                existingUri = existingFiles[fileName]
            )
        }

        settingsRepository.setManagedBackupTxtFiles(
            desiredFiles.keys
                .filter { it.endsWith(".txt", ignoreCase = true) }
                .mapTo(HashSet()) { it.lowercase() }
        )

        return BackupResult.Success(
            noteCount = notes.size,
            tagCount = tags.size,
            timestamp = now
        )
    }

    private data class PreparedBackupPayload(
        val notes: List<NoteWithItems>,
        val tags: List<TagEntity>,
        val timestamp: Long,
        val files: LinkedHashMap<String, Pair<String, ByteArray>>
    )

    private suspend fun buildBackupFiles(settings: AppSettings): PreparedBackupPayload {
        val notes = notesRepository.allNotesFlow.first()
        val tags = notesRepository.allTagsFlow.first()
        val now = System.currentTimeMillis()
        val json = serializeBackupJson(
            notes = notes,
            tags = tags,
            exportedAt = now,
            settings = settings
        )
        val desiredFiles = LinkedHashMap<String, Pair<String, ByteArray>>()
        desiredFiles[BACKUP_FILE_NAME] = BACKUP_MIME_TYPE to json.toByteArray(Charsets.UTF_8)

        val usedNames = mutableSetOf<String>()
        notes.forEach { entry ->
            val fileName = NoteExporter.assignUniqueFileName(usedNames, entry, ExportFormat.TEXT)
            val textBytes = NoteExporter.formatAsPlainText(entry).toByteArray(Charsets.UTF_8)
            desiredFiles[fileName] = ExportFormat.TEXT.mimeType to textBytes
        }

        return PreparedBackupPayload(
            notes = notes,
            tags = tags,
            timestamp = now,
            files = desiredFiles
        )
    }

    private suspend fun importFromFileMap(files: Map<String, Uri>): RestoreResult {
        if (files.isEmpty()) return RestoreResult.Success(restoredNotes = 0, restoredTags = 0)

        var totalNotes = 0
        var totalTags = 0

        files[BACKUP_FILE_NAME]?.let { jsonUri ->
            val jsonText = readTextFromUri(jsonUri)
            if (!jsonText.isNullOrBlank()) {
                val jsonResult = runCatching { restoreFromJsonString(jsonText) }.getOrNull()
                if (jsonResult is RestoreResult.Success) {
                    totalNotes += jsonResult.restoredNotes
                    totalTags += jsonResult.restoredTags
                }
            }
        }

        val textEntries = files.entries
            .filter { (name, _) -> name.endsWith(".txt", ignoreCase = true) }
            .mapNotNull { (name, uri) ->
                val text = readTextFromUri(uri)
                if (text.isNullOrBlank()) null else name to text
            }

        if (textEntries.isNotEmpty()) {
            val txtResult = importPlainTextFiles(textEntries)
            if (txtResult is RestoreResult.Success) {
                totalNotes += txtResult.restoredNotes
                totalTags += txtResult.restoredTags
            }
        }

        return RestoreResult.Success(restoredNotes = totalNotes, restoredTags = totalTags)
    }

    private fun readTextFromUri(uri: Uri, maxBytes: Int = 2 * 1024 * 1024): String? {
        return runCatching {
            if (uri.scheme == "file") {
                val file = uri.path?.let { File(it) } ?: return null
                if (!file.isFile || file.length() > maxBytes) return null
                file.readText(Charsets.UTF_8)
            } else {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    if (bytes.size > maxBytes) null else bytes.toString(Charsets.UTF_8)
                }
            }
        }.getOrNull()
    }

    suspend fun importPlainTextFiles(textFiles: List<Pair<String, String>>): RestoreResult {
        if (textFiles.isEmpty()) return RestoreResult.Success(0, 0)

        val existingNotes = notesRepository.allNotesFlow.first().toMutableList()
        val tombstones = getTombstonesSnapshot()
        val usedFileNames = mutableSetOf<String>()
        val knownPlainTexts = mutableSetOf<String>()
        existingNotes.forEach { entry ->
            NoteExporter.assignUniqueFileName(usedFileNames, entry, ExportFormat.TEXT)
            knownPlainTexts.add(NoteExporter.formatAsPlainText(entry).trim())
        }

        val existingTags = notesRepository.allTagsFlow.first()
        val tagMap = existingTags.associateBy { it.name.lowercase() }.toMutableMap()
        var nextTagColorIdx = existingTags.size
        var addedNotes = 0
        var addedTags = 0

        textFiles.forEach { (fileName, content) ->
            if (fileName.lowercase() in usedFileNames) return@forEach
            if (content.trim() in knownPlainTexts) return@forEach

            val parsed = parsePlainTextNote(fileName, content) ?: return@forEach
            val latestTombstones = getTombstonesSnapshot().ifEmpty { tombstones }
            if (isPlainTextFileTombstoned(fileName, content, parsed, latestTombstones)) {
                return@forEach
            }
            val alreadyMatches = existingNotes.any { existing ->
                noteMatchesParsed(existing, parsed)
            }
            if (alreadyMatches) return@forEach

            val tagIds = parsed.tagNames.mapNotNull { rawName ->
                val key = rawName.lowercase()
                val existingTag = tagMap[key]
                if (existingTag != null) {
                    existingTag.id
                } else {
                    val newId = notesRepository.createTag(rawName, nextTagColorIdx % 20)
                    nextTagColorIdx++
                    if (newId > 0L) {
                        val created = TagEntity(id = newId, name = rawName, colorIndex = (nextTagColorIdx - 1) % 20)
                        tagMap[key] = created
                        addedTags++
                        newId
                    } else {
                        null
                    }
                }
            }

            val savedId = notesRepository.saveNote(
                note = NoteEntity(
                    title = parsed.title,
                    body = parsed.body,
                    type = parsed.type,
                    colorIndex = parsed.colorIndex,
                    isPinned = parsed.isPinned,
                    headingTextSizeSp = parsed.headingTextSizeSp,
                    textSizeSp = parsed.textSizeSp,
                    textAlignment = parsed.textAlignment,
                    createdAt = parsed.createdAt,
                    updatedAt = parsed.updatedAt
                ),
                items = parsed.items,
                tagIds = tagIds
            )
            notesRepository.getNoteWithItems(savedId)?.let { saved ->
                existingNotes.add(saved)
                knownPlainTexts.add(NoteExporter.formatAsPlainText(saved).trim())
            }
            addedNotes++
        }

        return RestoreResult.Success(restoredNotes = addedNotes, restoredTags = addedTags)
    }

    private fun noteMatchesParsed(existing: NoteWithItems, parsed: ParsedBackupNote): Boolean {
        if (existing.note.type != parsed.type) return false
        if (existing.note.title.trim() != parsed.title.trim()) return false
        return if (parsed.type == NoteType.TEXT) {
            existing.note.body.trim() == parsed.body.trim()
        } else {
            existing.sortedItems.map { it.text.trim() to it.isChecked } ==
                parsed.items.map { it.text.trim() to it.isChecked }
        }
    }

    suspend fun restoreFromJsonString(jsonText: String): RestoreResult {
        val payload = parseBackupJson(jsonText)

        payload.settings?.let { backupSettings ->
            settingsRepository.applyBackupSettingsIfUnconfigured(backupSettings)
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

        // Import notes without duplicating existing notes or resurrecting explicitly deleted notes
        val existingNotes = notesRepository.allNotesFlow.first()
        var restoredCount = 0

        payload.notes.forEach { parsed ->
            val tombstones = getTombstonesSnapshot()
            if (isBackupNoteTombstoned(parsed, tombstones)) {
                return@forEach
            }
            val alreadyExists = existingNotes.any { existing ->
                (existing.note.createdAt == parsed.createdAt &&
                    existing.note.title == parsed.title &&
                    existing.note.type == parsed.type) ||
                    noteMatchesParsed(existing, parsed)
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
                        headingTextSizeSp = parsed.headingTextSizeSp,
                        textSizeSp = parsed.textSizeSp,
                        textAlignment = parsed.textAlignment,
                        createdAt = parsed.createdAt,
                        updatedAt = parsed.updatedAt,
                        contentBlocksJson = parsed.contentBlocksJson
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

    private fun queryDownloadsFileEntries(): List<Pair<String, Uri>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return NoteExporter.legacyDownloadsDir(context).listFiles()
                ?.filter { it.isFile }
                ?.map { it.name to Uri.fromFile(it) }
                ?: emptyList()
        }

        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_FOLDER_NAME"
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME
        )
        val selection =
            "${MediaStore.Downloads.RELATIVE_PATH} = ? OR ${MediaStore.Downloads.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf("$relativePath/", relativePath)
        val result = mutableListOf<Pair<String, Uri>>()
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
                        result.add(name to uri)
                    }
                }
            }
        }
        return result
    }

    private fun queryDownloadsFiles(): Map<String, Uri> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val result = LinkedHashMap<String, Uri>()
            NoteExporter.legacyDownloadsDir(context).listFiles()?.forEach { file ->
                if (file.isFile) {
                    result[file.name] = Uri.fromFile(file)
                }
            }
            return result
        }

        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_FOLDER_NAME"
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME
        )
        val selection =
            "${MediaStore.Downloads.RELATIVE_PATH} = ? OR ${MediaStore.Downloads.RELATIVE_PATH} = ?"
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

    private fun queryTreeFiles(treeUri: Uri): Map<String, Uri> {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        val result = LinkedHashMap<String, Uri>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idIdx >= 0 && nameIdx >= 0) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: continue
                        result[name] = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    }
                }
            }
        }
        return result
    }

    private fun writeTreeFile(
        treeUri: Uri,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        existingUri: Uri?
    ) {
        if (existingUri != null) {
            val updated = runCatching {
                context.contentResolver.openOutputStream(existingUri, "wt")?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: error("Null output stream")
            }.isSuccess
            if (updated) return
        }

        val docUri = NoteExporter.findOrCreateFileInTree(
            context = context,
            treeUri = treeUri,
            fileName = fileName,
            mimeType = mimeType
        ) ?: error("Unable to access the selected storage folder.")

        context.contentResolver.openOutputStream(docUri, "wt")?.use { stream ->
            stream.write(bytes)
            stream.flush()
        } ?: error("Could not open $fileName for writing.")
    }
}
