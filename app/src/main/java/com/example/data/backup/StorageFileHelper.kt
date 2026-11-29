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
import com.example.data.local.NoteWithItems

internal object StorageFileHelper {
    const val DOWNLOADS_FOLDER_NAME = "Son Note"
    const val DOWNLOADS_DISPLAY_PATH = "Download/Son Note"

    private val downloadsRelativePath: String
        get() = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_FOLDER_NAME"

    fun buildUniqueFileNames(
        notes: List<NoteWithItems>,
        format: ExportFormat
    ): List<Pair<NoteWithItems, String>> {
        val used = mutableSetOf<String>()
        val extSuffix = ".${format.extension}"
        return notes.map { entry ->
            val suggested = NoteExporter.buildSuggestedFileName(entry, format)
            val baseName = suggested.removeSuffix(extSuffix)
            var candidate = suggested
            if (!used.add(candidate.lowercase())) {
                candidate = "$baseName (${entry.note.id})$extSuffix"
                var suffix = 2
                while (!used.add(candidate.lowercase())) {
                    candidate = "$baseName (${entry.note.id}-$suffix)$extSuffix"
                    suffix++
                }
            }
            entry to candidate
        }
    }

    fun findFileInTree(context: Context, treeUri: Uri, fileName: String): Uri? {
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
                if (name == fileName && idIdx >= 0) {
                    val docId = cursor.getString(idIdx)
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    fun findOrCreateFileInTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        mimeType: String
    ): Uri? {
        findFileInTree(context, treeUri, fileName)?.let { return it }
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        return DocumentsContract.createDocument(
            context.contentResolver,
            parentDocUri,
            mimeType,
            fileName
        )
    }

    fun queryDownloadsFiles(context: Context): Map<String, Uri> {
        val resolver = context.contentResolver
        val relativePath = downloadsRelativePath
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

    fun writeDownloadsFile(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        existingFiles: Map<String, Uri>? = null
    ) {
        val resolver = context.contentResolver
        val relativePath = downloadsRelativePath
        val existingUri = if (existingFiles != null) {
            existingFiles[fileName]
        } else {
            findDownloadsFileUri(context, fileName)
        }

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

    private fun findDownloadsFileUri(context: Context, fileName: String): Uri? {
        val resolver = context.contentResolver
        val relativePath = downloadsRelativePath
        val selection =
            "(${MediaStore.Downloads.RELATIVE_PATH} = ? OR ${MediaStore.Downloads.RELATIVE_PATH} = ?) AND ${MediaStore.Downloads.DISPLAY_NAME} = ?"
        val selectionArgs = arrayOf("$relativePath/", relativePath, fileName)
        return runCatching {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID),
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Downloads._ID)
                if (cursor.moveToFirst() && idIdx >= 0) {
                    ContentUris.withAppendedId(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        cursor.getLong(idIdx)
                    )
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
