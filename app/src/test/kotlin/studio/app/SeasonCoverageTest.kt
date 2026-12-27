package studio.app

import org.junit.Test
import studio.engine.world.AttemptState
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val FIRST = 0
private const val ONE = 1
private const val ANSWERED = 2
private const val UNSEEN = 3
private const val EPISODE = 4
private const val LAST = 5

internal class SeasonCoverageTest {
    private val first = SeasonAttempt(FIRST, AttemptState.RESOLVED, FIRST)
    private val last = first.copy(index = LAST)
    private val expired = first.copy(index = FIRST.inc(), state = AttemptState.EXPIRED, settled = null)
    private val omissions = (expired.index until LAST).toSet()
    private val records = listOf(last, expired, first)

    private fun coverage(
        attempts: List<SeasonAttempt> = records,
        skipped: Set<Int> = omissions,
    ) = seasonCoverage(EPISODE, FIRST..LAST, skipped, attempts)

    @Test
    fun outOfOrderRecordsSeparateUnseenFromRecordedUnsettled() {
        assertEquals(SeasonCoverage(EPISODE, ANSWERED, UNSEEN, ONE), coverage())
    }

    @Test
    fun swappingWhichInteractionResolvedFailsAtTheSameCount() {
        val swapped = listOf(last, first.copy(index = expired.index), expired.copy(index = first.index))
        assertFailsWith<IllegalStateException> { coverage(swapped) }
    }

    @Test
    fun settlementAloneDoesNotResolveAnExpiredAttempt() {
        val invalid = first.copy(state = AttemptState.EXPIRED)
        assertFailsWith<IllegalStateException> { coverage(listOf(last, expired, invalid)) }
    }

    @Test
    fun resolvedAttemptRequiresASettlement() {
        val invalid = first.copy(settled = null)
        assertFailsWith<IllegalStateException> { coverage(listOf(last, expired, invalid)) }
    }

    @Test
    fun duplicateUnsettledRecordCannotDisappearIntoASet() {
        assertFailsWith<IllegalStateException> { coverage(records + expired) }
    }

    @Test
    fun unsettledRecordMustBelongToTheEpisode() {
        val outside = expired.copy(index = LAST.inc())
        assertFailsWith<IllegalStateException> { coverage(listOf(last, outside, first)) }
    }

    @Test
    fun omittedIndexMustBelongToTheEpisode() {
        assertFailsWith<IllegalStateException> { coverage(skipped = omissions + LAST.inc()) }
    }
}
