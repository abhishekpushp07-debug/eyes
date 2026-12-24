package studio.sim

import org.junit.Test
import studio.kernel.PinId
import studio.kernel.Rng
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class MovesTest {
    @Test
    fun proofExcludesTriedPinsAndAlwaysIncludesDismiss() {
        val a = PinId("a")
        val b = PinId("b")
        val moves = Moves<String>(Rng(ONE_LONG))
        moves.proof(
            listOf(a, b, a),
            setOf(a),
            "dismiss",
            mapOf(b to EvidenceMatch(OptionKey(ONE, TWO), true)),
        ) { it.value }
        assertEquals(listOf("b", "dismiss"), moves.valid().map { it.input })
        assertEquals(true, moves.valid().first().right)
    }

    @Test
    fun everyGeneratedValueBelongsToItsDeclaredDomainAcrossSeeds() {
        val key = OptionKey(ONE, TWO)
        val target = Move("hit", MoveKind.TARGET, key, true)
        repeat(DRAWS) { seed ->
            val moves = Moves<String>(Rng(seed.toLong()))
            moves.send("send")
            moves.offer("claim", "decline")
            moves.option(key, tried = true, right = false, "tried")
            moves.option(key, tried = false, right = true, "choose")
            moves.targets(listOf(target), "miss")
            moves.fill(listOf("a", "b"), listOf("a", "b", "?"), "?") { it.joinToString("") }
            val inputs = moves.valid().map { it.input }
            assertEquals(
                listOf("send", "claim", "decline", "choose", "hit", "miss", "ab", "??"),
                inputs.take(FIXED_INPUT_COUNT),
            )
            assertTrue(inputs.drop(FIXED_INPUT_COUNT).all { it.matches(Regex("[ab?]{2}")) })
            assertEquals(inputs.distinct(), inputs)
            assertFailsWith<IllegalArgumentException> { moves.targets(listOf(target), "hit") }
        }
    }
}

private const val DRAWS = 200
private const val FIXED_INPUT_COUNT = 8
private const val ONE = 1
private const val TWO = 2
private const val ONE_LONG = 1L
