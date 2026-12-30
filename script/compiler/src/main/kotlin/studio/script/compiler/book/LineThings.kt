package studio.script.compiler.book

import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.check.Fact
import studio.script.compiler.check.PaperSources
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.Source
import studio.script.compiler.check.clock
import studio.script.compiler.check.guard
import studio.script.compiler.check.place
import studio.script.compiler.check.printed
import studio.script.compiler.check.settledBy
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ThreadKind
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.EndingTable
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable

/** What brings something to the player: null when he has it from the start, empty when nothing does in this episode. */
internal typealias Ways = List<Source>?

/**
 * One thing that can lie on the line. [behind] is whose line it would be if the number had a name. A [stray] is said only
 * to somebody who was wrong first, so it may be there and may not.
 */
@Suppress("LongParameterList")
internal class LineThing(
    val fact: TimelineTable.Fact,
    val ways: Ways,
    val home: FileOrigin,
    val behind: LaneId? = null,
    val stray: Boolean = false,
)

/** A clock of the book that is wrong, and what brings the sentence that says so. */
internal class LineDial(
    val clock: TimelineTable.Clock,
    val ways: Ways,
    val home: FileOrigin,
)

/**
 * Everything the player could lay on the line before the [question], if he kept it all, and what comes too late for it.
 * The engine lays the same things in its `Timelines`, which the compiler cannot see.
 */
internal class LineThings(
    private val input: SeasonInput,
    private val book: TimelineBook,
    private val episode: LoweredEpisode,
    private val question: Fact.Passed,
) {
    private val here = FileOrigin(input.tree.season.id, question.episode)
    private val player = input.source.player
    private val files = input.source.fileDeclarations().getOrNull()
    private val papers = PaperSources(input.tree, input.episodes, files)
    private val edits =
        episode.tables
            .of(EditTable.TABLE)
            ?.value
            ?.edit
            .orEmpty()

    /** What the writer says of a message replaces what the message says by itself. */
    fun all(): List<LineThing> {
        val stated = book.facts.map { LineThing(it.fact, ways(it.fact.source, it.found.home), it.found.home.origin) }
        val used = stated.filter { it.home == here }.mapTo(mutableSetOf()) { it.fact.source }
        return stated + (said() + older()).filter { it.fact.source !in used }
    }

    /** What was read in an earlier episode stays read. Only a clue is asked for again. */
    fun dials(): List<LineDial> =
        book.clocks.map { row ->
            val told = checkNotNull(row.clock.told)
            val known = told !is Target.Pin && book.isBefore(row.told.origin, here)
            LineDial(row.clock, if (known) null else ways(told, row.told), row.told.origin)
        }

    private fun ways(
        source: Target,
        home: Home,
    ): Ways {
        if (source is Target.Pin) {
            // An earlier season gave it, and nobody walks through that one again.
            return papers.of(source, question)?.ifEmpty { if (book.isBefore(home.origin, here)) null else NEVER }
        }
        if (home.origin != here) return NEVER
        return when (source) {
            is Target.Line -> papers.of(Target.File(source.file), question)
            is LogRowTarget -> papers.of(Target.File(source.file), question)
            is Target.Message -> home.line?.let(episode::place)?.let { listOf(passed(it.op)) } ?: chat(source.thread)
            else -> NEVER
        }
    }

    private fun passed(pc: Int) = Fact.Passed(question.episode, pc).let { Source(it, it, episode.pack.guard(pc)) }

    /** A conversation from before the story is read when its file opens. Without a file it was never away. */
    private fun chat(thread: ThreadId): Ways {
        val file = files?.files?.find { it.link.key == OLD_CHAT && it.link.value == thread.value }
        if (file != null) return papers.of(Target.File(file.id), question)
        val chat =
            input.source.cast.threads
                .find { it.id == thread }
        return if (chat?.preexisting == true && chat.kind != ThreadKind.ARCHIVE) null else NEVER
    }

    private fun older(): List<LineThing> {
        val history =
            SeedBinding
                .compileTitle(input.source, listOf(input.tree))
                .getOrNull()
                ?.entries
                .orEmpty()
        val open = history.mapTo(mutableSetOf()) { it.thread }.associateWith(::chat)
        return history.map { message(Target.Message(it.thread, it.text), it.sender, it.at, open[it.thread]) }
    }

    private fun said(): List<LineThing> {
        var thread: ThreadId? = null
        return episode.pack.ops.withIndex().flatMap { (pc, op) ->
            if (op is Op.Enter) thread = (op.context as? OpContext.InThread)?.id
            val chat = thread
            when {
                chat == null -> emptyList()
                op is Op.Ask -> replies(op, chat, passed(pc))
                else -> listOfNotNull(said(op, chat, passed(pc)))
            }
        }
    }

    /** What follows each option: what he sends himself, and what he hears to it. */
    private fun replies(
        ask: Op.Ask,
        thread: ThreadId,
        way: Source,
    ): List<LineThing> {
        val def = episode.pack.interactions[ask.interaction]
        return def.options.indices.flatMap { index ->
            val stray = !def.settledBy(index)
            val chosen = Fact.Chose(EndingTable.Settled(question.episode, ask.interaction, index))
            val taken = if (stray) way else Source(chosen, way.place, way.guard)
            def.options[index]
                .outcome
                .mapNotNull { said(it, thread, taken, stray) }
        }
    }

    private fun said(
        op: Op,
        thread: ThreadId,
        way: Source,
        stray: Boolean = false,
    ): LineThing? {
        val at = op.clock ?: input.tree.resolved.times[episode.sources.refs[way.place.op]] ?: return null
        val (by, words) = spoken(op, way.place.op) ?: return null
        return message(Target.Message(thread, words), by, at, listOf(way), stray)
    }

    /**
     * Whoever changes a message later speaks a second time: kept then, it has the new words and that minute. Whose it was
     * says the table of changes, or the line itself.
     */
    private fun spoken(
        op: Op,
        pc: Int,
    ): Pair<ContactId, String>? {
        if (op is Op.Say) return op.from to op.body.printed()
        val change = (op as? Op.Sys)?.event?.takeIf { it.kind == Edit.EDITED } ?: return null
        val row = edits.find { it.at.pc == pc && it.of.episode == question.episode }
        val by =
            (row?.let { episode.pack.ops[it.of.pc] } as? Op.Say)?.from
                ?: change.fields["who"]?.let {
                    input.source.cast
                        .resolve(it.trim())
                        ?.id
                }
        return change.fields[Edit.WORDS]?.let { words -> by?.to(words) }
    }

    /** It vouches for whoever sent it, and for nobody he knows when the phone shows him no name. */
    private fun message(
        source: Target.Message,
        by: ContactId,
        at: StoryInstant,
        ways: Ways,
        stray: Boolean = false,
    ): LineThing {
        val own = LaneId(by.value)
        val nameless = by != player && book.hides(source, by)
        val lane = if (nameless) LaneId("? ${source.thread} $by") else own
        return LineThing(TimelineTable.Fact(source, lane, at), ways, here, own.takeIf { nameless }, stray)
    }

    private companion object {
        const val OLD_CHAT = "thread"
        val NEVER = emptyList<Source>()
    }
}
