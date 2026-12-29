package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.shownText

public sealed interface AnchorRef {
    public data class Choice(
        val promptStart: String,
    ) : AnchorRef

    public data class Message(
        val thread: String,
        val time: String?,
        val textStart: String,
    ) : AnchorRef

    public data class Pin(
        val id: PinId,
    ) : AnchorRef
}

public class Anchors internal constructor(
    internal val tree: SeasonTree,
    internal val episode: SeasonEpisode,
    internal val directory: FileDeclarations?,
) {
    public constructor(tree: SeasonTree, episode: SeasonEpisode) : this(tree, episode, null)

    internal val items = episode.ast?.items.orEmpty()

    public fun resolve(
        anchor: AnchorRef,
        ref: SourceRef? = null,
    ): Outcome<Item> =
        when (anchor) {
            is AnchorRef.Choice -> {
                find<Item.Choice>(anchor.promptStart, ref) { it.prompt }
            }

            is AnchorRef.Pin -> {
                find<Item.Pin>(anchor.id.value, ref, true) { it.id.value }
            }

            is AnchorRef.Message -> {
                val written = message(anchor, ref) { it.text }
                if (written is Outcome.Ok) {
                    written
                } else {
                    message(anchor, ref) { it.shownText() }.takeIf { it is Outcome.Ok }
                        ?: written
                }
            }
        }

    private fun message(
        anchor: AnchorRef.Message,
        ref: SourceRef?,
        words: (Item.Message) -> String,
    ): Outcome<Item> =
        find<Item.Message>(anchor.textStart, ref) {
            val thread = tree.resolved.contexts[it.ref] as? Context.InThread
            val clock = anchor.time?.let { time -> StoryClock.parse(time).getOrNull()?.format() }
            words(it).takeIf { _ ->
                thread?.id?.value == anchor.thread &&
                    (anchor.time == null || clock == it.time)
            }
        }

    internal fun choice(block: BindingBlock): Outcome<Item> {
        val scope = block["thread"]
        val start = block["at"] ?: return Outcome.Err(listOf(invalid(block.ref, "Missing choice anchor")))
        return find<Item.Choice>(start, block.ref, nth = block["nth"]?.toIntOrNull()) { choice ->
            val thread = tree.resolved.contexts[choice.ref] as? Context.InThread
            choice.prompt.takeIf { scope == null || thread?.id?.value == scope }
        }
    }

    internal fun at(
        value: String,
        ref: SourceRef,
    ): Outcome<Item> {
        val match = message.matchEntire(value)
        return when {
            match != null -> {
                val (thread, time, text) = match.destructured
                resolve(AnchorRef.Message(thread.trim(), time.ifBlank { null }, text), ref)
            }

            value.startsWith("pin(") -> {
                resolve(AnchorRef.Pin(PinId(value.removePrefix("pin(").removeSuffix(")"))), ref)
            }

            value.startsWith("event(\"") -> {
                find<Item.Event>(value.removePrefix("event(\"").removeSuffix("\")"), ref) { it.text }
            }

            value.isBlank() -> {
                Outcome.Err(listOf(invalid(ref, "Missing anchor")))
            }

            else -> {
                resolve(AnchorRef.Choice(value), ref)
            }
        }
    }

    private inline fun <reified T : Item> find(
        start: String,
        ref: SourceRef?,
        exact: Boolean = false,
        nth: Int? = null,
        text: (T) -> String?,
    ): Outcome<Item> {
        val candidates = items.filterIsInstance<T>().mapNotNull { item -> text(item)?.let { item to it } }
        val matched = candidates.filter { if (exact) it.second == start else it.second.startsWith(start) }
        if (nth != null && ref != null) {
            val identical = matched.filter { it.second == start }.ifEmpty { matched }
            occurrence(identical, nth, ref)?.let { return it }
        }
        matched.singleOrNull()?.let { return Outcome.Ok(it.first) }
        val miss = matched.isEmpty()
        val possible =
            if (miss) {
                candidates
                    .sortedBy {
                        distance(start, it.second.take(start.length))
                    }.take(NEAREST)
            } else {
                matched
            }
        val lines = possible.joinToString { "line " + it.first.ref.line }
        val previews = possible.joinToString { it.second.take(PREVIEW) }
        val code = if (miss) ProblemCode.BIND_ANCHOR_NOT_FOUND else ProblemCode.BIND_ANCHOR_AMBIGUOUS
        val advice = if (miss) "Anchor not found. Nearest candidates" else "Lengthen the anchor to distinguish"
        return Outcome.Err(listOf(Problem(code, Severity.ERROR, "$advice $lines\n$previews", ref)))
    }

    private fun occurrence(
        matched: List<Pair<Item, String>>,
        nth: Int,
        ref: SourceRef,
    ): Outcome<Item>? {
        val first = matched.firstOrNull() ?: return null
        if (matched.any { it.second != first.second }) return null
        val candidate = matched.getOrNull(nth.dec())
        if (candidate == null || matched.size == SINGLE) {
            return Outcome.Err(listOf(invalid(ref, "Use nth to select one of several identical prompts")))
        }
        return Outcome.Ok(candidate.first)
    }

    private fun distance(
        a: String,
        b: String,
    ): Int {
        var prev = IntArray(b.length.inc()) { it }
        for ((i, x) in a.withIndex()) {
            val next = IntArray(prev.size)
            next[next.indices.first] = i.inc()
            for ((j, y) in b.withIndex()) {
                next[j.inc()] = if (x == y) prev[j] else minOf(prev[j], prev[j.inc()], next[j]).inc()
            }
            prev = next
        }
        return prev.last()
    }

    private companion object {
        const val SINGLE = 1
        const val NEAREST = 3
        const val PREVIEW = 64
        val message = Regex("""message\(\s*([^,]+),\s*(?:(\d{1,2}[.:]\d\d),\s*)?"(.*)"\s*\)""")
    }
}
