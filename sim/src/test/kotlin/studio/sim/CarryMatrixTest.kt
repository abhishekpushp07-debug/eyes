package studio.sim

import org.junit.Test
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.script.model.ir.Op
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CarryMatrixTest {
    @Test
    fun packUsageDeductsEvenUnreadBranchesFromOutstandingFlags() {
        for (season in listOf(LocalPacks.mini, LocalPacks.season)) {
            val matrix = CarryMatrix()
            season.forEach { matrix.usage(it.pack) }
            val reads =
                season
                    .flatMap { it.pack.ops }
                    .filterIsInstance<Op.JumpUnless>()
                    .flatMap { it.expr.flags }
                    .toSet()
            val writes = mutableSetOf<FlagId>()
            for (episode in season) {
                val pack = episode.pack
                writes.addAll(pack.interactions.flatMap { it.options }.flatMap { it.flags })
                val unused = matrix.summary(pack.header.episode).unread
                assertTrue(unused == writes - reads)
            }
        }
    }

    @Test
    fun allFieldsMatterAndMutableCallersCannotRewriteThePast() {
        val flags = mutableSetOf(FlagId("A"))
        val carry = CarryKey(flags, setOf(PinId("p")), emptyMap())
        val matrix = CarryMatrix()
        matrix.record(ONE, carry)
        matrix.record(ONE, carry)
        flags.clear()
        matrix.record(ONE, carry)
        matrix.record(ONE, carry.copy(pins = emptySet()))
        val first = matrix.summary(ONE)
        assertEquals(THREE, first.distinct)
        assertEquals(TWO, first.frequent.first().second)
        assertTrue(
            first.frequent
                .first()
                .first.flags
                .isNotEmpty(),
        )
    }

    @Test
    fun tiedTopTwentyAreStableAndReadsIncludeLaterEpisodes() {
        val keys = (ONE..CARRY_COUNT).map { CarryKey(emptySet(), emptySet(), mapOf(MeterId("count") to it)) }

        fun summarize(order: List<CarryKey>): CarrySummary {
            val matrix = CarryMatrix()
            order.forEach { matrix.record(ONE, it) }
            matrix.usage(ONE, setOf(FlagId("A"), FlagId("B")), emptySet())
            matrix.usage(TWO, emptySet(), setOf(FlagId("A")))
            return matrix.summary(ONE)
        }
        val summary = summarize(keys)
        assertEquals(CARRY_COUNT, summary.distinct)
        assertEquals(TOP_COUNT, summary.frequent.size)
        assertEquals(setOf(FlagId("B")), summary.unread)
        assertEquals(summary, summarize(keys.reversed()))
    }
}

private const val CARRY_COUNT = 25
private const val ONE = 1
private const val THREE = 3
private const val TOP_COUNT = 20
private const val TWO = 2
