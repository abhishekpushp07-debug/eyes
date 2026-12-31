package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.words
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.withoutClock
import studio.script.model.ThreadKind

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
                find<Item.Message>(anchor.textStart, ref) {
                    val clock = anchor.time?.let { time -> StoryClock.parse(time).getOrNull()?.format() }
                    it.text.takeIf { _ ->
                        isIn(anchor.thread, it.ref) &&
                            (anchor.time == null || clock == it.time)
                    }
                }
            }
        }

    internal fun choice(block: BindingBlock): Outcome<Item> {
        val scope = block["thread"]
        val start = block["at"] ?: return Outcome.Err(listOf(invalid(block.ref, "Missing choice anchor")))
        return find<Item.Choice>(start, block.ref, nth = block["nth"]?.toIntOrNull()) { choice ->
            choice.prompt.takeIf { scope == null || isIn(scope, choice.ref) }
        }
    }

    internal fun thread(ref: SourceRef): ThreadId? = (tree.resolved.contexts[ref] as? Context.InThread)?.id

    /** The words of a line as the player hands it in. An old chat shows every line as it was typed, `[photo]` and all. */
    internal fun words(line: Item.Message): String {
        val chat = tree.resolved.threads.threads[thread(line.ref)]
        return if (chat?.kind == ThreadKind.ARCHIVE) line.text else episode.words(line)
    }

    private fun isIn(
        name: String,
        ref: SourceRef,
    ): Boolean = thread(ref)?.let { it in threads(name) } == true

    /** The writer says `nora` on every phone. In a title of several phones each has a conversation with her, `tess-nora`. */
    internal fun threads(name: String): List<ThreadId> =
        tree.resolved.threads.threads.values
            .filter { it.id.value == name || it.id.value == "${it.written.substringBefore('/', "")}-$name" }
            .map { it.id }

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
                event(value.removePrefix("event(\"").removeSuffix("\")"), ref)
            }

            value.isBlank() -> {
                Outcome.Err(listOf(invalid(ref, "Missing anchor")))
            }

            else -> {
                resolve(AnchorRef.Choice(value), ref)
            }
        }
    }

    /** An event is still found by its words when the writer puts a minute in front of them, as a road's clock may ask him to. */
    private fun event(
        start: String,
        ref: SourceRef,
    ): Outcome<Item> {
        val said = items.filterIsInstance<Item.Event>().map { it.text }
        val timed = said.none { it.startsWith(start) } && said.any { it.withoutClock().startsWith(start) }
        return find<Item.Event>(start, ref) { if (timed) it.text.withoutClock() else it.text }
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
        // "What now" is one question and "What now, Ona?" another, and no more words could tell the first from the second.
        val found = matched.singleOrNull() ?: matched.singleOrNull { it.second == start }
        return if (found ==
            null
        ) {
            Outcome.Err(listOf(unclear(start, candidates, matched, ref)))
        } else {
            Outcome.Ok(found.first)
        }
    }

    private fun unclear(
        start: String,
        candidates: List<Pair<Item, String>>,
        matched: List<Pair<Item, String>>,
        ref: SourceRef?,
    ): Problem {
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
        return Problem(code, Severity.ERROR, "$advice $lines\n$previews", ref)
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
