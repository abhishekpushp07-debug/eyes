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
import studio.script.compiler.check.openUntil
import studio.script.compiler.check.place
import studio.script.compiler.check.printed
import studio.script.compiler.check.settledBy
import studio.script.compiler.check.waits
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.blocks
import studio.script.compiler.lower.player
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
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
 * to somebody who was wrong first, or to an answer he can put off, so it may be there and may not. It has this minute for whoever came [through] a branch
 * and [past] others.
 */
@Suppress("LongParameterList")
internal class LineThing(
    val fact: TimelineTable.Fact,
    val ways: Ways,
    val home: FileOrigin,
    val behind: LaneId? = null,
    val stray: Boolean = false,
    val through: Source? = null,
    val past: List<Source> = emptyList(),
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
    private val history by lazy {
        SeedBinding
            .compileTitle(input.source, listOf(input.tree))
            .getOrNull()
            ?.entries
            .orEmpty()
    }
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

    /** What follows each option: what he sends himself, and what he hears to it. Nor is a wrong proof left without an answer. */
    private fun replies(
        ask: Op.Ask,
        thread: ThreadId,
        way: Source,
    ): List<LineThing> {
        val def = episode.pack.interactions[ask.interaction]
        val turns = turns(way.place.op).map(::passed)
        val later =
            episode.pack
                .openUntil(way.place.op)
                ?.let { later(way.place.op, it) }
                .orEmpty()
                .map(::passed)
        val heard = { op: Op, taken: Source, stray: Boolean ->
            turns.mapIndexed { at, turn -> said(op, thread, taken, stray, turn, turns.take(at)) } +
                said(op, thread, taken, stray, past = turns) +
                later.map { said(op, thread, way, stray = true, through = it) }
        }
        val answers =
            def.options.indices.flatMap { index ->
                val stray = !def.settledBy(index)
                val chosen = Fact.Chose(EndingTable.Settled(question.episode, ask.interaction, index))
                val taken = if (stray) way else Source(chosen, way.place, way.guard)
                def.options[index].outcome.flatMap { heard(it, taken, stray) }
            }
        val chat =
            input.source.cast.threads
                .find { it.id == thread && def.present == Presentation.PROOF }
        val who = chat?.let { episode.pack.refusers(way.place.op, it, player, history) }.orEmpty()
        return (answers + who.flatMap { heard(Op.Say(it, Body.Text(REFUSAL)), way, true) }).filterNotNull()
    }

    /**
     * What is said to an answer has the minute that the phone shows then. Whoever came through a branch has it from there:
     * the last line with a time of every branch behind the last line that all have.
     */
    private fun turns(pc: Int): List<Int> {
        val blocks = episode.pack.ops.blocks()
        return clocks(pc).takeWhile { blocks[it] != null && blocks[it] != blocks[pc] }
    }

    /** Left open at [pc], it is answered where the story waits for him, and what is said to it has the minute of then. */
    private fun later(
        pc: Int,
        end: Int,
    ): List<Int> =
        (pc until end)
            .filter { episode.pack.waits(it, player) }
            .flatMap { clocks(it).take(turns(it).size.inc()) }
            .filter { it > pc }
            .distinct()

    /** The last line with a time of every branch before [pc] and of what stands outside of them, the nearest first. */
    private fun clocks(pc: Int): List<Int> {
        val ops = episode.pack.ops
        val blocks = ops.blocks()
        return ops.indices
            .filter { it < pc && ops[it].clock != null }
            .asReversed()
            .distinctBy { blocks[it] }
    }

    @Suppress("LongParameterList")
    private fun said(
        op: Op,
        thread: ThreadId,
        way: Source,
        stray: Boolean = false,
        through: Source? = null,
        past: List<Source> = emptyList(),
    ): LineThing? {
        val turned = through?.let { episode.pack.ops[it.place.op].clock }
        val at = op.clock ?: turned ?: input.tree.resolved.times[episode.sources.refs[way.place.op]] ?: return null
        val (by, words) = spoken(op, way.place.op) ?: return null
        return message(Target.Message(thread, words), by, at, listOf(way)).let {
            LineThing(it.fact, it.ways, it.home, it.behind, stray, through, past)
        }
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
    ): LineThing {
        val own = LaneId(by.value)
        val nameless = by != player && book.hides(source, by)
        val lane = if (nameless) LaneId("? ${source.thread} $by") else own
        return LineThing(TimelineTable.Fact(source, lane, at), ways, here, own.takeIf { nameless })
    }

    private companion object {
        const val OLD_CHAT = "thread"
        val NEVER = emptyList<Source>()
    }
}
