package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.EpisodeWatch
import studio.script.compiler.lower.WatchLowering
import studio.script.compiler.lower.Written
import studio.script.compiler.resolve.SpeakerResolver
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.story.DeviceName
import studio.script.model.story.OwnDevice
import studio.script.model.story.ReadsAlong
import studio.script.model.story.StoryLine
import studio.script.model.story.WatchBook
import studio.script.model.story.WatchWay

/** One row of the file with its conversations found: who reads what through whom, between which two lines. */
@Suppress("LongParameterList")
internal data class WatchRow(
    val id: String,
    val reader: ContactId,
    val through: ContactId,
    val threads: Set<ThreadId>,
    val way: WatchWay,
    val given: FlagExpr?,
    val past: Boolean,
    val from: StoryLine?,
    val until: StoryLine?,
    val name: DeviceName?,
    val ref: SourceRef,
)

/** Finds the conversations of every row and refuses what cannot be a window. */
internal class WatchRows(
    input: SeasonInput,
    private val book: Written<WatchBook>,
) {
    private val player =
        input.source.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val threads =
        (input.tree.resolved.threads.threads.values + input.source.cast.threads).associateBy { it.id }
    private val problems = mutableListOf<Problem>()

    fun read(): Outcome<List<WatchRow>> {
        val all = book.value.watch.mapIndexed(::along) + book.value.device.mapIndexed(::own)
        for (row in all) {
            if (!NAME.matches(row.id)) fault(row.ref, "Use small letters, digits and hyphens in an id")
            if (all.first { it.id == row.id } !== row) fault(row.ref, "Two rows are '${row.id}'")
            if (row.shutsFirst()) fault(row.ref, "The window shuts before it opens")
        }
        return if (problems.isEmpty()) Outcome.Ok(all) else Outcome.Err(problems.toList())
    }

    private fun along(
        index: Int,
        row: ReadsAlong,
    ): WatchRow {
        val path = "watch[$index]"
        val himself = row.reader == row.through
        if (himself) fault(book.at("$path.reader"), "Nobody reads along through himself")
        if (row.through == player && row.way != WatchWay.IN_HAND && row.name.isEmpty()) {
            val message = "The page of devices needs a 'name' for it, or the player could not find what is open"
            fault(book.at(path), message)
        }
        val words = if (himself) emptyList() else row.over
        val open = words.flatMapTo(mutableSetOf()) { conversations(it, row, book.at("$path.over")) }
        val name = DeviceName(row.name, row.place).takeIf { row.name.isNotEmpty() }
        return with(row) {
            WatchRow(id, reader, through, open, way, given, past, from, until, name, book.at(path))
        }
    }

    private fun own(
        index: Int,
        row: OwnDevice,
    ): WatchRow =
        with(row) {
            val name = DeviceName(name, place)
            val ref = book.at("device[$index]")
            if (by ==
                player
            ) {
                fault(book.at("device[$index].by"), "The player holds this phone, so say who holds that device")
            }
            WatchRow(id, by ?: player, player, emptySet(), WatchWay.LINKED, given, false, from, until, name, ref)
        }

    private fun WatchRow.shutsFirst(): Boolean {
        if (from == null || until == null || from.season != until.season) return false
        return compareValuesBy(until, from, { it.episode }, { it.pc }) < LATER
    }

    private fun conversations(
        word: String,
        row: ReadsAlong,
        ref: SourceRef,
    ): List<ThreadId> {
        val some = threads.values.filter { word == EVERY || word == "app:${it.host}" || word == it.id.value }
        val open = some.filter { it.kind != ThreadKind.APP && it.opensTo(row.reader, row.through) }
        if (some.isEmpty()) fault(ref, "There is no conversation '$word'")
        if (some.isNotEmpty() && open.isEmpty()) {
            fault(ref, "'$word' holds nothing that ${row.reader} can only read through ${row.through}")
        }
        return open.map { it.id }
    }

    /** People come and go in a group, so there the roster of the first day settles nothing. */
    private fun ThreadDef.opensTo(
        reader: ContactId,
        through: ContactId,
    ): Boolean =
        kind !in SpeakerResolver.directThreads || members.isEmpty() || (through in members && reader !in members)

    private fun fault(
        ref: SourceRef,
        message: String,
    ) {
        problems.add(invalid(ref, message, WatchCodes.ROW))
    }

    private companion object {
        const val EVERY = "all"
        const val LATER = 1
        val NAME = Regex("[a-z0-9]+(-[a-z0-9]+)*")
    }
}

/** Finds the faults of the file, and turns it into a table for every episode once it has none. */
internal object WatchBooks : SeasonCheck, TableMaker {
    override fun check(input: SeasonInput): List<Problem> = lower(input).problemsOrEmpty()

    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        for ((episode, made) in lower(input).getOrNull().orEmpty()) made.into(episode, into)
    }

    /** The season with every window that stands in its books. */
    fun readable(input: SeasonInput): Readable {
        val rules =
            lower(input)
                .getOrNull()
                .orEmpty()
                .mapValues { it.value.table }
        return Readable(input.source.cast, input.tree, input.episodes, rules, input.source.phones)
    }

    private fun lower(input: SeasonInput): Outcome<Map<Int, EpisodeWatch>> {
        val book = input.books.of(WatchBook.TABLE) ?: return Outcome.Ok(emptyMap())
        return WatchRows(input, book).read().flatMap { WatchLowering(input).lower(it) }
    }
}
