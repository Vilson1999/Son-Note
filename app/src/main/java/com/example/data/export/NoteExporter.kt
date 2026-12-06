package com.example.data.export

import android.app.Activity
import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.data.backup.NoteBackupManager
import com.example.data.local.ContentBlockKind
import com.example.data.local.DEFAULT_NOTE_TEXT_SIZE_SP
import com.example.data.local.NoteContentBlock
import com.example.data.local.NoteContentCodec
import com.example.data.local.NoteTextAlignment
import com.example.data.local.NoteType
import com.example.data.local.NoteWithItems
import com.example.ui.theme.TagColor
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val subtitle: String
) {
    PDF(
        label = "PDF",
        extension = "pdf",
        mimeType = "application/pdf",
        subtitle = "Formatted multi-page .pdf document"
    ),
    IMAGE(
        label = "Image",
        extension = "png",
        mimeType = "image/png",
        subtitle = "Shareable .png image card"
    ),
    TEXT(
        label = "Text",
        extension = "txt",
        mimeType = "text/plain",
        subtitle = "Clean UTF-8 .txt note"
    )
}

class NoteExporter(private val context: Context) {

    private sealed interface ImageExportEntry {
        data class TextPara(val layout: StaticLayout, val extraGap: Float) : ImageExportEntry
        data class TickRow(val layout: StaticLayout, val checked: Boolean) : ImageExportEntry
    }

    companion object {
        fun buildSuggestedFileName(noteWithItems: NoteWithItems, format: ExportFormat): String {
            val rawTitle = noteWithItems.note.title.trim().ifEmpty { "Untitled Note" }
            val safeTitle = rawTitle
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .replace(Regex("\\s+"), " ")
                .take(100)
                .trim()
                .ifEmpty { "Note" }
            return "$safeTitle.${format.extension}"
        }

        internal fun assignUniqueFileName(
            usedNames: MutableSet<String>,
            entry: NoteWithItems,
            format: ExportFormat
        ): String {
            val suggested = buildSuggestedFileName(entry, format)
            val baseName = suggested.removeSuffix(".${format.extension}")
            var candidate = suggested
            if (!usedNames.add(candidate.lowercase())) {
                candidate = "$baseName (${entry.note.id}).${format.extension}"
                var suffix = 2
                while (!usedNames.add(candidate.lowercase())) {
                    candidate = "$baseName (${entry.note.id}-$suffix).${format.extension}"
                    suffix++
                }
            }
            return candidate
        }

        internal fun legacyDownloadsDir(context: Context): File {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            return File(base, NoteBackupManager.DOWNLOADS_FOLDER_NAME).apply {
                if (!exists()) mkdirs()
            }
        }

        internal fun writeDownloadsFile(
            context: Context,
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
            existingUri: Uri? = null
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                File(legacyDownloadsDir(context), fileName).writeBytes(bytes)
                return
            }

            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/${NoteBackupManager.DOWNLOADS_FOLDER_NAME}"
            val targetUri = existingUri ?: run {
                val selection =
                    "(${MediaStore.Downloads.RELATIVE_PATH} = ? OR ${MediaStore.Downloads.RELATIVE_PATH} = ?) AND ${MediaStore.Downloads.DISPLAY_NAME} = ?"
                val selectionArgs = arrayOf("$relativePath/", relativePath, fileName)
                runCatching {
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

            if (targetUri != null) {
                val updated = runCatching {
                    resolver.openOutputStream(targetUri, "wt")?.use { stream ->
                        stream.write(bytes)
                        stream.flush()
                    } ?: error("Null output stream")
                }.isSuccess
                if (updated) return
                runCatching { resolver.delete(targetUri, null, null) }
            }

            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create $fileName in ${NoteBackupManager.DOWNLOADS_DISPLAY_PATH}.")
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

        internal fun findOrCreateFileInTree(
            context: Context,
            treeUri: Uri,
            fileName: String,
            mimeType: String
        ): Uri? {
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
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            return DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mimeType,
                fileName
            )
        }

        fun formatAsPlainText(
            noteWithItems: NoteWithItems,
            includeHeading: Boolean = false
        ): String {
            val note = noteWithItems.note
            val heading = note.title.trim()
            val blocks = if (note.contentBlocksJson.isNotBlank()) {
                NoteContentCodec.decode(note.contentBlocksJson)
            } else {
                emptyList()
            }
            val content = if (blocks.isNotEmpty() && blocks.any { it.kind == ContentBlockKind.TEXT } && blocks.any { it.kind == ContentBlockKind.TICK }) {
                NoteContentCodec.flattenToPlainText(blocks)
            } else if (note.type == NoteType.TEXT) {
                note.body.trimEnd()
            } else {
                val sb = StringBuilder()
                val pending = noteWithItems.sortedItems.filterNot { it.isChecked }
                val completed = noteWithItems.sortedItems.filter { it.isChecked }
                pending.forEach { item ->
                    sb.appendLine("[ ] ${item.text}")
                }
                completed.forEach { item ->
                    sb.appendLine("[x] ${item.text}")
                }
                sb.toString().trimEnd()
            }

            if (!includeHeading || heading.isEmpty()) {
                return content
            }
            return if (content.isNotEmpty()) {
                "$heading\n\n$content"
            } else {
                heading
            }
        }

        fun renderPdfBytes(
            noteWithItems: NoteWithItems,
            includeHeading: Boolean = true
        ): ByteArray {
            return runCatching {
                renderNativePdfBytes(noteWithItems, includeHeading = includeHeading)
            }.getOrElse {
                renderFallbackPdfBytes(noteWithItems, includeHeading = includeHeading)
            }
        }

        private fun renderNativePdfBytes(
            noteWithItems: NoteWithItems,
            includeHeading: Boolean = true
        ): ByteArray {
            val pageWidth = 595
            val pageHeight = 842
            val marginH = 44f
            val marginTop = 48f
            val marginBottom = 52f
            val contentWidth = (pageWidth - marginH * 2).toInt()

            val pdf = PdfDocument()
            try {
                var pageNumber = 1
                var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                var canvas = page.canvas
                var y = marginTop

            val note = noteWithItems.note
            val titleText = note.title.trim().ifEmpty { "Untitled" }
            val dateText = "Edited ${DateUtils.formatNoteDate(note.updatedAt)}"

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B1C1E")
                textSize = 24f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#63605B")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B1C1E")
                textSize = 12.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val completedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#75726D")
                textSize = 12.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isStrikeThruText = true
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E3DDD2")
                strokeWidth = 1f
            }
            val checkboxStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#63605B")
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            }
            val checkboxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B6B56")
                style = Paint.Style.FILL
            }
            val checkmarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                strokeCap = Paint.Cap.ROUND
            }

