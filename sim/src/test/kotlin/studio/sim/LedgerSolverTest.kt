package studio.sim

import studio.engine.query.Ledgers
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.sharedWords
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** `p61`, solved by somebody who has nothing but his phone: his own messages, two papers and what people write to him. */
@Suppress("MagicNumber") // Two answers are the fewest that are still a question.
internal class LedgerSolverTest {
    private val inputs =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p61")).getOrNull())
    private val threads = inputs.title.cast.threads

    /** What stays the same on the phone when the clue is gone, and every answer that was right beside it. */
    private val answers = mutableMapOf<String, MutableSet<Target>>()

    @Test
    fun threeQuestionsHaveOneAnswerInEveryWorldAndTwoWithoutTheirClue() {
        val worlds = List(SEASONS) { Season(it.toLong()).play() }.toSet()
        assertEquals(WORLDS, worlds.size)
        val twins = worlds.map { world -> world.map(::otherFriend).toSet() }.toSet()
        assertEquals(worlds, twins, "Nothing but the road decides: with the friends exchanged it is the same story")
        assertEquals(listOf(BAG to 1, BOOK to 2), answers.filterKeys { ' ' !in it }.map { it.key to it.value.size })
        val sentences = answers.filterKeys { ' ' in it }
        assertEquals(listOf(2, 2), sentences.map { it.value.size }, "One sentence, and it was the one or the other")
    }

    private fun otherFriend(flag: String): String =
        when {
            flag.startsWith("BEA_") -> flag.replace("BEA_", "IVO_")
            flag.startsWith("IVO_") -> flag.replace("IVO_", "BEA_")
            else -> flag
        }

    @Test
    fun tenThousandSeasonsAndNobodyIsStuck() {
        val folder = Files.createTempDirectory("p61").also { it.toFile().deleteOnExit() }
        val result = SimStudio(Fixtures.repoRoot()).run(SimRequest("p61", MANY, SEED, null), folder)
        assertTrue(result.successful, result.lines().joinToString())
        assertEquals(MANY, result.runs)
    }

    private inner class Season(
        private val seed: Long,
    ) {
        private val solved = mutableSetOf<Pair<Int, Int>>()

        /** The flags with which it ends. The answers he gives are random; the solver only looks on. */
        fun play(): Set<String> {
            val end =
                inputs.episodes.fold(Carry()) { carry, pack ->
                    inputs.evening(pack, carry, seed) { session, frame -> look(pack, session, frame) }
                }
            assertEquals(QUESTIONS, solved.size, "Season $seed")
            return end.flags.map { it.value }.toSet()
        }

        private fun look(
            pack: EpisodePack,
            session: TitleSession,
            frame: SessionState,
        ) {
            val question = frame.interaction?.index ?: return
            val leak = Ledgers.leak(frame)
            val gaps = Ledgers.gaps(session, frame)
            if ((leak == null && gaps == null) || !solved.add(pack.header.episode to question)) return
            val options = pack.interactions[question].options
            assertTrue(options.size >= 2, "Season $seed: one answer in a list is no question")
            val right = options.single { it.result == ChoiceResult.RIGHT }.targets.single()
            if (leak != null) {
                assertEquals(setOf(right), whose(leak, leak.mine), "Season $seed: ${leak.came}")
                assertTrue(whose(leak, emptyList()).size >= 2)
                answers.getOrPut(leak.came.words) { mutableSetOf() } += right
            }
            if (gaps != null) {
                val lines = assertNotNull(FileContent.Log.Table.read(pack.direction["log.${gaps.paper.value}"])).rows
                val rows = threads.flatMap { frame.view.items(OpContext.InThread(it.id)) }
                val said = rows.filterIsInstance<Item.Bubble>()
                assertEquals(setOf(right), hours(gaps, lines, said), "Season $seed: ${gaps.paper}")
                assertTrue(hours(gaps, emptyList(), emptyList()).size >= 2)
                answers.getOrPut(gaps.paper.value) { mutableSetOf() } += right
            }
        }
    }

    /** He lays the sentence on each of his messages. Whoever got the one it fits best is the one. */
    private fun whose(
        leak: Ledgers.Leak,
        mine: List<Ledgers.Version>,
    ): Set<Target> {
        val fit = mine.groupBy { sharedWords(leak.came.words, it.words).maxOfOrNull { run -> run.here.count() } ?: 0 }
        val people =
            fit
                .maxByOrNull { it.key }
                ?.value
                .orEmpty()
                .flatMap { readers(it.on) }
        return leak.faces
            .filter { people.isEmpty() || it in people }
            .map(::ContactTarget)
            .toSet()
    }

    private fun readers(thread: ThreadId): Set<ContactId> = threads.single { it.id == thread }.members.toSet()

    /** An hour is empty when nobody signed for it, or when the one who signed was seen somewhere else. */
    private fun hours(
        gaps: Ledgers.Gaps,
        lines: List<FileContent.Log.Row>,
        said: List<Item.Bubble>,
    ): Set<Target> {
        val unsigned =
            lines.zipWithNext { above, below ->
                val until = above.cells.lastOrNull()?.let { StoryClock.parse(it).getOrNull() } ?: below.time
                Target.Time(above.time, below.time).takeIf { until != below.time }
            }
        val seen = said.filter { SIGNER in (it.body as? Body.Text)?.text.orEmpty() }.mapNotNull { it.at?.clock }
        val open = gaps.between.filter { hour -> hour in unsigned || seen.any { hour.holds(it) } }
        return open.ifEmpty { gaps.between }.toSet()
    }

    private fun Target.Time.holds(clock: StoryClock): Boolean = clock.after(from) <= to.after(from)

    private fun StoryClock.after(other: StoryClock): Int = (minuteOfDay - other.minuteOfDay).mod(DAY)

    private companion object {
        const val DAY = 1_440
        const val SEASONS = 400
        const val WORLDS = 32
        const val QUESTIONS = 3
        const val MANY = 10_000
        const val SEED = 61L
        const val BAG = "bag-31"
        const val BOOK = "gate-book"
        const val SIGNER = "Pell"
    }
}
