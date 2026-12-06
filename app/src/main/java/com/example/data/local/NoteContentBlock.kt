package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject

enum class ContentBlockKind {
    TEXT,
    TICK
}

data class NoteContentBlock(
    val kind: ContentBlockKind,
    val text: String,
    val isChecked: Boolean = false,
    val textSizeSp: Int = DEFAULT_NOTE_TEXT_SIZE_SP,
    val paragraphSizesSp: List<Int> = emptyList(),
    val alignment: NoteTextAlignment = NoteTextAlignment.LEFT,
    val paragraphAlignments: List<NoteTextAlignment> = emptyList()
) {
    fun normalizedParagraphSizes(): List<Int> {
        val paraCount = text.split('\n').size.coerceAtLeast(1)
        val fallback = sanitizeSizeSp(textSizeSp)
        return List(paraCount) { idx ->
            sanitizeSizeSp(paragraphSizesSp.getOrElse(idx) { fallback })
        }
    }

    fun normalizedParagraphAlignments(defaultAlignment: NoteTextAlignment = alignment): List<NoteTextAlignment> {
        val paraCount = text.split('\n').size.coerceAtLeast(1)
        return List(paraCount) { idx ->
            paragraphAlignments.getOrElse(idx) { defaultAlignment }
        }
    }

    companion object {
        fun sanitizeSizeSp(sizeSp: Int): Int {
            return if (sizeSp in AVAILABLE_NOTE_TEXT_SIZES) {
                sizeSp
            } else if (sizeSp > 0) {
                sizeSp.coerceIn(12, 40)
            } else {
                DEFAULT_NOTE_TEXT_SIZE_SP
            }
        }

        fun sanitizeAlignment(
            rawName: String?,
            fallback: NoteTextAlignment = NoteTextAlignment.LEFT
        ): NoteTextAlignment {
            if (rawName.isNullOrBlank()) return fallback
            return runCatching { NoteTextAlignment.valueOf(rawName) }.getOrDefault(fallback)
        }
    }
}

object NoteContentCodec {

