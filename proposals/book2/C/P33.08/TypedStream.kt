package studio.engine.session

import studio.script.compiler.bind.StreamWords
import studio.script.compiler.bind.bindStream
import studio.script.compiler.bind.streamItem
import studio.script.model.AppDef
import studio.script.model.StreamDef
import studio.script.model.ir.Op
import studio.script.model.ir.StreamCueKind.*

/** JVM bridge only. The host resolves title and account spans within the opening notice's text. */
internal fun StreamDef.selector(
    apps: List<AppDef>, ops: List<Op>, words: StreamWords, title: IntRange, account: IntRange
): StreamSelector? {
    if (verify(ops.size) != null) return null
    val open = cues.first().item
    val captions = cues.filter { it.kind == Caption }.mapTo(mutableSetOf()) { it.item }
    val effects = cues.filter { it.kind == Effect }.groupBy({ it.item }, { checkNotNull(it.effect) })
    val end = cues.firstOrNull { it.kind == End }?.item
    // A definition alone cannot vouch for its source, carrier, narration kind or indexed evidence.
    val bound = bindStream(id, app, apps, ops, words, open, captions, effects, end).getOrNull()
    if (bound != this) return null

    val notice = ops[open].streamItem(apps).beats.single()
    fun field(span: IntRange): String? {
        if (span.isEmpty() || span.first < 0 || span.last >= notice.length) return null
        if (notice[span.first].isLowSurrogate() || notice[span.last].isHighSurrogate()) return null
        return notice.substring(span).takeUnless { it.isBlank() }
    }
    val name = field(title) ?: return null
    val author = field(account) ?: return null
    val sources = cues.map { it.item }.distinct().associateWith { index ->
        val item = ops[index].streamItem(apps)
        StreamSource(
            item.beats.toList(), name.takeIf { index == open }, author.takeIf { index == open },
            words.count(item)?.let { IndexedValue(it.beat, it.value) },
            words.reaction(item)?.let { IndexedValue(it.beat, it.value) }
        )
    }
    return StreamSelector(this, ops, sources::getValue)
}
