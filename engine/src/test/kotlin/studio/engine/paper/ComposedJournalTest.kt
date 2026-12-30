package studio.engine.paper

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import studio.engine.EngineFixture
import studio.engine.director.RevealedWorld
import studio.engine.paper.Desk.kept
import studio.engine.paper.Desk.page
import studio.engine.paper.Desk.play
import studio.engine.paper.Desk.replay
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.History
import studio.engine.session.ReplayCodes
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.OptionDef
import studio.script.model.story.Clause
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ComposedJournalTest {
    private val desk = Desk.episode()

    private class Die(
        seed: Int,
    ) {
        private var rng = Rng(seed.toLong())

        fun roll(sides: Int): Int = rng.nextInt(sides).also { rng = it.second }.first
    }

    /** A page written the way a hand does: here a sentence, there one taken back, and at last what the officer waits for. */
    private fun Die.pages(): List<Input.Submit> {
        var page = Composition.of(Desk.form)
        val pages =
            List(roll(MOST)) {
                repeat(roll(TOUCHES)) {
                    val at = roll(Desk.form.clauses.size)
                    page = if (roll(TWO) == NONE) page.write(at) else page.takeBack(roll(page.places.size))
                }
                page
            }
        val last = page.write(OPENED)
        return (pages.filter { "opened" !in it.picked } + last).map { Input.Submit(NONE, it.answer) }
    }

    private fun EngineFixture.file(
        current: CurrentEpisode? = null,
        result: EpisodeResult? = null,
    ): SaveFile {
        val season = SeasonState(result?.let { persistentListOf(it) } ?: persistentListOf())
        val file = SaveFile(first.manifest.id, first.manifest.version, current = current, season = season)
        return assertNotNull(SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
    }

    /** What the disk gives back of the running episode and of the finished one. */
    private fun EngineFixture.saved(played: Pair<World, Journal>): Pair<Journal, SeasonState> {
        val (world, journal) = played
        val hashes = second.header.run { contentHash to structureHash }
        val running = file(CurrentEpisode(world.episode, hashes.first, hashes.second, journal = journal)).current
        val result = assertNotNull(world.result)
        val codes = ReplayCodes(first, second, result).record(assertNotNull(running))
        return running.journal to file(result = result.copy(replay = codes)).season
    }

    private fun List<WrittenPaper>.words() =
        map { paper ->
            paper.lines.map { it.text to it.struck } to paper.signed?.at
        }

    @Test
    fun fiveHundredPagesComeBackAsTheyWereWritten() =
        runTest {
            var struck = NONE
            for (seed in ONE..PAGES) {
                val route = Die(seed).pages()
                val played = desk.play(*route.toTypedArray())
                val live = RevealedWorld(played.first, played.first.seq, desk.second).signedStatements().words()
                assertEquals(ONE, live.size, "$seed")
                val (journal, season) = desk.saved(played)
                assertEquals<List<Input>>(route, journal.written(), "$seed")
                assertEquals<List<Input>>(route, desk.kept(played).written(), "$seed")
                val key = played.first.episode
                val past = History(desk.first) { desk.second }.papers(key.copy(episode = key.episode.inc()), season)
                assertEquals(live, past.words(), "$seed")
                struck += live.single().first.count { (_, out) -> out }
            }
            assertTrue(struck > STRUCK, "$struck")
        }

    @Test
    fun aSentenceTheTableHasLostLeavesTheRestAndNeverAnEmptySheet() {
        val anything = OptionDef("Any page", targets = listOf(ClauseTarget(listOf("opened"), ClauseTerms())))
        val before = Desk.episode(options = listOf(anything))
        for ((picked, expected) in listOf(
            listOf("knew", "monday") to "On Monday I had the key.",
            listOf("knew") to DEED,
        )) {
            val journal = before.play(page(*picked.toTypedArray())).second
            val later =
                Desk.episode(
                    Desk.form.copy(clauses = Desk.form.clauses.filter { it.id != "knew" }),
                    listOf(anything),
                )
            val world = later.replay(journal)
            val paper = RevealedWorld(world, world.seq, later.second).signedStatements().words().single()
            assertEquals(listOf(expected to false), paper.first)
        }
    }

    /** The pages as they were handed in. What came of each one stands beside it in the journal. */
    private fun Journal.written() =
        inputs.map { input ->
            input as Input.Submit
            assertNotNull(input.option)
            input.copy(option = null)
        }

    private fun option(
        vararg example: String,
        terms: ClauseTerms = ClauseTerms(),
    ) = OptionDef("Page", targets = listOf(ClauseTarget(example.toList(), terms)))

    /** Signed is signed: an update may ask more of the next page, not of the one that was taken. */
    @Test
    fun aPageThatWasTakenIsNeverJudgedAgain() =
        runTest {
            val day = ClauseTerms(needs = listOf(listOf("monday")))
            val before = Desk.episode(options = listOf(option("opened")))
            val played = before.play(page("opened"))
            val taken = RevealedWorld(played.first, played.first.seq, before.second).signedStatements().words()
            val (journal, season) = before.saved(played)
            val key = played.first.episode
            for ((name, options) in mapOf(
                "stricter" to listOf(option("monday", terms = day)),
                "another option takes it now" to listOf(option("monday", terms = day), option("opened")),
            )) {
                val later = Desk.episode(options = options)
                val world = later.replay(journal)
                assertEquals(
                    taken,
                    RevealedWorld(world, world.seq, later.second).signedStatements().words(),
                    "running, $name",
                )
                assertEquals(
                    NONE,
                    world.pending
                        .attempt(NONE)
                        .answers
                        .single()
                        .option,
                    "running, $name",
                )
                val next = key.copy(episode = key.episode.inc())
                val past = History(later.first) { later.second }
                assertEquals(taken, past.papers(next, season).words(), "finished, $name")
                val answers =
                    past
                        .episodes(next, season)
                        .single()
                        .raw.pending
                        .attempt(NONE)
                        .answers
                assertEquals(NONE, answers.single().option, "finished, $name")
            }
        }

    /** Two packs: the writer finds better words, and the paper of last night says what it said. */
    @Test
    fun anUpdateChangesWhatIsOfferedAndNotWhatWasSigned() {
        val journal = desk.play(page("monday", "opened")).second
        val clauses = Desk.form.clauses.map { if (it.id == "monday") it.copy(retired = true) else it }
        val better = Clause("noon", "On Monday, at noon.", slot = "day", says = listOf("day"))
        val later = Desk.episode(Desk.form.copy(clauses = clauses + better))
        val world = later.replay(journal)
        val paper = RevealedWorld(world, world.seq, later.second).signedStatements().words().single()
        assertEquals(listOf("On Monday I had the key." to false, "I opened the box." to false), paper.first)
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val OPENED = 2
        const val MOST = 4
        const val TOUCHES = 6
        const val PAGES = 500
        const val STRUCK = 50
        const val DEED = "I opened the box."
    }
}
