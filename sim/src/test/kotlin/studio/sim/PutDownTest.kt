package studio.sim

import studio.engine.save.SaveCodec
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

internal class PutDownTest {
    private val mini = LocalSimulation.mini.title

    @Test
    fun tenThousandSeasonsEndTheSameWhereverThePhoneWasPutDown() {
        val start = TimeSource.Monotonic.markNow()
        val down = PutDownRun(mini, LocalPacks.mini).play(SEASONS, SEED)
        System.out.appendLine(
            "$SEASONS pairs in ${start.elapsedNow().inWholeMilliseconds} ms, put down at ${down.pauses}",
        )
        assertEquals(SEASONS, down.seasons)
        assertEquals(emptyList(), down.apart)
        val all = down.pauses.values.sum()
        val evenings = SEASONS * LocalPacks.mini.size
        assertTrue(all in evenings + evenings / SHARE..evenings + evenings / HALF, "some twice in a row: $all")
        for (kind in listOf(Pause.WAIT, Pause.QUESTION, Pause.PROOF)) {
            assertTrue(assertNotNull(down.pauses[kind], "$kind") > all / SHARE, "${down.pauses}")
        }
    }

    @Test
    fun aQuestionThatRunsOutIsPutDownToo() {
        val down =
            PutDownRun(LocalSimulation.load("p70").title, LocalPacks.read("titles/_fixtures/p70")).play(FEW, SEED)
        assertEquals(emptyList(), down.apart)
        assertTrue(assertNotNull(down.pauses[Pause.CLOCK]) > FEW / SHARE, "${down.pauses}")
    }

    @Test
    fun aSaveThatForgetsOneMeterIsFoundWithItsSeedAndItsLine() {
        val forgetful =
            PutDownRun(mini, LocalPacks.mini) { file ->
                val saved = assertNotNull(file.current)
                val meters = saved.carry.meters
                val less = meters.keys.firstOrNull()?.let(meters::removing) ?: meters
                SaveCodec.encode(file.copy(current = saved.copy(carry = saved.carry.copy(meters = less))))
            }
        val down = forgetful.play(FEW, SEED)
        assertTrue(down.apart.isNotEmpty())
        for (found in down.apart) {
            assertEquals("s1.e2", found.episode, "the first evening begins without any meter")
            assertNotNull(found.line)
            assertEquals(found, forgetful.again(found.seed))
        }
        assertEquals(down, forgetful.play(FEW, SEED), "the same seed, the same places")
    }

    @Test
    fun theLineIsTheOneHeWasLookingAt() {
        val lost = PutDownRun(mini, LocalPacks.mini) { byteArrayOf() }.play(FEW, SEED).apart
        assertEquals(FEW * LocalPacks.mini.size, lost.size)
        val lines =
            LocalPacks.mini.associate { episode ->
                val ops = episode.pack.ops.withIndex()
                val waits = ops.filter { (_, op) -> op is Op.Ask || op is Op.Page || op is Op.Say }
                episode.pack.address to waits.map { episode.sources.refs[it.index].line }
            }
        for (found in lost) assertTrue(found.line in lines.getValue(found.episode), "$found")
        for (episode in LocalPacks.mini) {
            val questions =
                episode.pack.ops.indices
                    .filter { episode.pack.ops[it] is Op.Ask }
            val asked = questions.map { episode.sources.refs[it].line }
            val named = lost.filter { it.episode == episode.pack.address }.map { it.line }
            assertTrue(named.any(asked::contains), "a question is named by its own line, not by the next: $named")
        }
    }

    private companion object {
        const val SEASONS = 10_000
        const val FEW = 40
        const val SHARE = 10
        const val HALF = 2
        const val SEED = 60L
    }
}