    fun encode(blocks: List<NoteContentBlock>): String {
        if (blocks.isEmpty()) return ""
        val array = JSONArray()
        blocks.forEach { block ->
            val obj = JSONObject().apply {
                put("kind", block.kind.name)
                put("text", block.text)
                if (block.kind == ContentBlockKind.TICK) {
                    put("checked", block.isChecked)
                    put("size", NoteContentBlock.sanitizeSizeSp(block.textSizeSp))
                    put("align", block.alignment.name)
                } else {
                    val sizes = block.normalizedParagraphSizes()
                    put("size", sizes.firstOrNull() ?: DEFAULT_NOTE_TEXT_SIZE_SP)
                    val sizesArr = JSONArray()
                    sizes.forEach { sizesArr.put(it) }
                    put("paraSizes", sizesArr)

                    val aligns = block.normalizedParagraphAlignments()
                    put("align", aligns.firstOrNull()?.name ?: NoteTextAlignment.LEFT.name)
                    val alignsArr = JSONArray()
                    aligns.forEach { alignsArr.put(it.name) }
                    put("paraAligns", alignsArr)
                }
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(
        json: String?,
        fallbackAlignment: NoteTextAlignment = NoteTextAlignment.LEFT
    ): List<NoteContentBlock> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            val result = ArrayList<NoteContentBlock>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val kindStr = obj.optString("kind", ContentBlockKind.TEXT.name)
                val kind = runCatching { ContentBlockKind.valueOf(kindStr) }
                    .getOrDefault(ContentBlockKind.TEXT)
                val text = obj.optString("text", "")
                val size = NoteContentBlock.sanitizeSizeSp(
                    obj.optInt("size", DEFAULT_NOTE_TEXT_SIZE_SP)
                )
                val blockAlign = NoteContentBlock.sanitizeAlignment(
                    obj.optString("align", fallbackAlignment.name),
                    fallback = fallbackAlignment
                )
                if (kind == ContentBlockKind.TICK) {
                    result.add(
                        NoteContentBlock(
                            kind = ContentBlockKind.TICK,
                            text = text,
                            isChecked = obj.optBoolean("checked", false),
                            textSizeSp = size,
                            alignment = blockAlign
                        )
                    )
                } else {
                    val paraArr = obj.optJSONArray("paraSizes")
                    val paraSizes = mutableListOf<Int>()
                    if (paraArr != null) {
                        for (p in 0 until paraArr.length()) {
                            paraSizes.add(
                                NoteContentBlock.sanitizeSizeSp(
                                    paraArr.optInt(p, size)
                                )
                            )
                        }
                    }

                    val paraAlignArr = obj.optJSONArray("paraAligns")
                    val paraAligns = mutableListOf<NoteTextAlignment>()
                    if (paraAlignArr != null) {
                        for (p in 0 until paraAlignArr.length()) {
                            paraAligns.add(
                                NoteContentBlock.sanitizeAlignment(
                                    paraAlignArr.optString(p),
                                    fallback = blockAlign
                                )
                            )
                        }
                    }

                    result.add(
                        NoteContentBlock(
                            kind = ContentBlockKind.TEXT,
                            text = text,
                            isChecked = false,
                            textSizeSp = size,
                            paragraphSizesSp = paraSizes,
                            alignment = blockAlign,
                            paragraphAlignments = paraAligns
                        )
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    fun resolveBlocks(noteWithItems: NoteWithItems): List<NoteContentBlock> {
        val decoded = decode(
            json = noteWithItems.note.contentBlocksJson,
            fallbackAlignment = NoteTextAlignment.LEFT
        )
        if (decoded.isNotEmpty()) {
            return decoded
        }
        val baseSize = NoteContentBlock.sanitizeSizeSp(noteWithItems.note.textSizeSp)
        val defaultBodyAlign = NoteTextAlignment.LEFT
        return if (noteWithItems.note.type == NoteType.CHECKLIST) {
            noteWithItems.sortedItems.map { item ->
                NoteContentBlock(
                    kind = ContentBlockKind.TICK,
                    text = item.text,
                    isChecked = item.isChecked,
                    textSizeSp = baseSize,
                    alignment = defaultBodyAlign
                )
            }
        } else {
            val body = noteWithItems.note.body
            val paraCount = body.split('\n').size.coerceAtLeast(1)
            listOf(
                NoteContentBlock(
                    kind = ContentBlockKind.TEXT,
                    text = body,
                    textSizeSp = baseSize,
                    paragraphSizesSp = List(paraCount) { baseSize },
                    alignment = defaultBodyAlign,
                    paragraphAlignments = List(paraCount) { defaultBodyAlign }
                )
            )
        }
    }

    fun hasMixedOrCustomFormatting(blocks: List<NoteContentBlock>): Boolean {
        if (blocks.isEmpty()) return false
        val hasText = blocks.any { it.kind == ContentBlockKind.TEXT }
        val hasTick = blocks.any { it.kind == ContentBlockKind.TICK }
        if (hasText && hasTick) return true
        val distinctSizes = blocks.flatMap { block ->
            if (block.kind == ContentBlockKind.TEXT) {
                block.normalizedParagraphSizes()
            } else {
                listOf(NoteContentBlock.sanitizeSizeSp(block.textSizeSp))
            }
        }.distinct()
        if (distinctSizes.size > 1) return true

        val distinctAligns = blocks.flatMap { block ->
            if (block.kind == ContentBlockKind.TEXT) {
                block.normalizedParagraphAlignments()
            } else {
                listOf(block.alignment)
            }
        }.distinct()
        return distinctAligns.size > 1 || distinctAligns.any { it != NoteTextAlignment.LEFT }
    }

    fun flattenToPlainText(blocks: List<NoteContentBlock>): String {
        val out = mutableListOf<String>()
        blocks.forEach { block ->
            if (block.kind == ContentBlockKind.TEXT) {
                if (block.text.isNotEmpty()) {
                    out.add(block.text.trimEnd())
                }
            } else if (block.text.isNotBlank()) {
                val mark = if (block.isChecked) "[x]" else "[ ]"
                out.add("$mark ${block.text.trim()}")
            }
        }
        return out.joinToString("\n").trimEnd()
    }
}
