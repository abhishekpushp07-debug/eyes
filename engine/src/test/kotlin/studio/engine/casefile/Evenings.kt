package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.silent
import studio.engine.ending.Seasons
import studio.engine.query.visibleFragment
import studio.engine.randomPlay
import studio.engine.save.SaveFile
import studio.engine.session.History
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.CaseTable
import studio.script.model.story.SuspectTable

/** What stands in place of a name that he does not know. */
internal const val MASKED: String = "••••"
private val unknown = ContactId("sedge")
private const val START = 0
private const val FIRST = 1

/** One evening as somebody played it. [steps] has what the engine did at the start and after each input. */
internal class Evening(
    val pack: EpisodePack,
    val carry: Carry,
    val seed: Long,
    val steps: List<Step>,
    val journal: Journal,
) {
    val world: World get() = steps.last().world
}

internal class Season(
    val evenings: List<Evening>,
    val file: SaveFile,
)

/** A season that somebody plays by chance, as the save has it and as he lived it. */
internal fun Seasons.walk(seed: Long): Season {
    var file = SaveFile(title.manifest.id, title.manifest.version)
    val evenings =
        episodes.map { episode ->
            val pack = pack(episode)
            val carry = file.season.carryFor(episode)
            val steps = mutableListOf<Step>()
            val inputs = randomPlay(pack, World.start(title, pack, carry, seed), seed + episode, steps::add)
            file = with(this) { file.finish(episode, seed, inputs) }
            Evening(pack, carry, seed, steps, Journal(inputs.toPersistentList()))
        }
    return Season(evenings, file)
}

/** What the phone would show of [evening] after so many inputs, once row [revealed] is on the screen. */
internal fun Evening.frame(
    inputs: Int = journal.inputs.size,
    revealed: Int = steps[inputs].world.seq,
): SessionState {
    val world = steps[inputs].world
    val ended = steps[inputs].block == Block.Ended && revealed == world.seq
    val rows = steps.take(inputs.inc()).fold(StoryRows.Builder()) { rows, step -> rows.record(step) }.build()
    return SessionState(
        view = RevealedWorld(world, revealed, pack, rows),
        director = DirectorState(DirectorMode.IDLE, revealed, locked = false),
        status = if (ended) SessionStatus.EPISODE_ENDED else SessionStatus.PLAYING,
    )
}

/** The rows of an evening down to [revealed], without the marks that nobody sees. */
internal fun Evening.shown(revealed: Int): List<Int> =
    (world.threads.values.flatMap { it.items } + world.timelines.values.flatten())
        .filterNot { it.silent }
        .map { it.seq }
        .filter { it in FIRST..revealed }
        .sorted()

/** Opening an envelope, or a name in the night, is an input like any other, but no row stands for it. */
internal fun Evening.isQuiet(input: Int): Boolean =
    (journal.inputs[input] as? Input.Choose)?.let { pack.interactions[it.interaction].tool } in
        setOf(CaseTable.ENVELOPE, SuspectTable.NIGHT)

/** Every moment of an evening: after each input, row by row. */
internal fun Evening.frames(): Sequence<SessionState> =
    sequence {
        for (inputs in steps.indices) {
            val from = if (inputs == START) START else steps[inputs.dec()].world.seq
            for (revealed in from..steps[inputs].world.seq) yield(frame(inputs, revealed))
        }
    }

/** Everything that a chapter tells. */
internal fun Chapter.page(): List<Any> = listOf(number, date, rows, papers, answers, flags)

/** The book at [frame], which is a moment of this season, when only the evenings before it are in the save. */
internal fun Season.book(
    frame: SessionState,
    history: History,
): Book {
    val before = file.season.results.take(frame.episode.episode.dec())
    return runBlocking { history.book(frame, SeasonState(before.toPersistentList())) }
}

/** Counted without the code under test: every row up to [revealed], and the questions he had answered by then. */
internal fun Evening.read(revealed: Int): List<String> {
    val step = steps.first { it.world.seq >= revealed }
    val rows = step.world.run { threads.values.flatMap { it.items } + timelines.values.flatten() }
    val answered = journal.inputs.filterIndexed { index, _ -> steps[index].world.seq < revealed }
    return rows.filter { it.seq <= revealed }.flatMap { shown(it) } + answered.flatMap { asked(it) }
}

private fun Evening.shown(item: Item): List<String> =
    when (item) {
        is Item.Bubble -> {
            listOf(item.visibleFragment(), name(item.from))
        }

        is Item.Pill -> {
            item.event.fields.values
                .toList()
        }

        is Item.PinDrop -> {
            pack.pins.single { it.id == item.pin }.let { listOf(it.title, it.description) }
        }

        is Item.PlayerAction -> {
            listOf(item.label)
        }

        else -> {
            emptyList()
        }
    }

private fun Evening.name(id: ContactId): String =
    if (id == unknown) {
        MASKED
    } else {
        world.cast.contacts
            .first { it.id == id }
            .name
    }

private fun Evening.asked(input: Input): List<String> {
    val choice = input as? Input.Choose
    val def = pack.interactions[choice?.interaction ?: (input as? Input.Submit)?.interaction ?: return emptyList()]
    return listOf(def.prompt) +
        (
            choice?.let { listOf(def.options[it.option].label) }
                ?: def.options.flatMap { listOf(it.label, FourDays.sentence(it.label)) }
        )
}
