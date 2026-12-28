package studio.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.memory.LimitWatch
import studio.platform.memory.LimitWatch.Exit
import studio.platform.memory.LimitWatch.Interval
import studio.platform.memory.LimitWatch.Notice
import studio.platform.memory.LimitWatch.Scan
import studio.platform.memory.LimitWatch.Separation
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.platform.memory.PressureLevel

class LimitWatchTest {
    private val first = Exit(17L, 101L, memoryLimit = true)
    private val second = first.copy(key = 70L)

    @Test fun missingCompletionCannotClearHistoryOrPromoteAPrefix() {
        val saved = LimitWatch.History(17L, locked = false)
        for (records in listOf(emptyList(), listOf(first), listOf(first, second))) {
            assertNull(LimitWatch.readStartup(17, saved, 10, 20) { Scan(records) { null } })
        }
        val empty = LimitWatch.readStartup(17, saved, 10, 20) { request -> Scan(emptyList()) { request } }
        assertEquals(LimitWatch.Start(saved, null), empty)
    }

    @Test fun interruptedTailNeverAsksForCompletionAndRetryCanLockOnce() {
        var completions = 0
        val broken = sequence {
            yield(first)
            yield(second)
            error("incomplete classification")
        }
        assertThrows(IllegalStateException::class.java) {
            LimitWatch.readStartup(17, null, 10, 20) { request ->
                Scan(broken.asIterable()) {
                    completions++
                    request
                }
            }
        }
        assertEquals(0, completions)
        val retry = LimitWatch.readStartup(17, null, 10, 20) { request -> Scan(listOf(first, second)) { request } }
        assertEquals(Notice.LIGHTER_THIS_VERSION, retry?.notice)
        val replay = LimitWatch.readStartup(17, retry?.history, 10, 20) { request ->
            Scan(listOf(second, first)) { request }
        }
        assertEquals(LimitWatch.Start(LimitWatch.History(17, true), null), replay)
    }

    @Test fun equalBoundsCannotReuseAnEarlierCompletion() {
        lateinit var prior: Interval
        val start = LimitWatch.readStartup(17, null, 10, 20) { request ->
            prior = request
            Scan(listOf(first)) { request }
        }
        assertEquals(Notice.LIGHTER_THIS_START, start?.notice)
        val stale = LimitWatch.readStartup(17, start?.history, 10, 20) { Scan(listOf(first, second)) { prior } }
        assertNull(stale)
    }

    @Test fun lossOfSourceAuthorityDuringTheTailHoldsTheWholeRead() {
        val saved = LimitWatch.History(17L, locked = false)
        val start = LimitWatch.readStartup(17, saved, 10, 20) { request ->
            var current: Interval? = request
            val exits = sequence {
                yield(first)
                yield(second)
                current = null
            }
            Scan(exits.asIterable()) { current }
        }
        assertNull(start)
    }

    @Test fun completeStartupIsNotCutToAComparisonDay() {
        val through = 3L * 86_400_000
        val start = LimitWatch.readStartup(17, null, 10, through) { request ->
            assertEquals(10L, request.afterExclusiveMillis)
            assertEquals(through, request.throughInclusiveMillis)
            val records = listOf(first.copy(memoryLimit = false), second.copy(versionCode = null), first)
            Scan(records) { request }
        }
        assertEquals(Notice.LIGHTER_THIS_START, start?.notice)
        // Neither time bounds nor a different label prove separation across startup reads.
        val later = LimitWatch.readStartup(17, start?.history, through, through + 1) { request ->
            Scan(listOf(second)) { request }
        }
        assertEquals(LimitWatch.Start(LimitWatch.History(17, false), null), later)
    }

    @Test fun reversedBoundsNeverOpenTheSource() {
        assertThrows(IllegalArgumentException::class.java) {
            LimitWatch.readStartup(17, null, 20, 10) { error("unexpected read") }
        }
    }

    @Test fun provenLaterSingletonLocksOnceEvenIfTheBatchLabelRepeats() {
        val initial = LimitWatch.readStartup(17, null, 0, 100) { request -> Scan(listOf(first)) { request } }
        val saved = requireNotNull(initial?.history)
        val locked = LimitWatch.readStartup(17, saved, 100, 86_400_100) { request ->
            assertTrue(request.saved === saved)
            Scan(listOf(first), Separation(request, 10, 11, 12, 86_400_000)) { request }
        }
        assertEquals(Notice.LIGHTER_THIS_VERSION, locked?.notice)
        val clean = LimitWatch.readStartup(17, locked?.history, 86_400_100, 86_400_101) { request ->
            Scan(emptyList()) { request }
        }
        assertEquals(LimitWatch.Start(LimitWatch.History(17, true), null), clean)
        assertTrue(requireNotNull(clean).forceLighter)
    }

    @Test fun overlapResetAndUnsupportedComparisonsNeverAddASingleton() {
        val saved = LimitWatch.History(17, false)
        val cases = listOf<(Interval) -> Separation?>(
            { null },
            { Separation(it, 10, 10, 11, 1) },
            { Separation(it, 10, 11, 13, 1) },
            { Separation(it, 10, 11, 11, 86_400_001) },
            { Separation(it, 10, 11, 11, -1) },
            { Separation(it, 10, 12, 11, 1) },
        )
        for (proof in cases) {
            val held = LimitWatch.readStartup(17, saved, 100, 101) { request ->
                Scan(listOf(second), proof(request)) { request }
            }
            assertEquals(LimitWatch.Start(saved, null), held)
        }
    }

