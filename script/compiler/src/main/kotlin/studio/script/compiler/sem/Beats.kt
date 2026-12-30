package studio.script.compiler.sem

import studio.kernel.ContactId
import studio.kernel.Split
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest

// Keep the display fields and reference spelling together for parity reports.
@Suppress("LongParameterList")
public data class Segment(
    val kind: String,
    val text: String,
    val speaker: ContactId? = null,
    val lead: String? = null,
    val event: EventDef? = null,
    val alias: String? = null,
)

public class Beats(
    title: TitleManifest,
    private val cast: Cast,
    private val grammar: EventGrammar = EventGrammar(title),
    episodes: List<EpisodeAst> = emptyList(),
) {
    private val observed = observedSpeakers(episodes, cast)
    private val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
    private val aliases =
        (cast.contacts.flatMap { it.aliases + it.name } + "You")
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
    private val direct = Regex("""($aliases): "([^"]*)"( [^"]+)?""")
    private val bare = Regex(""""([^"]*)"( [^"]+)?""")
    private val after = Regex("""([^"]+[$STOPS]) ($aliases): "([^"]*)"""")
    private val later = Regex("""([^":]*\blater\b[^":]*): "([^"]*)"""")
    private val system =
        setOf(
            "typing.start",
            "typing.stop",
            "presence.seen",
            "presence.online",
            "ride.shared",
            "ride.update",
            "msg.deleted",
        ) + calls

    public fun split(
        outcome: String,
        context: Context,
    ): List<Segment> =
        buildList {
            var previous: ContactId? = null
            for (beat in beats(Split.outsideQuotes(outcome).value)) {
                for (segment in read(beat, context, previous)) {
                    add(segment)
                    if (segment.speaker != null || segment.kind == "narration.foreign") previous = segment.speaker
                }
            }
        }

    /** A line about a call holds the separator itself: who, how long and sometimes a note, which is never speech. */
    private fun beats(parts: List<String>): List<String> =
        buildList {
            var rest = parts
            while (rest.isNotEmpty()) {
                val size = lengths.firstOrNull { rest.size >= it && isCall(rest.take(it)) } ?: ONE
                add(rest.take(size).joinToString(" · "))
                rest = rest.drop(size)
            }
        }

    private fun isCall(parts: List<String>): Boolean =
        '"' !in parts.last() && event(parts.joinToString(" · ")).kind in calls

    /** The mark that begins such a line on its own may stand here as well. */
    private fun event(beat: String): EventDef = grammar.classify(beat.removePrefix("* "))

    private fun read(
        beat: String,
        context: Context,
        previous: ContactId?,
    ): List<Segment> {
        val words = beat.straight()
        direct.matchEntire(words)?.let {
            val (who, text, tail) = it.destructured
            val message = say(context, who, text) ?: return foreign(beat)
            return withTail(message, tail)
        }
        bare.matchEntire(words)?.let {
            val (text, tail) = it.destructured
            return withTail(Segment("say.cont", text, previous), tail)
        }
        return remaining(beat, words, context, previous)
    }

    /** [words] are the letters of [beat] with straight quotes. What is told and not said keeps those of the writer. */
    private fun remaining(
        beat: String,
        words: String,
        context: Context,
        previous: ContactId?,
    ): List<Segment> {
        after.matchEntire(words)?.let {
            val (lead, who, text) = it.destructured
            val message = say(context, who, text) ?: return foreign(beat)
            return listOf(Segment("narration", lead), message)
        }
        later.matchEntire(words)?.let {
            val (lead, text) = it.destructured
            return listOf(Segment("say.led", text, previous, lead))
        }
        val event = event(beat)
        return if (event.kind in system) {
            listOf(
                Segment("sys", beat, event = event),
            )
        } else {
            listOf(Segment("narration", beat))
        }
    }

    private fun say(
        context: Context,
        who: String,
        text: String,
    ): Segment? {
        if (who == "You") return Segment("say.me", text, player, alias = who)
        val contact = cast.resolve(who) ?: return null
        val thread = cast.threads.find { it.id == (context as? Context.InThread)?.id } ?: return null
        if (thread.kind != ThreadKind.GROUP && contact.id !in thread.members &&
            contact.id !in observed[thread.id].orEmpty()
        ) {
            return null
        }
        return Segment("say", text, contact.id, alias = who)
    }

    private fun foreign(beat: String) = listOf(Segment("narration.foreign", beat))

    private fun withTail(
        message: Segment,
        tail: String,
    ): List<Segment> = if (tail.isBlank()) listOf(message) else listOf(message, Segment("narration", tail.trim()))

    private companion object {
        const val ONE = 1

        const val WITH_NOTE = 4
        const val WITHOUT = 3
        const val WHO_ONLY = 2
        val lengths = listOf(WITH_NOTE, WITHOUT, WHO_ONLY)
        val calls =
            setOf(
                EventKinds.CALL_ENDED,
                EventKinds.CALL_INCOMING,
                EventKinds.CALL_DIALING,
                EventKinds.CALL_MISSED,
            )
    }
}

// The reference also allows speakers already seen in an authored thread, including scene overlays.
private fun observedSpeakers(
    episodes: List<EpisodeAst>,
    cast: Cast,
): Map<ThreadId, Set<ContactId>> {
    val members = mutableMapOf<ThreadId, MutableSet<ContactId>>()
    for (episode in episodes) {
        var thread: ThreadId? = null
        for (item in episode.items) {
            if (item is Item.ThreadSwitch) thread = cast.thread(item.name)?.id
            if (item is Item.Message && thread != null) {
                val id = cast.resolve(item.who)?.id ?: continue
                members.getOrPut(thread) { mutableSetOf() }.add(id)
            }
        }
    }
    return members
}
