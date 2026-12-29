package studio.sim

import org.junit.Test
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.script.model.ir.Op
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
                val saved = assertNotNull(written(file)?.current)
                val meters = saved.carry.meters
                val less = meters.keys.firstOrNull()?.let(meters::removing) ?: meters
                file.copy(current = saved.copy(carry = saved.carry.copy(meters = less)))
            }
        val down = forgetful.play(FEW, SEED)
        assertTrue(down.apart.isNotEmpty())
        for (found in down.apart) {
            assertEquals("s1.e2", found.episode, "the first evening begins without any meter")
            assertNotNull(found.line)
            assertEquals(found, forgetful.again(found.seed))
        }
        assertEquals(
            down.apart,
            forgetful.play(FEW, SEED).apart.take(down.apart.size),
            "the same seed, the same places",
        )
    }

    @Test
    fun theLineIsTheOneHeWasLookingAt() {
        val lost = PutDownRun(mini, LocalPacks.mini) { null }.play(FEW, SEED).apart
        assertEquals(FEW * LocalPacks.mini.size, lost.size)
        val lines =
            LocalPacks.mini.associate { episode ->
                val ops = episode.pack.ops.withIndex()
                val waits = ops.filter { (_, op) -> op is Op.Ask || op is Op.Page || op is Op.Say }
                episode.pack.address to waits.map { episode.sources.refs[it.index].line }
            }
        for (found in lost) assertTrue(found.line in lines.getValue(found.episode), "$found")
    }

    private fun written(file: SaveFile): SaveFile? = SaveCodec.decode(SaveCodec.encode(file)).getOrNull()

    private companion object {
        const val SEASONS = 10_000
        const val FEW = 40
        const val SHARE = 10
        const val HALF = 2
        const val SEED = 60L
    }
}
