package studio.script.compiler.bind

internal enum class ClipLineKind { SPEECH, SOUND, SEEN }
internal data class ClipLine(val startMs: Int, val kind: ClipLineKind, val speaker: String?, val source: String)
internal data class KeyedLine(val line: ClipLine, val key: String)
internal data class ClipWords(
    val rows: List<KeyedLine> = emptyList(),
    val owed: List<String> = emptyList(),
    val error: String? = null,
)

/** Both files use independent, strictly increasing timestamps before the exclusive end. */
internal inline fun timedRows(
    durationMs: Long,
    words: String?,
    seen: String?,
    spoken: Boolean,
    fail: (String) -> Nothing,
): List<ClipLine> {
    val rows = mutableListOf<ClipLine>()
    for ((description, file) in listOf(false to words, true to seen)) {
        var previous = -1
        if (file.isNullOrBlank()) continue
        for (line in file.lineSequence()) {
            if (line.isBlank()) continue
            val fields = line.split('\t')
            val stamp = fields.first()
            val start = stamp.takeIf { it.all { c -> c in '0'..'9' } }?.toIntOrNull()
                ?: fail("CLIP_WORDS_FORMAT")
            if (start >= durationMs) fail("BIND_CLIP_TIME")
            if (start <= previous) fail("CLIP_WORDS_ORDER")
            previous = start
            val text = fields.last()
            if (text.isBlank()) fail("CLIP_WORDS_FORMAT")
            rows += when {
                description && fields.size == 2 -> ClipLine(start, ClipLineKind.SEEN, null, text)
                description -> fail("CLIP_WORDS_FORMAT")
                fields.size == 2 && text.startsWith('[') && text.endsWith(']') &&
                    text.drop(1).dropLast(1).isNotBlank() -> ClipLine(start, ClipLineKind.SOUND, null, text)
                fields.size == 3 && fields[1].isNotBlank() && spoken ->
                    ClipLine(start, ClipLineKind.SPEECH, fields[1], text)
                else -> fail("CLIP_WORDS_FORMAT")
            }
        }
    }
    return rows
}