    @Test fun staleSeparationIsRejectedEvenWithFreshCompletionAndEqualHistory() {
        val saved = LimitWatch.History(17, false)
        lateinit var stale: Separation
        assertNull(LimitWatch.readStartup(17, saved, 10, 20) { request ->
            stale = Separation(request, 10, 11, 11, 10)
            Scan(listOf(first), stale) { null }
        })
        assertNull(LimitWatch.readStartup(17, saved.copy(), 10, 20) { request ->
            Scan(listOf(second), stale) { request }
        })
    }

    @Test fun unrelatedAndOldExitsCannotTriggerLighterMode() {
        val records = listOf(first.copy(memoryLimit = false), second.copy(versionCode = 16L))
        val start = LimitWatch.onStart(17L, null, records)
        assertFalse(start.forceLighter)
        assertNull(start.history)
        assertNull(start.notice)
    }

    @Test fun firstExitAppliesOnceEvenWhenHistoryIsReplayed() {
        val records = listOf(first, first.copy())
        val next = LimitWatch.onStart(17L, null, records)
        assertTrue(next.forceLighter)
        assertEquals(Notice.LIGHTER_THIS_START, next.notice)
        val replay = LimitWatch.onStart(17L, next.history?.copy(), records)
        assertFalse(replay.forceLighter)
        assertNull(replay.notice)
        assertEquals(next.history, replay.history)
    }

    @Test fun distinctSecondExitLocksAfterCleanStartsAndLogsTheChangeOnlyOnce() {
        val next = LimitWatch.onStart(17L, null, listOf(first))
        val clean = LimitWatch.onStart(17L, next.history, emptyList())
        assertFalse(clean.forceLighter)
        val locked = LimitWatch.onStart(17L, clean.history, listOf(second, first))
        assertTrue(locked.forceLighter)
        assertEquals(Notice.LIGHTER_THIS_VERSION, locked.notice)
        for (batch in listOf(emptyList(), listOf(first, second), listOf(first.copy(key = 200L)))) {
            val later = LimitWatch.onStart(17L, locked.history?.copy(), batch)
            assertTrue(later.forceLighter)
            assertNull(later.notice)
        }
    }

    @Test fun duplicateAndShuffledBatchesYieldOneVersionNotice() {
        for (batch in listOf(listOf(first, first, second), listOf(second, first, second))) {
            val start = LimitWatch.onStart(17L, null, batch)
            assertEquals(Notice.LIGHTER_THIS_VERSION, start.notice)
            val replay = LimitWatch.onStart(17L, start.history, batch.reversed())
            assertTrue(replay.forceLighter)
            assertNull(replay.notice)
        }
    }

    @Test fun upgradeResetsTheLockAndRejectsPriorVersionHistory() {
        val records = listOf(first, second)
        val locked = LimitWatch.onStart(17L, null, records)
        val updated = LimitWatch.onStart(18L, locked.history, records)
        assertFalse(updated.forceLighter)
        assertNull(updated.history)
        assertNull(updated.notice)
        val fresh = LimitWatch.onStart(18L, locked.history, records + first.copy(versionCode = 18L))
        assertEquals(Notice.LIGHTER_THIS_START, fresh.notice)
    }

    private class Pictures(var size: Long, var pinned: Long = 0L) : Pool {
        override val name = PoolKind.DECODED_PICTURES.id
        override fun bytes() = size
        override fun trim(toBytes: Long) {
            size = maxOf(toBytes, pinned)
        }
    }

    @Test fun pressurePreservesTheHardCrossingAndForwardsOneAction() {
        for ((level, quarters) in PressureLevel.entries.zip(listOf(3, 2, 0))) {
            val budget = MemoryBudget(DeviceTier.Lite)
            budget.register(Pictures(budget.hardBytes + 1))
            val reading = LimitWatch.check(budget, level)
            assertEquals(budget.shareBytes(PoolKind.DECODED_PICTURES) / 4 * quarters, reading.poolBytes)
            assertEquals(budget.hardBytes + 1, reading.peakBytes)
            assertEquals(0L, reading.overHardByBytes)
            assertTrue(reading.action.requestStills && reading.action.dropBackdrops)
            val next = LimitWatch.check(budget)
            assertFalse(next.action.requestStills || next.action.dropBackdrops)
        }
    }

    @Test fun pinnedExcessStaysVisibleAcrossChecksUntilTheOwnerReleasesIt() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val bytes = budget.hardBytes + 9
            val pool = Pictures(bytes, pinned = bytes)
            budget.register(pool)
            val reading = LimitWatch.check(budget, PressureLevel.CRITICAL)
            assertEquals(budget.softBytes, reading.softBytes)
            assertEquals(budget.hardBytes, reading.hardBytes)
            assertEquals(bytes, reading.poolBytes)
            assertEquals(9L, reading.overHardByBytes)
            assertTrue(reading.action.requestStills && reading.action.dropBackdrops)
            assertEquals(9L, LimitWatch.check(budget).overHardByBytes)
            assertEquals(bytes, pool.size)
            pool.pinned = 0L
            val released = LimitWatch.check(budget)
            assertEquals(0L, released.overHardByBytes)
            assertTrue(released.poolBytes <= released.softBytes)
            assertEquals(bytes, reading.poolBytes)
        }
    }
}