            fun drawFooter(targetCanvas: Canvas, currentPageNum: Int) {
                targetCanvas.drawText(
                    "Son Note",
                    marginH,
                    pageHeight - 24f,
                    metaPaint
                )
                val pageLabel = "Page $currentPageNum"
                val w = metaPaint.measureText(pageLabel)
                targetCanvas.drawText(
                    pageLabel,
                    pageWidth - marginH - w,
                    pageHeight - 24f,
                    metaPaint
                )
            }

            fun startNewPage() {
                drawFooter(canvas, pageNumber)
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = marginTop
            }

            if (includeHeading) {
                val titleLayout = buildStaticLayout(
                    text = titleText,
                    paint = titlePaint,
                    width = contentWidth,
                    alignment = note.textAlignment.toStaticLayoutAlignment()
                )
                canvas.save()
                canvas.translate(marginH, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 8f
            }

            // Date + Tag metadata
            val metaLine = buildString {
                append(dateText)
                if (noteWithItems.sortedTags.isNotEmpty()) {
                    append("  •  ")
                    append(noteWithItems.sortedTags.joinToString(", ") { "#${it.name}" })
                }
            }
            val metaLayout = buildStaticLayout(metaLine, metaPaint, contentWidth)
            canvas.save()
            canvas.translate(marginH, y)
            metaLayout.draw(canvas)
            canvas.restore()
            y += metaLayout.height + 12f

            // Divider
            canvas.drawLine(marginH, y, pageWidth - marginH, y, dividerPaint)
            y += 18f

            // Content
            val maxY = pageHeight - marginBottom
            val customBlocks = if (note.contentBlocksJson.isNotBlank()) {
                NoteContentCodec.decode(note.contentBlocksJson, fallbackAlignment = NoteTextAlignment.LEFT)
                    .takeIf { NoteContentCodec.hasMixedOrCustomFormatting(it) || note.textSizeSp != DEFAULT_NOTE_TEXT_SIZE_SP }
            } else {
                null
            }

            fun drawChecklistItemWithSize(
                text: String,
                checked: Boolean,
                sizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
                itemAlignment: NoteTextAlignment = NoteTextAlignment.LEFT
            ) {
                val textWidth = (contentWidth - 24).coerceAtLeast(100)
                val scaledSize = 12.5f * (sizeSp.toFloat() / DEFAULT_NOTE_TEXT_SIZE_SP.toFloat())
                val paint = TextPaint(if (checked) completedPaint else bodyPaint).apply {
                    textSize = scaledSize
                }
                val itemLayout = buildStaticLayout(
                    text = text,
                    paint = paint,
                    width = textWidth,
                    alignment = itemAlignment.toStaticLayoutAlignment()
                )
                val blockHeight = itemLayout.height.toFloat().coerceAtLeast(18f)
                if (y + blockHeight > maxY) {
                    startNewPage()
                }

                val boxSize = 12f
                val boxTop = y + (scaledSize * 0.18f).coerceAtLeast(2f)
                val boxRect = RectF(marginH, boxTop, marginH + boxSize, boxTop + boxSize)
                if (checked) {
                    canvas.drawRoundRect(boxRect, 3f, 3f, checkboxFillPaint)
                    canvas.drawLine(marginH + 3f, boxTop + 6f, marginH + 5.3f, boxTop + 8.5f, checkmarkPaint)
                    canvas.drawLine(marginH + 5.3f, boxTop + 8.5f, marginH + 9.2f, boxTop + 3.6f, checkmarkPaint)
                } else {
                    canvas.drawRoundRect(boxRect, 3f, 3f, checkboxStrokePaint)
                }

                canvas.save()
                canvas.translate(marginH + 22f, y)
                itemLayout.draw(canvas)
                canvas.restore()
                y += blockHeight + 8f
            }

            fun drawTextParagraphs(
                text: String,
                paraSizes: List<Int>,
                paraAlignments: List<NoteTextAlignment>
            ) {
                val paragraphs = text.split("\n")
                paragraphs.forEachIndexed { idx, para ->
                    val sizeSp = paraSizes.getOrElse(idx) { DEFAULT_NOTE_TEXT_SIZE_SP }
                    val scaledSize = 12.5f * (sizeSp.toFloat() / DEFAULT_NOTE_TEXT_SIZE_SP.toFloat())
                    val paraPaint = TextPaint(bodyPaint).apply { textSize = scaledSize }
                    val layoutAlign = paraAlignments
                        .getOrElse(idx) { NoteTextAlignment.LEFT }
                        .toStaticLayoutAlignment()
                    if (para.isEmpty()) {
                        y += (scaledSize * 0.95f).coerceAtLeast(10f)
                        if (y > maxY) startNewPage()
                    } else {
                        val layout = buildStaticLayout(
                            text = para,
                            paint = paraPaint,
                            width = contentWidth,
                            alignment = layoutAlign
                        )
                        if (y + layout.height > maxY && layout.height <= (maxY - marginTop)) {
                            startNewPage()
                        }
                        for (lineIndex in 0 until layout.lineCount) {
                            val lineHeight = layout.getLineBottom(lineIndex) - layout.getLineTop(lineIndex)
                            if (y + lineHeight > maxY) {
                                startNewPage()
                            }
                            val start = layout.getLineStart(lineIndex)
                            val end = layout.getLineEnd(lineIndex)
                            val lineStr = para.substring(start, end)
                            val lineLeft = marginH + layout.getLineLeft(lineIndex)
                            canvas.drawText(lineStr, lineLeft, y - layout.getLineAscent(lineIndex), paraPaint)
                            y += lineHeight
                        }
                        y += 6f
                    }
                }
            }

            if (customBlocks != null) {
                customBlocks.forEach { block ->
                    if (block.kind == ContentBlockKind.TEXT) {
                        if (block.text.isNotEmpty()) {
                            drawTextParagraphs(
                                text = block.text,
                                paraSizes = block.normalizedParagraphSizes(),
                                paraAlignments = block.normalizedParagraphAlignments()
                            )
                        }
                    } else if (block.text.isNotBlank()) {
                        drawChecklistItemWithSize(
                            text = block.text.trim(),
                            checked = block.isChecked,
                            sizeSp = NoteContentBlock.sanitizeSizeSp(block.textSizeSp),
                            itemAlignment = block.alignment
                        )
                    }
                }
            } else if (note.type == NoteType.TEXT) {
                val paragraphs = note.body.ifBlank { "" }.split("\n")
                paragraphs.forEach { para ->
                    if (para.isEmpty()) {
                        y += 12f
                        if (y > maxY) startNewPage()
                    } else {
                        val layout = buildStaticLayout(para, bodyPaint, contentWidth)
                        if (y + layout.height > maxY && layout.height <= (maxY - marginTop)) {
                            startNewPage()
                        }
                        for (lineIndex in 0 until layout.lineCount) {
                            val lineHeight = layout.getLineBottom(lineIndex) - layout.getLineTop(lineIndex)
                            if (y + lineHeight > maxY) {
                                startNewPage()
                            }
                            val start = layout.getLineStart(lineIndex)
                            val end = layout.getLineEnd(lineIndex)
                            val lineStr = para.substring(start, end)
                            canvas.drawText(lineStr, marginH, y - layout.getLineAscent(lineIndex), bodyPaint)
                            y += lineHeight
                        }
                        y += 6f
                    }
                }
            } else {
                val pending = noteWithItems.sortedItems.filterNot { it.isChecked }
                val completed = noteWithItems.sortedItems.filter { it.isChecked }

                pending.forEach { drawChecklistItemWithSize(it.text, checked = false) }
                if (completed.isNotEmpty()) {
                    if (y + 30f > maxY) startNewPage()
                    y += 8f
                    canvas.drawLine(marginH, y, pageWidth - marginH, y, dividerPaint)
                    y += 16f
                    canvas.drawText("Completed (${completed.size})", marginH, y, metaPaint)
                    y += 14f
                    completed.forEach { drawChecklistItemWithSize(it.text, checked = true) }
                }
            }

                drawFooter(canvas, pageNumber)
                pdf.finishPage(page)

                return ByteArrayOutputStream().use { out ->
                    pdf.writeTo(out)
                    out.toByteArray()
                }
            } finally {
                runCatching { pdf.close() }
            }
        }

        private fun renderFallbackPdfBytes(
            noteWithItems: NoteWithItems,
            includeHeading: Boolean = true
        ): ByteArray {
            val lines = formatAsPlainText(noteWithItems, includeHeading = includeHeading)
                .lines()
                .flatMap { line ->
                    if (line.length <= 84) listOf(line)
                    else line.chunked(84)
                }
                .take(45)

            val contentBuilder = StringBuilder().apply {
                append("BT\n/F1 12 Tf\n48 790 Td\n16 TL\n")
                lines.forEachIndexed { index, rawLine ->
                    val escaped = rawLine
                        .replace("\\", "\\\\")
                        .replace("(", "\\(")
                        .replace(")", "\\)")
                        .replace(Regex("[^\\x20-\\x7E]"), "?")
                    if (index == 0) {
                        append("($escaped) Tj\n")
                    } else {
                        append("T* ($escaped) Tj\n")
                    }
                }
                append("ET\n")
            }
            val streamBytes = contentBuilder.toString().toByteArray(Charsets.US_ASCII)

            val out = ByteArrayOutputStream()
            val offsets = mutableListOf<Int>()
            fun writeAscii(text: String) {
                out.write(text.toByteArray(Charsets.US_ASCII))
            }

            writeAscii("%PDF-1.4\n")
            offsets.add(out.size())
            writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
            offsets.add(out.size())
            writeAscii("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")
            offsets.add(out.size())
            writeAscii("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n")
            offsets.add(out.size())
            writeAscii("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")
            offsets.add(out.size())
            writeAscii("5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n")
            out.write(streamBytes)
            writeAscii("\nendstream\nendobj\n")

            val xrefStart = out.size()
            writeAscii("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
            offsets.forEach { offset ->
                writeAscii(String.format(Locale.US, "%010d 00000 n \n", offset))
            }
            writeAscii("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
            return out.toByteArray()
        }

        fun renderImageBytes(
            noteWithItems: NoteWithItems,
            isDark: Boolean = false,
            includeHeading: Boolean = true
        ): ByteArray {
            val width = 1080
            val outerPad = 48f
            val cardPadH = 56f
            val contentWidth = (width - outerPad * 2 - cardPadH * 2).toInt()
            val note = noteWithItems.note

            val outerBg = if (isDark) Color.parseColor("#121417") else Color.parseColor("#F4EFE6")
            val cardBg = if (isDark) Color.parseColor("#1B1F24") else Color.WHITE
            val primaryText = if (isDark) Color.parseColor("#EBE8E2") else Color.parseColor("#1B1C1E")
            val mutedText = if (isDark) Color.parseColor("#A09C94") else Color.parseColor("#63605B")
            val dividerColor = if (isDark) Color.parseColor("#313740") else Color.parseColor("#E3DDD2")

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryText
                textSize = 54f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryText
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val completedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isStrikeThruText = true
            }

            val titleText = note.title.trim().ifEmpty { "Untitled" }
            val titleLayout = if (includeHeading) {
                buildStaticLayout(
                    text = titleText,
                    paint = titlePaint,
                    width = contentWidth,
                    alignment = note.textAlignment.toStaticLayoutAlignment()
                )
            } else {
                null
            }
            val metaLine = "Edited ${DateUtils.formatNoteDate(note.updatedAt)}"
            val metaLayout = buildStaticLayout(metaLine, metaPaint, contentWidth)

            val pending = noteWithItems.sortedItems.filterNot { it.isChecked }
            val completed = noteWithItems.sortedItems.filter { it.isChecked }
            val checklistTextWidth = (contentWidth - 52).coerceAtLeast(200)

            val customBlocks = if (note.contentBlocksJson.isNotBlank()) {
                NoteContentCodec.decode(note.contentBlocksJson, fallbackAlignment = NoteTextAlignment.LEFT)
                    .takeIf { NoteContentCodec.hasMixedOrCustomFormatting(it) || note.textSizeSp != DEFAULT_NOTE_TEXT_SIZE_SP }
            } else {
                null
            }

            val customEntries = customBlocks?.let { blocks ->
                val list = mutableListOf<ImageExportEntry>()
                blocks.forEach { block ->
                    if (block.kind == ContentBlockKind.TEXT) {
                        val sizes = block.normalizedParagraphSizes()
                        val aligns = block.normalizedParagraphAlignments()
                        block.text.split("\n").forEachIndexed { idx, para ->
                            val sizeSp = sizes.getOrElse(idx) { DEFAULT_NOTE_TEXT_SIZE_SP }
                            val scaled = 32f * (sizeSp.toFloat() / DEFAULT_NOTE_TEXT_SIZE_SP.toFloat())
                            val layoutAlign = aligns.getOrElse(idx) { NoteTextAlignment.LEFT }.toStaticLayoutAlignment()
                            if (para.isEmpty()) {
                                val emptyLayout = buildStaticLayout(
                                    text = " ",
                                    paint = TextPaint(bodyPaint).apply { textSize = scaled },
                                    width = contentWidth,
                                    alignment = layoutAlign
                                )
                                list.add(ImageExportEntry.TextPara(emptyLayout, 8f))
                            } else {
                                val paint = TextPaint(bodyPaint).apply { textSize = scaled }
                                list.add(
                                    ImageExportEntry.TextPara(
                                        buildStaticLayout(para, paint, contentWidth, alignment = layoutAlign),
                                        12f
                                    )
                                )
                            }
                        }
                    } else if (block.text.isNotBlank()) {
                        val sizeSp = NoteContentBlock.sanitizeSizeSp(block.textSizeSp)
                        val scaled = 32f * (sizeSp.toFloat() / DEFAULT_NOTE_TEXT_SIZE_SP.toFloat())
                        val paint = TextPaint(if (block.isChecked) completedPaint else bodyPaint).apply {
                            textSize = scaled
                        }
                        list.add(
                            ImageExportEntry.TickRow(
                                layout = buildStaticLayout(
                                    text = block.text.trim(),
                                    paint = paint,
                                    width = checklistTextWidth,
                                    alignment = block.alignment.toStaticLayoutAlignment()
                                ),
                                checked = block.isChecked
                            )
                        )
                    }
                }
                list
            }

            val bodyLayout = if (customEntries == null && note.type == NoteType.TEXT && note.body.isNotBlank()) {
                buildStaticLayout(note.body.trimEnd(), bodyPaint, contentWidth)
            } else {
                null
            }
            val pendingLayouts = if (customEntries == null) {
                pending.map { buildStaticLayout(it.text, bodyPaint, checklistTextWidth) }
            } else {
                emptyList()
            }
            val completedLayouts = if (customEntries == null) {
                completed.map { buildStaticLayout(it.text, completedPaint, checklistTextWidth) }
            } else {
                emptyList()
            }

            var cardContentHeight = 64f
            if (titleLayout != null) {
                cardContentHeight += titleLayout.height + 16f
            }
            cardContentHeight += metaLayout.height + 16f
            if (noteWithItems.sortedTags.isNotEmpty()) cardContentHeight += 56f
            cardContentHeight += 36f // divider + gap

            if (customEntries != null) {
                if (customEntries.isEmpty()) {
                    cardContentHeight += 80f
                } else {
                    customEntries.forEach { entry ->
                        cardContentHeight += when (entry) {
                            is ImageExportEntry.TextPara -> entry.layout.height + entry.extraGap
                            is ImageExportEntry.TickRow -> entry.layout.height.coerceAtLeast(36) + 20f
                        }
                    }
                    cardContentHeight += 24f
                }
            } else if (note.type == NoteType.TEXT) {
                cardContentHeight += (bodyLayout?.height ?: 80) + 40f
            } else {
                pendingLayouts.forEach { cardContentHeight += it.height.coerceAtLeast(36) + 20f }
                if (completedLayouts.isNotEmpty()) {
                    cardContentHeight += 64f
                    completedLayouts.forEach { cardContentHeight += it.height.coerceAtLeast(36) + 20f }
                }
                if (pendingLayouts.isEmpty() && completedLayouts.isEmpty()) {
                    cardContentHeight += 60f
                }
            }
            cardContentHeight += 76f // footer

            val totalHeight = (outerPad * 2 + cardContentHeight).toInt().coerceIn(720, 4200)
            val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            canvas.drawColor(outerBg)

            val cardRect = RectF(outerPad, outerPad, width - outerPad, totalHeight - outerPad)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dividerColor
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)
            canvas.drawRoundRect(cardRect, 36f, 36f, borderPaint)

            val left = outerPad + cardPadH
            var y = outerPad + 56f

            if (titleLayout != null) {
                canvas.save()
                canvas.translate(left, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 14f
            }

            canvas.save()
            canvas.translate(left, y)
            metaLayout.draw(canvas)
            canvas.restore()
            y += metaLayout.height + 18f

            if (noteWithItems.sortedTags.isNotEmpty()) {
                var tagX = left
                noteWithItems.sortedTags.take(4).forEach { tag ->
                    val tagColor = TagColor.fromIndex(tag.colorIndex)
                    val pillBg = if (isDark) tagColor.darkBg.toArgb() else tagColor.lightBg.toArgb()
                    val pillFg = if (isDark) tagColor.darkFg.toArgb() else tagColor.lightFg.toArgb()
                    val pillTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = pillFg
                        textSize = 24f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val pillW = pillTextPaint.measureText(tag.name) + 34f
                    if (tagX + pillW <= width - outerPad - cardPadH) {
                        val pillRect = RectF(tagX, y, tagX + pillW, y + 40f)
                        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg }
                        canvas.drawRoundRect(pillRect, 20f, 20f, pillPaint)
                        canvas.drawText(tag.name, tagX + 17f, y + 28f, pillTextPaint)
                        tagX += pillW + 12f
                    }
                }
                y += 56f
            }

            val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dividerColor
                strokeWidth = 2f
            }
            canvas.drawLine(left, y, width - outerPad - cardPadH, y, divPaint)
            y += 28f

            val checkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            val checkFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B6B56")
                style = Paint.Style.FILL
            }
            val checkMark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
                strokeCap = Paint.Cap.ROUND
            }

            val contentBottomLimit = totalHeight - outerPad - 82f
            fun drawRow(layout: StaticLayout, checked: Boolean) {
                if (y + layout.height > contentBottomLimit) return
                val boxTop = y + 6f
                val boxSize = 28f
                val boxRect = RectF(left, boxTop, left + boxSize, boxTop + boxSize)
                if (checked) {
                    canvas.drawRoundRect(boxRect, 7f, 7f, checkFill)
                    canvas.drawLine(left + 7f, boxTop + 14f, left + 12.5f, boxTop + 20f, checkMark)
                    canvas.drawLine(left + 12.5f, boxTop + 20f, left + 21.5f, boxTop + 8.5f, checkMark)
                } else {
                    canvas.drawRoundRect(boxRect, 7f, 7f, checkStroke)
                }
                canvas.save()
                canvas.translate(left + 48f, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height.coerceAtLeast(36) + 20f
            }

            if (customEntries != null) {
                customEntries.forEach { entry ->
                    when (entry) {
                        is ImageExportEntry.TextPara -> {
                            if (y + entry.layout.height <= contentBottomLimit) {
                                canvas.save()
                                canvas.translate(left, y)
                                entry.layout.draw(canvas)
                                canvas.restore()
                            }
                            y += entry.layout.height + entry.extraGap
                        }
                        is ImageExportEntry.TickRow -> drawRow(entry.layout, entry.checked)
                    }
                }
            } else if (note.type == NoteType.TEXT) {
                if (bodyLayout != null) {
                    canvas.save()
                    canvas.clipRect(left, y, width - outerPad - cardPadH, contentBottomLimit)
                    canvas.translate(left, y)
                    bodyLayout.draw(canvas)
                    canvas.restore()
                }
            } else {
                pendingLayouts.forEach { drawRow(it, checked = false) }
                if (completedLayouts.isNotEmpty() && y + 48f < contentBottomLimit) {
                    y += 10f
                    canvas.drawLine(left, y, width - outerPad - cardPadH, y, divPaint)
                    y += 28f
                    canvas.drawText("Completed (${completed.size})", left, y, metaPaint)
                    y += 24f
                    completedLayouts.forEach { drawRow(it, checked = true) }
                }
            }

            canvas.drawText(
                "Son Note",
                left,
                totalHeight - outerPad - 30f,
                metaPaint
            )

            return ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                bitmap.recycle()
                out.toByteArray()
            }
        }

        private fun NoteTextAlignment.toStaticLayoutAlignment(): Layout.Alignment = when (this) {
            NoteTextAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
            NoteTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            NoteTextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        private fun buildStaticLayout(
            text: String,
            paint: TextPaint,
            width: Int,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): StaticLayout {
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
                .setAlignment(alignment)
                .setLineSpacing(0f, 1.25f)
                .setIncludePad(false)
                .build()
        }
    }

    suspend fun exportToUri(
        uri: Uri,
        noteWithItems: NoteWithItems,
        format: ExportFormat,
        isDark: Boolean,
        includeHeading: Boolean = format != ExportFormat.TEXT
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes: ByteArray = when (format) {
                ExportFormat.TEXT -> formatAsPlainText(noteWithItems, includeHeading = includeHeading)
                    .toByteArray(Charsets.UTF_8)
                ExportFormat.PDF -> renderPdfBytes(noteWithItems, includeHeading = includeHeading)
                ExportFormat.IMAGE -> renderImageBytes(
                    noteWithItems,
                    isDark = isDark,
                    includeHeading = includeHeading
                )
            }
            context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                stream.write(bytes)
                stream.flush()
            } ?: error("Unable to open destination file.")
        }
    }

    suspend fun saveNoteToSelectedLocation(
        noteWithItems: NoteWithItems,
        format: ExportFormat,
        isDark: Boolean,
        backupFolderUri: String?,
        backupFolderName: String,
        includeHeading: Boolean = format != ExportFormat.TEXT
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = buildSuggestedFileName(noteWithItems, format)
            val bytes = when (format) {
                ExportFormat.TEXT -> formatAsPlainText(noteWithItems, includeHeading = includeHeading)
                    .toByteArray(Charsets.UTF_8)
                ExportFormat.PDF -> renderPdfBytes(noteWithItems, includeHeading = includeHeading)
                ExportFormat.IMAGE -> renderImageBytes(
                    noteWithItems,
                    isDark = isDark,
                    includeHeading = includeHeading
                )
            }

            if (!backupFolderUri.isNullOrBlank()) {
                val treeUri = Uri.parse(backupFolderUri)
                val docUri = findOrCreateFileInTree(
                    context = context,
                    treeUri = treeUri,
                    fileName = fileName,
                    mimeType = format.mimeType
                ) ?: error("Unable to access the selected storage folder.")
                context.contentResolver.openOutputStream(docUri, "wt")?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: error("Unable to write $fileName.")
                NoteBackupManager.formatStorageLocationPath(
                    treeUriString = backupFolderUri,
                    displayName = backupFolderName
                )
            } else {
                writeDownloadsFile(
                    context = context,
                    fileName = fileName,
                    mimeType = format.mimeType,
                    bytes = bytes
                )
                NoteBackupManager.DOWNLOADS_DISPLAY_PATH
            }
        }
    }

    suspend fun createBatchShareIntent(
        notes: List<NoteWithItems>,
        format: ExportFormat,
        isDark: Boolean,
        includeHeading: Boolean = format != ExportFormat.TEXT
    ): Result<Intent> = withContext(Dispatchers.IO) {
        if (notes.isEmpty()) return@withContext Result.failure(IllegalArgumentException("No notes selected"))

        runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            exportsDir.listFiles()?.forEach { old -> old.delete() }

            val uris = ArrayList<Uri>(notes.size)
            val usedNames = mutableSetOf<String>()
            notes.forEach { entry ->
                val candidate = assignUniqueFileName(usedNames, entry, format)
                val bytes = when (format) {
                    ExportFormat.PDF -> renderPdfBytes(entry, includeHeading = includeHeading)
                    ExportFormat.IMAGE -> renderImageBytes(
                        entry,
                        isDark = isDark,
                        includeHeading = includeHeading
                    )
                    ExportFormat.TEXT -> formatAsPlainText(entry, includeHeading = includeHeading)
                        .toByteArray(Charsets.UTF_8)
                }
                val file = File(exportsDir, candidate)
                file.writeBytes(bytes)
                uris.add(
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                )
            }

            val sendIntent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = format.mimeType
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    putExtra(Intent.EXTRA_SUBJECT, notes.first().note.title.ifBlank { "Son Note" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val clipData = ClipData.newRawUri(null, uris.first()).apply {
                    for (i in 1 until uris.size) {
                        addItem(ClipData.Item(uris[i]))
                    }
                }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = format.mimeType
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_SUBJECT, "${notes.size} Notes from Son Note")
                    this.clipData = clipData
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooserTitle = if (notes.size == 1) {
                "Share as ${format.label}"
            } else {
                "Share ${notes.size} notes as ${format.label}"
            }
            Intent.createChooser(sendIntent, chooserTitle)
        }
    }

    fun printNote(activityContext: Context, noteWithItems: NoteWithItems): Result<Unit> {
        return runCatching {
            val hostContext = findActivity(activityContext) ?: activityContext
            val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: error("Print service is unavailable on this device.")
            val jobName = noteWithItems.note.title.trim().ifEmpty { "Son Note" }
            val fileName = buildSuggestedFileName(noteWithItems, ExportFormat.PDF)

            val adapter = object : PrintDocumentAdapter() {
                private var pdfBytes: ByteArray? = null

                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    pdfBytes = renderPdfBytes(noteWithItems)
                    val info = PrintDocumentInfo.Builder(fileName)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    try {
                        val bytes = pdfBytes ?: renderPdfBytes(noteWithItems)
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            output.write(bytes)
                            output.flush()
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (t: Throwable) {
                        callback.onWriteFailed(t.localizedMessage ?: "Unable to print note.")
                    }
                }
            }

            printManager.print(jobName, adapter, null)
        }
    }

    private tailrec fun findActivity(context: Context): Activity? {
        return when (context) {
            is Activity -> context
            is ContextWrapper -> findActivity(context.baseContext)
            else -> null
        }
    }
}
