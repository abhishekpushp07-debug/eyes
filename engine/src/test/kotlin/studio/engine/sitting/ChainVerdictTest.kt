package studio.engine.sitting

import studio.engine.sitting.SittingReader.ChainVerdict
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ChainVerdictTest {
    @Test
    fun twoDifferentVoicesCarryAClaimThatNeedsTwo() {
        assertEquals(ChainVerdict.Stands, ChainVerdict.of(listOf("nell", "register"), PAIR))
    }

    @Test
    fun twoWordsOfOnePersonAreOneVoiceAndTheReasonNamesBoth() {
        assertEquals(ChainVerdict.SameVoice(FIRST, THIRD), ChainVerdict.of(listOf("nell", "register", "nell"), PAIR))
    }

    @Test
    fun aRepeatedVoiceIsNamedBeforeAMissingProof() {
        assertEquals(ChainVerdict.SameVoice(FIRST, SECOND), ChainVerdict.of(listOf("nell", "nell"), PAIR.inc()))
    }

    @Test
    fun anEmptyTableMissesEveryProof() {
        assertEquals(ChainVerdict.TooFew(PAIR), ChainVerdict.of(emptyList(), PAIR))
        assertEquals(ChainVerdict.TooFew(ONE), ChainVerdict.of(listOf("nell"), PAIR))
    }

    private companion object {
        const val PAIR = 2
        const val ONE = 1
        const val FIRST = 0
        const val SECOND = 1
        const val THIRD = 2
    }
}
