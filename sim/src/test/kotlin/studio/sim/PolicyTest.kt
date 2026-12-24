package studio.sim

import org.junit.Test
import studio.kernel.Rng
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class PolicyTest {
    private val choices = List(OPTION_COUNT) { Move(it, MoveKind.CHOOSE, OptionKey(ZERO, it), it == TWO) }

    @Test
    fun everyLaunchValueIsUniqueAndCreatesAPlayablePolicy() {
        for (policy in PolicyId.entries) {
            assertEquals(policy, PolicyId.parse(policy.id))
            val move = policy.create(listOf(ONE)).choose(choices, emptyList(), Rng(SEED))
            assertTrue(move in choices)
        }
        assertEquals(null, PolicyId.parse("wrong_first"))
    }

    @Test
    fun uniformIsReproducibleAndWeightedOptionsCoverAFlatMenuEarlier() {
        fun sequence(seed: Long) = List(DRAWS) { Random<Int>().choose(choices, emptyList(), Rng(seed + it)) }
        assertEquals(sequence(SEED), sequence(SEED))

        fun cover(weighted: Boolean): Int {
            val counts = mutableMapOf<OptionKey, Int>()
            for (index in ONE..LIMIT) {
                val policy = if (weighted) Weighted<Int>(counts) else Random()
                val move = policy.choose(choices, emptyList(), Rng(index.toLong()))
                counts.merge(requireNotNull(move.key), ONE, Int::plus)
                if (counts.size == choices.size) return index
            }
            error("Sample did not cover all options")
        }
        val weighted = cover(true)
        val random = cover(false)
        java.util.logging.Logger
            .getLogger(javaClass.name)
            .info("Menu coverage weighted=$weighted random=$random")
        assertEquals(OPTION_COUNT, weighted)
        assertTrue(weighted < random)
    }

    @Test
    fun referenceWrongScriptedAndCautiousRespectTheirPolicies() {
        val seed = Rng(SEED)
        assertEquals(TWO, FirstRight<Int>().choose(choices, emptyList(), seed).input)
        assertEquals(ONE, WrongFirst<Int>().choose(choices, listOf(ZERO), seed).input)
        assertEquals(THREE, Scripted(listOf(THREE)).choose(choices, emptyList(), seed).input)
        assertFailsWith<IllegalArgumentException> { Scripted(listOf(-ONE)).choose(choices, emptyList(), seed) }
        val cautious = Cautious<Int>()
        val outcomes = listOf(Move(ZERO, MoveKind.CLAIM), Move(ONE, MoveKind.DECLINE), Move(TWO, MoveKind.DISMISS))
        val sampled = List(RUNS) { cautious.choose(outcomes, emptyList(), Rng(it.toLong())).kind }
        assertTrue(sampled.count { it == MoveKind.DECLINE } in DECLINE_MIN..DECLINE_MAX)
        assertTrue(sampled.count { it == MoveKind.DISMISS } in DISMISS_MIN..DISMISS_MAX)
    }
}

private const val DECLINE_MAX = 1150
private const val DECLINE_MIN = 850
private const val DISMISS_MAX = 2150
private const val DISMISS_MIN = 1850
private const val DRAWS = 20
private const val LIMIT = 1000
private const val ONE = 1
private const val OPTION_COUNT = 32
private const val RUNS = 4000
private const val SEED = 7L
private const val THREE = 3
private const val TWO = 2
private const val ZERO = 0
