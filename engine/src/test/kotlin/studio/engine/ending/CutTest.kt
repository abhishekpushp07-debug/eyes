package studio.engine.ending

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.director.RevealedWorld
import studio.engine.randomPlay
import studio.engine.referenceId
import studio.engine.save.SaveFile
import studio.engine.session.ReplayCodes
import studio.engine.session.Restored
import studio.engine.session.ViewState
import studio.engine.session.rebuild
import studio.engine.vm.Input
import studio.engine.vm.Replayer
import studio.engine.vm.history
import studio.engine.world.AttemptState
import studio.engine.world.EpisodeResult
import studio.engine.world.World
import studio.script.model.ir.OpContext
import studio.script.model.story.EndingTable.Turn
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CutTest {
    private val seasons = listOf("mini", "p72", referenceId).map(::Seasons)

    private inner class Case(
        val season: Seasons,
        val first: SaveFile,
        val turn: Turn,
        val seed: Long,
    ) {
        val pack = season.pack(turn.episode)
        val result = first.season.results[turn.episode.dec()]
        val old = ReplayCodes(season.title, pack, result).journal().inputs

        fun cut(file: SaveFile = first): Cut = assertNotNull(file.cut(season.title, pack, turn, NOW))

        fun open(cut: Cut): World {
            val boot = assertNotNull(rebuild(season.title, pack, cut.file, seed).getOrNull())
            assertEquals(
                cut.exact,
                boot.notice == null &&
                    boot.world.pending.attempts
                        .isNotEmpty(),
            )
            return boot.world
        }

        private val Restored.world get() = step.world

        /** From the cut to the end of the season, with [answers] for this episode and [later] for the ones behind it. */
        fun finish(
            cut: Cut,
            answers: List<Input>,
            later: (Int, World) -> List<Input>,
        ): SaveFile =
            with(season) {
                val journal = checkNotNull(cut.file.current).journal.inputs
                var file = cut.file.copy(current = null).finish(turn.episode, seed, journal + answers)
                for (episode in turn.episode.inc()..episodes.last) {
                    val start = World.start(title, pack(episode), file.season.carryFor(episode), seed)
                    file = file.finish(episode, seed, later(episode, start))
                }
                file
            }
    }

    /** Every question he settled, on many roads. Where a check plays on to the end of the season, fewer have to do. */
    private fun everyTurn(
        last: Long = ROADS,
        check: Case.() -> Unit,
    ) {
        val roads = seasons.flatMap { season -> (FIRST_SEED..last).map { Triple(season, season.play(it), it) } }
        val cases = roads.flatMap { (season, first, seed) -> first.turns().map { Case(season, first, it, seed) } }
        assertTrue(cases.size > roads.size, "the roads have questions")
        cases.forEach(check)
    }

    private fun SaveFile.turns(): List<Turn> =
        season.results.flatMapIndexed { index, result ->
            result.attempts.filter { it.settled != null }.map { Turn(index.inc(), it.index, BOTH) }
        }

    @Test
    fun heStandsBeforeTheQuestionAndHasNotTriedAnything() =
        everyTurn {
            val cut = cut()
            val world = open(cut)
            assertTrue(cut.exact)
            assertTrue(world.pending.interaction == turn.interaction || turn.interaction in world.pending.optional)
            val attempt = world.pending.attempt(turn.interaction)
            assertEquals(AttemptState.OPEN, attempt.state)
            assertTrue(attempt.settled == null && attempt.tried.isEmpty() && attempt.pins.isEmpty())
            assertEquals(
                first.season.results.take(turn.episode.dec()),
                cut.file.season.results
                    .toList(),
            )
        }

    @Test
    fun everyRowHeHadReadStandsInItsPlaceAndCallsForNobody() =
        everyTurn {
            val cut = cut()
            val world = open(cut)
            val start = World.start(season.title, pack, first.season.carryFor(turn.episode), result.replay.seed)
            val whole = assertNotNull(Replayer.history(pack, start, ReplayCodes(season.title, pack, result).journal()))
            for ((id, thread) in world.threads) {
                assertEquals(
                    whole.threads
                        .getValue(id)
                        .items
                        .take(thread.items.size),
                    thread.items.toList(),
                )
                assertEquals(
                    START,
                    cut.file.view.unread(id, RevealedWorld(world, world.seq).items(OpContext.InThread(id))),
                )
            }
        }

    @Test
    fun theSameAnswersGiveTheSameSeason() =
        everyTurn(WHOLE_ROADS) {
            val cut = cut()
            val answers = old.drop(checkNotNull(cut.file.current).journal.inputs.size)
            val again =
                finish(cut, answers) { episode, _ ->
                    ReplayCodes(
                        season.title,
                        season.pack(episode),
                        first.season.results[episode.dec()],
                    ).journal().inputs
                }
            assertEquals(first.season.results.map { it.story() }, again.season.results.map { it.story() })
        }

    /** Two seasons that part at a question are the same file before it, so the cut cannot hold a word of either. */
    @Test
    fun nothingThatCameLaterIsLeftInTheCut() =
        everyTurn(WHOLE_ROADS) {
            val cut = cut()
            val answers = randomPlay(pack, open(cut), seed.inv())
            val other =
                finish(cut, answers) { episode, start -> randomPlay(season.pack(episode), start, seed.inv() - episode) }
            assertEquals(cut, cut(other))
            val pinned = ViewState.PagePin(pack.header.season.value, turn.episode, turn.interaction)
            val marked = other.copy(view = ViewState(ViewState.Player(pagePins = listOf(pinned).toPersistentList())))
            assertEquals(cut, cut(marked))
        }

    @Test
    fun anOldRoadThatNoLongerFitsStartsItsEpisodeAgain() =
        everyTurn {
            val broken =
                result.copy(
                    replay =
                        result.replay.copy(
                            codes =
                                result.replay.codes
                                    .subList(START, START)
                                    .toPersistentList(),
                        ),
                )
            val results = first.season.results.replacingAt(turn.episode.dec(), broken)
            val cut = cut(first.copy(season = first.season.copy(results = results)))
            assertFalse(cut.exact)
            val current = checkNotNull(cut.file.current)
            assertTrue(
                current.journal.inputs.isEmpty() && current.director.revealed == START && current.director.locked,
            )
            assertEquals(turn.episode, current.key.episode)
        }

    @Test
    fun aTurnHeNeverReachedAndAForeignScriptGiveNothing() {
        val (mini, other, _) = seasons
        val file = mini.play(START.toLong())
        val beyond = Turn(mini.episodes.last.inc(), START, BOTH)
        assertNull(file.cut(mini.title, mini.pack(mini.episodes.last), beyond, NOW))
        val turn = Turn(mini.episodes.first, START, BOTH)
        assertNull(file.cut(mini.title, other.pack(mini.episodes.first), turn, NOW))
        assertNull(file.cut(mini.title, mini.pack(mini.episodes.last), turn, NOW))
    }

    /** All that counts of an episode. How long he took and how he laid his hand on a tool do not. */
    private fun EpisodeResult.story() = listOf(carry, stats, attempts, replay)

    private companion object {
        const val START = 0
        const val FIRST_SEED = 0L
        const val ROADS = 66L
        const val WHOLE_ROADS = 11L
        const val BOTH = 2
        const val NOW = 5_000L
    }
}
