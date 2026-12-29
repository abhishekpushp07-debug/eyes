package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.model.AppDef
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.nearestKey

/** One episode as it was written and as it plays: an anchor of the writer becomes the operation it turned into. */
internal class EpisodeLines(
    val title: TitleSource,
    val anchors: Anchors,
    lowered: LoweredEpisode,
) {
    val pack = lowered.pack
    val refs: List<SourceRef> = lowered.sources.refs
    private val feeds = apps(SOCIAL).mapTo(mutableSetOf()) { it.id }
    private val contexts get() = anchors.tree.resolved.contexts

    fun apps(kind: String): List<AppDef> = title.manifest.apps.filter { it.kind == kind }

    fun thread(line: SourceRef): ThreadDef? =
        (contexts[line] as? Context.InThread)?.let {
            anchors.tree.resolved.threads.threads[it.id]
        }

    fun inFeed(line: SourceRef): Boolean = thread(line)?.let { it.kind == ThreadKind.APP && it.host in feeds } == true

    /** The change of place that a line may bring with it is not the line. */
    fun operations(line: SourceRef): List<Int> = refs.indices.filter { refs[it] == line && pack.ops[it] !is Op.Enter }

    fun find(
        anchor: String?,
        ref: SourceRef,
    ): Outcome<Item> {
        if (anchor.isNullOrBlank()) return refused(ref, "This block names no line. Write at = '$EXAMPLE'")
        return anchors.at(anchor.trim(), ref)
    }

    /** One line, one bubble: a row that named only the first of two pictures would leave the second one behind. */
    fun message(
        anchor: String?,
        ref: SourceRef,
        code: ProblemCode = ProblemCode.BIND_INVALID,
    ): Outcome<Int> =
        find(anchor, ref).flatMap { item ->
            val says = operations(item.ref).filter { pack.ops[it] is Op.Say }
            val line = item.ref.line
            when {
                item !is Item.Message -> {
                    refused(
                        ref,
                        "Line $line is not a message. Point at a line that somebody writes, as in $EXAMPLE",
                        code,
                    )
                }

                says.isEmpty() -> {
                    refused(ref, "Line $line is old history and does not arrive in this episode", code)
                }

                says.size > ONE -> {
                    refused(
                        ref,
                        "Line $line becomes ${says.size} messages. Give each picture, clip or voice note its own line",
                        code,
                    )
                }

                else -> {
                    Outcome.Ok(says.single())
                }
            }
        }

    fun person(name: String): Contact? =
        title.cast.contacts.find { it.id.value == name.trim() } ?: title.cast.resolve(name.trim())

    companion object {
        const val SOCIAL: String = "social"
        const val EXAMPLE: String = "message(thread, 21:40, \"How it starts\")"
        private const val ONE = 1
    }
}

internal fun <T> refused(
    ref: SourceRef,
    message: String,
    code: ProblemCode = ProblemCode.BIND_INVALID,
): Outcome<T> = Outcome.Err(listOf(invalid(ref, message, code)))

/** "22:06" is a minute of [day]. Any other day is written out, "8 Mar 2031 · 07:10", as on an info page. */
internal fun storyTime(
    raw: String,
    day: StoryDate,
): StoryInstant? {
    val date = if (DOT in raw) StoryDate.parse(raw.substringBefore(DOT).trim()).getOrNull() else day
    val clock = StoryClock.parse(raw.substringAfter(DOT).trim()).getOrNull()
    return if (date == null || clock == null) null else StoryInstant(date, clock)
}

/** How a refusal says a minute, so that the writer can copy it back into the file. */
internal fun StoryInstant.written(): String = "$date$DOT$clock"

internal fun Collection<String>.suggest(typed: String): String =
    nearestKey(typed, this)?.let { ". Did you mean '$it'?" }.orEmpty()

private const val DOT = " · "
