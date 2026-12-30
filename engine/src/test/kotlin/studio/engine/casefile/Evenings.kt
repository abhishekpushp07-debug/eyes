package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.silent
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
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.story.CaseTable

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

/** Opening an envelope is an input like any other, but he answers nothing with it. */
internal fun Evening.opensAnEnvelope(input: Int): Boolean =
    (journal.inputs[input] as? Input.Choose)?.let { pack.interactions[it.interaction].tool } == CaseTable.ENVELOPE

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
