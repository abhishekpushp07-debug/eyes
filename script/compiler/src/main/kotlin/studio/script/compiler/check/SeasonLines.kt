package studio.script.compiler.check

import studio.kernel.AppId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.Written
import studio.script.compiler.resolve.Context
import studio.script.model.AppDef
import studio.script.model.ThreadDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.nearestKey
import studio.script.model.story.StoryLine

/** What is wrong with a row: the key to blame and what the writer reads. */
internal class Fault(
    val key: String,
    val says: String,
    val code: ProblemCode? = null,
)

/** Asks [rule] about each of the [rows] that stand under `[[block]]`. */
internal fun <R> Written<*>.faults(
    block: String,
    rows: List<R>,
    code: ProblemCode,
    rule: (R) -> Fault?,
): List<Problem> =
    rows.mapIndexedNotNull { index, row ->
        rule(row)?.let { fault ->
            val says = fault.says.replaceFirstChar(Char::uppercase)
            Problem(fault.code ?: code, Severity.ERROR, says, at("$block[$index].${fault.key}"))
        }
    }

/** What stands on a line that a row points at. */
internal class SeasonLines(
    input: SeasonInput,
) {
    val apps: List<AppDef> = input.source.manifest.apps
    val feeds: Map<AppId, AppDef> = apps.filter { it.kind == "social" }.associateBy { it.id }
    private val episodes = input.episodes.associateBy { it.pack.header.episode }
    private val written =
        input.tree.episodes
            .flatMap { it.ast?.items.orEmpty() }
            .associateBy { it.ref }
    private val resolved = input.tree.resolved
    private val season = input.tree.season.id

    fun line(place: Fact.Passed): StoryLine = StoryLine(season, place.episode, place.op)

    fun ops(line: StoryLine): List<Op> = episodes.getValue(line.episode).pack.ops

    fun op(line: StoryLine): Op = ops(line)[line.pc]

    /** One line of the script can become several messages, a picture and its place for instance. */
    fun messages(line: StoryLine): Int =
        episodes.getValue(line.episode).sources.refs.zip(ops(line)).count { (ref, op) ->
            ref == ref(line) &&
                op is Op.Say
        }

    fun event(line: StoryLine): String = (written[ref(line)] as? Item.Event)?.text.orEmpty()

    /** What a player reads here, as the writer wrote it. Entering a place is a step of its own and says nothing. */
    fun words(line: StoryLine): List<String> =
        when (val item = written[ref(line)].takeUnless { op(line) is Op.Enter }) {
            is Item.Message -> listOf(item.text)
            is Item.Event -> listOf(item.text)
            is Item.Notif -> listOf(item.text)
            is Item.Choice -> item.options.map { it.label } + item.prompt
            else -> emptyList()
        }

    fun inFeed(line: StoryLine): Boolean = op(line) is Op.Say && thread(line)?.host in feeds

    fun thread(line: StoryLine): ThreadDef? =
        (resolved.contexts[ref(line)] as? Context.InThread)?.let { resolved.threads.threads[it.id] }

    fun thread(context: OpContext): ThreadDef? =
        (context as? OpContext.InThread)?.let { resolved.threads.threads[it.id] }

    fun minute(line: StoryLine): StoryInstant? =
        (op(line) as? Op.Say)?.let { say -> say.at.takeUnless { say.meta.dated } }

    /** As the writer counts. The file is named only where it is another one than that of [from]. */
    fun number(
        line: StoryLine,
        from: StoryLine = line,
    ): String {
        val ref = ref(line)
        return if (line.episode ==
            from.episode
        ) {
            "line ${ref.line}"
        } else {
            "line ${ref.line} of ${ref.file.substringAfterLast('/')}"
        }
    }

    private fun ref(line: StoryLine) = episodes.getValue(line.episode).sources.refs[line.pc]
}

internal infix fun StoryLine.isBefore(other: StoryLine): Boolean =
    if (episode == other.episode) pc < other.pc else episode < other.episode

/** The minute an operation brings. An old message with a date for a label does not move the story. */
internal val Op.clock: StoryInstant?
    get() =
        when (this) {
            is Op.Say -> at.takeUnless { meta.dated }
            is Op.Sys -> at
            is Op.Narrate -> at
            is Op.Scene -> at
            is Op.Lock -> at
            else -> null
        }

/** The way the writer types it, so that he can copy it back. */
internal fun StoryInstant.typed(): String = "$date, $clock"

internal fun Collection<String>.near(typed: String): String =
    nearestKey(typed, this)?.let { ". Did you mean '$it'?" }.orEmpty()
