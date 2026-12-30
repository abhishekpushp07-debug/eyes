package studio.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.memory.LimitWatch
import studio.platform.memory.LimitWatch.Checkpoint
import studio.platform.memory.LimitWatch.Exit
import studio.platform.memory.LimitWatch.History
import studio.platform.memory.LimitWatch.Interval
import studio.platform.memory.LimitWatch.Notice
import studio.platform.memory.LimitWatch.SameDay
import studio.platform.memory.LimitWatch.Scan
import studio.platform.memory.LimitWatch.Separation
import studio.platform.memory.LimitWatch.Start
import studio.platform.memory.LimitWatch.Unsupported
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.platform.memory.PressureLevel

class LimitWatchTest {
    private val first = Exit(17L, 101L, memoryLimit = true)
    private val second = first.copy(key = 70L)

    @Test fun distinctSameDaySingletonLocksWhileCoveredReplayAndDayOnlyEvidenceDoNot() {
        val one = LimitWatch.readStartup(17, null, 0, 100) { request ->
            Scan(listOf(first)) { request }
        } as Start
        assertEquals(Start(History(17, false), Notice.LIGHTER_THIS_START), one)
        val later = LimitWatch.readStartup(17, one.history, 100, 200) { request ->
            // The local label is deliberately reused. Only the authoritative order is new.
            Scan(listOf(first), SameDay(request, 101, 101, 100)) { request }
        } as Start
        assertEquals(Start(History(17, true), Notice.LIGHTER_THIS_VERSION), later)
        assertTrue(later.forceLighter)
        val replay = LimitWatch.readStartup(17, one.history, 100, 200) { request ->
            Scan(listOf(second), SameDay(request, 100, 100, 100)) { request }
        } as Start
        assertEquals(Start(one.history, null), replay)
        assertFalse(replay.forceLighter)
        for (next in listOf(second, first)) {
            val result = LimitWatch.readStartup(17, one.history, 100, 200) { request ->
                Scan(listOf(next), Separation(request, 0, 0, 0, 100)) { request }
            }
            assertEquals(Unsupported, result)
        }
    }

    @Test fun staleOrUnsupportedLocalOrderCannotCommit() {
        val saved = Checkpoint(History(17, false), 100)
        val stale = Interval(saved.history, 100, 200)
        assertNull(LimitWatch.applyStartup(17, saved, 200, { _, _, _ -> error("stale") }) { request ->
            Scan(listOf(second), SameDay(stale, 101, 101, 1)) { request }
        })
        assertNull(LimitWatch.applyStartup(17, saved, 200, { _, _, _ -> error("incomplete") }) { request ->
            Scan(listOf(second), SameDay(request, 101, 101, 1)) { null }
        })
        val cases = listOf<(Interval) -> SameDay?>(
            { null },
            { SameDay(it, 100, 101, 1) },
            { SameDay(it, 102, 101, 1) },
            { SameDay(it, -1, 100, 1) },
            { SameDay(it, 101, 101, -1) },
            { SameDay(it, 101, 101, 86_400_001) },
            { SameDay(it, 86_400_000, 86_400_000, 1) },
            { SameDay(it, 101, 86_400_002, 1) },
        )
        for (proof in cases) {
            val held = LimitWatch.applyStartup(17, saved, 86_400_001, { _, _, _ -> error("unsupported") }) {
                Scan(listOf(second), proof(it)) { it }
            }
            assertEquals(Unsupported, held)
        }
    }

