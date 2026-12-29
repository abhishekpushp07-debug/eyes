package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.model.AppDef
import studio.script.model.StreamDef
import studio.script.model.ir.Op
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind
import studio.script.model.ir.StreamEffect

internal val streamKeys: Map<String, Set<String>> =
    mapOf(
        "stream" to setOf("app", "open", "captions", "effects", "end"),
        "stream.effects" to setOf("at", "show"),
    )

private val CUE = ProblemCode.BIND_STREAM_CUE

/** The words of the title's language that make a number a count and quoted symbols a reaction. */
internal data class StreamWords(
    val viewers: String = "watching",
    val chat: String = "chat",
)

/** Reads the blocks of a broadcast. A cue only points: a count, a caption or a reaction is what the line itself says. */
internal class StreamBinding(
    private val lines: EpisodeLines,
    words: StreamWords = StreamWords(),
) {
    private val problems = mutableListOf<Problem>()
    private val count = Regex("""(?i)\d[\d.,\s]*\s${Regex.escape(words.viewers)}(?![\p{L}\p{N}])""")
    private val reaction =
        Regex(
            """(?i)(?<![\p{L}\p{N}])${Regex.escape(
                words.chat,
            )}(?![\p{L}\p{N}])[^"]*"\s*[^"\s\p{L}\p{N}][^"\p{L}\p{N}]*"""",
        )

    fun read(blocks: (String) -> List<BindingBlock>): Outcome<List<StreamDef>> {
        val streams = blocks("stream").mapNotNull(::stream)
        return if (problems.isEmpty()) Outcome.Ok(streams) else Outcome.Err(problems)
    }

    private fun refuse(
        block: BindingBlock,
        message: String,
    ): Nothing? {
        problems.add(invalid(block.ref, message, CUE))
        return null
    }

    private fun stream(block: BindingBlock): StreamDef? {
        val app = app(block) ?: return null
        val open = opening(block, app) ?: return null
        val cues = shown(block, open) ?: return null
        val ordered = cues.distinct().sortedWith(compareBy(StreamCue::item, StreamCue::kind))
        val end = ordered.find { it.kind == StreamCueKind.End }?.item
        val outside = ordered.find { it.item < open || it.item > (end ?: it.item) }
        if (outside == null) return StreamDef(lines.nameless(app.id.value, open), app.id, ordered)
        val span = "on line ${number(open)}" + end?.let { " and ends on line ${number(it)}" }.orEmpty()
        return refuse(block, "Line ${number(outside.item)} is outside the broadcast, which opens $span")
    }

    private fun shown(
        block: BindingBlock,
        open: Int,
    ): List<StreamCue>? =
        buildList {
            add(StreamCue(open, StreamCueKind.Open))
            if (counts(open)) add(StreamCue(open, StreamCueKind.Count))
            for (anchor in block.strings("captions")) addAll(caption(block, anchor) ?: return null)
            for (child in block.children("effects")) add(effect(child) ?: return null)
            if (block["end"] != null) add(StreamCue(line(block, block["end"]) ?: return null, StreamCueKind.End))
        }

    private fun app(block: BindingBlock): AppDef? {
        val apps = lines.apps(STREAM)
        val name = block["app"].orEmpty()
        val near = apps.map { it.id.value }.suggest(name)
        return apps.find { it.id.value == name }
            ?: refuse(block, "title.toml has no app '$name' with kind = \"$STREAM\"$near")
    }

    private fun opening(
        block: BindingBlock,
        app: AppDef,
    ): Int? {
        val item = line(block, block["open"]) ?: return null
        val text = (written(item) as? Item.Event)?.text.orEmpty()
        val notice = "${app.label} · "
        if (text.startsWith(notice) || text.substringAfter(" · ").startsWith(notice)) return item
        val how = "Point at the line that begins with \"$notice\", as in * 21:04 · ${notice}Name is live"
        return refuse(block, "Line ${number(item)} is not a notice of ${app.label}. $how")
    }

    private fun caption(
        block: BindingBlock,
        anchor: String,
    ): List<StreamCue>? {
        val item = line(block, anchor) ?: return null
        val shown = lines.pack.ops[item] as? Op.Narrate
        if (shown == null) {
            val why = "A caption says what the picture shows, so it is a * line that tells something"
            val room = "What people write in the room are messages and appear without a block"
            return refuse(block, "Line ${number(item)} cannot be a caption. $why. $room")
        }
        return buildList {
            add(StreamCue(item, StreamCueKind.Caption))
            if (counts(item)) add(StreamCue(item, StreamCueKind.Count))
            if (shown.beats.any(reaction::containsMatchIn)) add(StreamCue(item, StreamCueKind.Reaction))
        }
    }

    private fun effect(block: BindingBlock): StreamCue? {
        val item = line(block, block["at"]) ?: return null
        val effect = effects[block["show"]]
        if (effect == null) {
            val all = effects.keys.joinToString()
            return refuse(block, "'${block["show"].orEmpty()}' is nothing a broadcast can do. Choose one of $all")
        }
        return StreamCue(item, StreamCueKind.Effect, effect)
    }

    private fun counts(item: Int): Boolean =
        when (val line = written(item)) {
            is Item.Event -> count.containsMatchIn(line.text)
            else -> false
        }

    private fun line(
        block: BindingBlock,
        anchor: String?,
    ): Int? {
        val found = lines.find(anchor, block.ref)
        problems.addAll(found.problemsOrEmpty())
        val item = found.getOrNull() ?: return null
        return lines.operations(item.ref).firstOrNull()
            ?: refuse(block, "Line ${item.ref.line} does not arrive in this episode")
    }

    private fun written(item: Int): Item? = lines.anchors.items.find { it.ref == ref(item) }

    private fun ref(item: Int): SourceRef = lines.refs[item]

    private fun number(item: Int): Int = ref(item).line

    private companion object {
        const val STREAM = "stream"
        val effects =
            mapOf(
                "lights-down" to StreamEffect.LightsDown,
                "white-out" to StreamEffect.WhiteOut,
                "cut" to StreamEffect.Cut,
            )
    }
}
