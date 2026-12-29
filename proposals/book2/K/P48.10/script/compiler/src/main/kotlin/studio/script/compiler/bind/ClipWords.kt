package studio.script.compiler.bind

internal enum class ClipLineKind { SPEECH, SOUND, SEEN }
internal data class ClipLine(val startMs: Int, val kind: ClipLineKind, val speaker: String?, val source: String)
internal data class KeyedLine(val line: ClipLine, val key: String)
internal data class ClipWords(
    val rows: List<KeyedLine> = emptyList(),
    val owed: List<String> = emptyList(),
    val error: String? = null,
)

/** In-memory writer input. Supply a P42.02 allocator scoped to the whole episode. */
internal fun ClipBinding.words(
    durationMs: Long,
    words: String?,
    seen: String?,
    release: Boolean,
    allocate: (List<ClipLine>) -> List<String>,
): ClipWords {
    if (!clipId.matches(id)) return ClipWords(error = "BIND_CLIP")
    if (durationMs !in 1L..90_000L) return ClipWords(error = "BIND_CLIP_TIME")
    val rows = mutableListOf<ClipLine>()
    for ((description, file) in listOf(false to words, true to seen)) {
        var previous = -1
        if (file.isNullOrBlank()) continue
        for (line in file.lineSequence()) {
            if (line.isBlank()) continue
            val fields = line.split('\t')
            val stamp = fields.first()
            val start = stamp.takeIf { it.all { c -> c in '0'..'9' } }?.toIntOrNull()
                ?: return ClipWords(error = "CLIP_WORDS_FORMAT")
            if (start >= durationMs) return ClipWords(error = "BIND_CLIP_TIME")
            if (start <= previous) return ClipWords(error = "CLIP_WORDS_ORDER")
            previous = start
            val text = fields.last()
            if (text.isBlank()) return ClipWords(error = "CLIP_WORDS_FORMAT")
            rows += when {
                description && fields.size == 2 -> ClipLine(start, ClipLineKind.SEEN, null, text)
                description -> return ClipWords(error = "CLIP_WORDS_FORMAT")
                fields.size == 2 && text.startsWith('[') && text.endsWith(']') &&
                    text.drop(1).dropLast(1).isNotBlank() -> ClipLine(start, ClipLineKind.SOUND, null, text)
                fields.size == 3 && fields[1].isNotBlank() && spoken ->
                    ClipLine(start, ClipLineKind.SPEECH, fields[1], text)
                else -> return ClipWords(error = "CLIP_WORDS_FORMAT")
            }
        }
    }
    val missingSpeech = spoken && rows.none { it.kind == ClipLineKind.SPEECH }
    val owed = buildList {
        if (missingSpeech) add("clips/$id.words.txt")
        if (seen.isNullOrBlank()) add("clips/$id.seen.txt")
    }
    if (release && owed.isNotEmpty()) {
        return ClipWords(owed = owed, error = if (missingSpeech) "CLIP_WORDS_MISSING" else "CLIP_SEEN_MISSING")
    }
    val keys = allocate(rows.toList())
    if (keys.size != rows.size || keys.toSet().size != keys.size || keys.any { it.isBlank() }) {
        return ClipWords(owed = owed, error = "CLIP_TEXT_KEY")
    }
    return ClipWords(rows.zip(keys, ::KeyedLine), owed)
}