    @Test fun interruptedCommitAndPendingNoticeRecoveryLockAndLogOnce() {
        val initial = Checkpoint(History(17, false), 100)
        var state = initial
        val log = mutableListOf<Notice>()
        var reads = 0
        fun source(request: Interval): Scan {
            reads++
            assertEquals(100L, request.afterExclusiveMillis)
            assertEquals(200L, request.throughInclusiveMillis)
            return Scan(listOf(second), SameDay(request, 101, 101, 1)) { request }
        }
        fun replace(expected: Checkpoint, next: Checkpoint, entry: Notice?): Boolean {
            if (expected !== state) return false
            if (entry != null) log += entry
            state = next
            return true
        }
        assertNull(LimitWatch.applyStartup(17, state, 200, { _, _, _ -> false }, ::source))
        assertTrue(state === initial && log.isEmpty())
        // Lose the acknowledgment after a successful save but before consuming the notice.
        assertThrows(IllegalStateException::class.java) {
            LimitWatch.applyStartup(17, state, 200, { before, next, entry ->
                check(replace(before, next, entry))
                error("interrupted")
            }, ::source)
        }
        val pending = state
        assertEquals(History(17, true), state.history)
        assertEquals(200L, state.throughMillis)
        assertEquals(Notice.LIGHTER_THIS_VERSION, state.pending)
        assertNull(LimitWatch.applyStartup(17, state, 200, { _, _, _ -> false }, ::source))
        assertTrue(state === pending && log.isEmpty())
        val recovered = LimitWatch.applyStartup(17, state, 200, ::replace, ::source)
        assertEquals(Start(History(17, true), Notice.LIGHTER_THIS_VERSION), recovered)
        assertNull(state.pending)
        assertNull(LimitWatch.applyStartup(17, pending, 200, ::replace, ::source))
        assertEquals(2, reads)
        val clean = LimitWatch.applyStartup(17, state, 300, ::replace) { request ->
            assertEquals(200L, request.afterExclusiveMillis)
            Scan(emptyList()) { request }
        } as Start
        assertTrue(clean.forceLighter)
        assertNull(clean.notice)
        assertEquals(300L, state.throughMillis)
        assertNull(LimitWatch.applyStartup(17, state, 400, ::replace) { Scan(emptyList()) { null } })
        assertTrue(state.forceLighter(17))
        assertFalse(state.forceLighter(18))
        assertEquals(300L, state.throughMillis)
        assertEquals(listOf(Notice.LIGHTER_THIS_VERSION), log)
    }

    @Test fun interruptedFirstNoticeSurvivesALaterBoundButDoesNotApplyToAnotherVersion() {
        for (version in listOf(17L, 18L)) {
            var state = Checkpoint(null, 0)
            val log = mutableListOf<Notice>()
            fun replace(expected: Checkpoint, next: Checkpoint, entry: Notice?): Boolean {
                check(state === expected)
                if (entry != null) log += entry
                state = next
                return true
            }
            assertNull(LimitWatch.applyStartup(17, state, 10, { before, next, entry ->
                entry == null && replace(before, next, null)
            }) { request -> Scan(listOf(first)) { request } })
            assertTrue(state.forceLighter(17))
            assertFalse(state.forceLighter(18))
            assertTrue(log.isEmpty())
            val retry = LimitWatch.applyStartup(version, state, 11, ::replace) { request ->
                assertEquals(10L, request.afterExclusiveMillis)
                Scan(emptyList()) { request }
            } as Start
            assertEquals(version == 17L, retry.forceLighter)
            assertEquals(listOf(Notice.LIGHTER_THIS_START), log)
            assertNull(state.pending)
            assertEquals(11L, state.throughMillis)
            val later = LimitWatch.applyStartup(version, state, 12, ::replace) { request ->
                Scan(emptyList()) { request }
            } as Start
            assertFalse(later.forceLighter)
            assertEquals(1, log.size)
        }
    }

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
        assertEquals(Notice.LIGHTER_THIS_VERSION, (retry as Start).notice)
        val replay = LimitWatch.readStartup(17, retry.history, 10, 20) { request ->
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
        assertEquals(Notice.LIGHTER_THIS_START, (start as Start).notice)
        val stale = LimitWatch.readStartup(17, start.history, 10, 20) { Scan(listOf(first, second)) { prior } }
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
        assertEquals(Notice.LIGHTER_THIS_START, (start as Start).notice)
        // Neither time bounds nor a different label prove separation across startup reads.
        val later = LimitWatch.readStartup(17, start.history, through, through + 1) { request ->
            Scan(listOf(second)) { request }
        }
        assertEquals(Unsupported, later)
    }

    @Test fun reversedBoundsNeverOpenTheSource() {
        assertThrows(IllegalArgumentException::class.java) {
            LimitWatch.readStartup(17, null, 20, 10) { error("unexpected read") }
        }
    }

    @Test fun provenLaterSingletonLocksOnceEvenIfTheBatchLabelRepeats() {
        val initial = LimitWatch.readStartup(17, null, 0, 100) { request -> Scan(listOf(first)) { request } }
        val saved = requireNotNull((initial as Start).history)
        val locked = LimitWatch.readStartup(17, saved, 100, 86_400_100) { request ->
            assertTrue(request.saved === saved)
            Scan(listOf(first), Separation(request, 10, 11, 12, 86_400_000)) { request }
        }
        assertEquals(Notice.LIGHTER_THIS_VERSION, (locked as Start).notice)
        val clean = LimitWatch.readStartup(17, locked.history, 86_400_100, 86_400_101) { request ->
            Scan(emptyList()) { request }
        }
        assertEquals(LimitWatch.Start(LimitWatch.History(17, true), null), clean)
        assertTrue((clean as Start).forceLighter)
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
            assertEquals(Unsupported, held)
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
