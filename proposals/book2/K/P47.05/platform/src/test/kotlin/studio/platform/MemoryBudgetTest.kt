package studio.platform

import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.platform.memory.PressureLevel
import studio.platform.memory.ThumbnailPool

class MemoryBudgetTest {
    private val mib = 1024L * 1024
    private val targets = mutableListOf<Pair<String, Long>>()
    private val order = listOf(
        "search-index", "loaded-cues", "measured-text", "decoded-packs",
        "drawn-pages", "engine-resources", "decoded-pictures",
    )

    private inner class Fake(
        override val name: String,
        var size: Long,
        var visible: Long = 0L,
    ) : Pool {
        var failingTarget: Long? = null
        var readsBeforeFailure: Int? = null

        override fun bytes(): Long {
            readsBeforeFailure?.let {
                check(it > 0) { "Meter unavailable" }
                readsBeforeFailure = it - 1
            }
            return size
        }

        override fun trim(toBytes: Long) {
            assertTrue(toBytes in 0L until size)
            targets += name to toBytes
            check(toBytes != failingTarget) { "Trim unavailable" }
            size = maxOf(visible, toBytes)
        }
    }

    @Test fun onlyRetainedBytesCanBeSharedAndOnlyTheLastOwnerRefundsThem() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val pool = Fake("engine-resources", budget.hardBytes - 16, budget.hardBytes - 16)
            budget.register(pool)
            val staged = checkNotNull(budget.tryReserve(pool, 16))
            assertNull(staged.share())
            assertTrue(staged.retain(12))
            val visible = checkNotNull(staged.share())
            val draw = checkNotNull(visible.share())
            assertFalse(visible.tryGrow(1))
            assertFalse(visible.retain(1))
            val worker = checkNotNull(budget.tryReserve(pool, 4))
            repeat(2) { visible.release() }
            assertNull(visible.share())
            budget.onPressure(PressureLevel.CRITICAL)
            assertEquals(budget.hardBytes, budget.check().remainingBytes)
            pool.readsBeforeFailure = 0
            staged.release()
            assertThrows(IllegalStateException::class.java) { draw.release() }
            assertNull(draw.share())
            assertEquals(12L, draw.bytes)
            pool.readsBeforeFailure = null
            assertFalse(worker.tryGrow(1))
            draw.release()
            assertTrue(worker.tryGrow(12))
            repeat(2) { draw.release() }
            assertFalse(worker.tryGrow(1))
            worker.release()
            assertEquals(pool.size, budget.check().remainingBytes)
            assertEquals(budget.hardBytes, budget.peakBytes)
        }
    }

    @Test fun failedCompletionAndCancellationCannotCreateVisibleHandles() {
        val budget = MemoryBudget(DeviceTier.Mid)
        val pool = Fake("engine-resources", 0)
        budget.register(pool)
        val pin = checkNotNull(budget.tryReserve(pool, 16))
        pool.readsBeforeFailure = 0
        assertThrows(IllegalStateException::class.java) { pin.retain(12) }
        assertNull(pin.share())
        pool.readsBeforeFailure = null
        pin.release()
        val next = checkNotNull(budget.tryReserve(pool, 12))
        next.cancel()
        assertNull(next.share())
        next.release()
        assertEquals(0L, budget.check().remainingBytes)
    }

    @Test fun tierSharesAndPressureOrderAreIndependentOfRegistrationOrder() {
        val limits = listOf(48L, 96L, 192L, 320L)
        val shares = listOf(1, 2, 4, 5, 6, 6, 8)
        for ((tier, limit) in DeviceTier.entries.zip(limits)) {
            for ((level, quarters) in PressureLevel.entries.zip(listOf(3, 2, 0))) {
                targets.clear()
                val budget = MemoryBudget(tier)
                assertEquals(limit * mib, budget.softBytes)
                assertEquals(limit * mib * 5 / 4, budget.hardBytes)
                assertEquals(budget.softBytes, PoolKind.entries.sumOf(budget::shareBytes))
                val pools = order.map { Fake(it, limit * mib, 17L) }
                pools.reversed().forEach(budget::register)
                budget.onPressure(level)
                val expected = shares.map { limit * mib * it * quarters / 128 }
                assertEquals(order.zip(expected), targets)
                assertEquals(expected.map { maxOf(it, 17L) }, pools.map { it.size })
                assertEquals(7 * limit * mib, budget.peakBytes)
            }
        }
    }

    @Test fun exactCeilingsDoNotTriggerTheHigherResponse() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pool = Fake("decoded-pictures", budget.softBytes)
        budget.register(pool)
        assertEquals(budget.softBytes, budget.check().remainingBytes)
        assertTrue(targets.isEmpty())
        for (size in listOf(budget.softBytes + 1, budget.hardBytes)) {
            pool.size = size
            val action = budget.check()
            assertEquals(12 * mib, action.remainingBytes)
            assertFalse(action.dropBackdrops)
            assertFalse(action.requestStills)
        }
    }

    @Test fun hardCrossingRequestsSafePointOnceAndRetainsPeak() {
        val budget = MemoryBudget(DeviceTier.Floor)
        val pool = Fake("engine-resources", budget.hardBytes + 1, 20 * mib)
        budget.register(pool)
        val action = budget.check()
        assertTrue(action.dropBackdrops)
        assertTrue(action.requestStills)
        assertEquals(20 * mib, pool.size)
        assertEquals(0L, action.overHardByBytes)
        assertFalse(budget.check().requestStills)
        assertEquals(budget.hardBytes + 1, budget.peakBytes)
    }

    @Test fun pressureCannotEraseAForegroundFallback() {
        val budget = MemoryBudget(DeviceTier.Mid)
        budget.register(Fake("drawn-pages", budget.hardBytes + 1))
        budget.onPressure(PressureLevel.CRITICAL)
        budget.onPressure(PressureLevel.LOW)
        val action = budget.check()
        assertEquals(0L, action.remainingBytes)
        assertTrue(action.requestStills && action.dropBackdrops)
        assertFalse(budget.check().requestStills)
    }

    @Test fun failedPressureSurvivesWeakerSignalsAndRechecksChargesBeforeGrowth() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pages = object : Pool {
            override val name = "drawn-pages"
            var size = budget.shareBytes(PoolKind.DRAWN_PAGES)
            var failing = true
            override fun bytes() = size
            override fun trim(toBytes: Long) {
                targets += name to toBytes
                if (failing) error("Busy pages")
                size = toBytes
            }
        }
        val pictures = Fake("decoded-pictures", 0L)
        budget.register(pages)
        budget.register(pictures)
        val pin = requireNotNull(budget.tryReserve(pages, 8L))
        val half = pages.size / 2
        assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.LOW) }
        assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.MODERATE) }
        assertThrows(IllegalStateException::class.java) { pin.tryGrow(1L) }
        assertEquals(8L, pin.bytes)
        assertTrue(pin.retain(3L))
        pages.failing = false
        assertTrue(budget.tryGrow(pictures, 1L) {
            assertEquals(half - 3L, pages.size)
            pictures.size++
        })
        assertEquals(listOf(half - 8, half - 8, half - 8, half - 3), targets.map { it.second })
        pin.release()
        pages.size = half + 1
        assertEquals(half + 2, budget.check().remainingBytes)
    }

    @Test fun checkRetriesPartialTrimEvenBelowSoftAndPreservesTheOriginalPeak() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val index = Fake("search-index", budget.hardBytes)
        val pictures = Fake("decoded-pictures", 1L)
        val cues = object : Pool {
            override val name = "loaded-cues"
            var size = 2L
            override fun bytes() = size
            override fun trim(toBytes: Long) {
                if (size-- == 2L) error("Partial trim")
                size = toBytes
            }
        }
        listOf(pictures, cues, index).forEach(budget::register)
        assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.CRITICAL) }
        assertEquals(0L, index.size)
        assertEquals(1L, cues.size)
        assertEquals(1L, pictures.size)
        val action = budget.check()
        assertEquals(0L, action.remainingBytes)
        assertTrue(action.requestStills && action.dropBackdrops)
        assertEquals(budget.hardBytes + 3L, budget.peakBytes)
        assertFalse(budget.check().requestStills)
    }

    @Test fun failedAggregateBlocksGrowthUntilRetryAndCountsOnlyOutstandingPins() {
        for (tier in DeviceTier.entries) {
            for (charge in listOf(3L, 6L)) {
                val budget = MemoryBudget(tier)
                val visible = budget.softBytes - 2L - charge
                val pictures = Fake("decoded-pictures", visible, visible)
                val cues = Fake("loaded-cues", 8L, 2L)
                budget.register(pictures)
                budget.register(cues)
                val pin = requireNotNull(budget.tryReserve(cues, charge))
                cues.failingTarget = 2L
                assertThrows(IllegalStateException::class.java) { budget.check() }
                pin.cancel()
                assertFalse(pin.retain(1L))
                assertThrows(IllegalStateException::class.java) {
                    budget.tryGrow(pictures, 1L) { throw AssertionError("Bypassed reclaim") }
                }
                assertEquals(charge, pin.bytes)
                pin.release()
                val next = requireNotNull(budget.tryReserve(pictures, 1L))
                assertTrue(next.tryGrow(1L))
                assertEquals(2L + charge, cues.size)
                assertEquals(visible, pictures.size)
                next.release()
                assertEquals(budget.softBytes, budget.check().remainingBytes)
            }
        }
    }

    @Test fun pressureFinishesInterruptedAggregateWithoutConsumingHardCrossing() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pictures = Fake("decoded-pictures", budget.hardBytes - 2L, budget.softBytes - 2L)
        val index = Fake("search-index", 3L)
        budget.register(pictures)
        budget.register(index)
        index.failingTarget = 2L
        assertThrows(IllegalStateException::class.java) { budget.check() }
        assertEquals(pictures.visible, pictures.size)
        assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.MODERATE) }
        index.failingTarget = null
        budget.onPressure(PressureLevel.LOW)
        assertEquals(2L, index.size)
        val action = budget.check()
        assertEquals(budget.softBytes, action.remainingBytes)
        assertTrue(action.requestStills && action.dropBackdrops)
        assertFalse(budget.check().requestStills)
        assertEquals(budget.hardBytes + 1L, budget.peakBytes)
    }

    @Test fun unreadableForegroundTotalStillNeedsCheckingAfterPressureAndPartialRefund() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val visible = budget.softBytes - 8L
            val pictures = Fake("decoded-pictures", visible, visible)
            val cues = Fake("loaded-cues", 8L)
            budget.register(pictures)
            budget.register(cues)
            val pin = requireNotNull(budget.tryReserve(cues, 9L))
            cues.readsBeforeFailure = 0
            assertThrows(IllegalStateException::class.java) { budget.check() }
            assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.LOW) }
            assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.MODERATE) }
            cues.readsBeforeFailure = null
            assertTrue(pin.retain(4L))
            cues.failingTarget = 4L
            assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.MODERATE) }
            assertEquals(4L, pin.bytes)
            cues.failingTarget = null
            val next = requireNotNull(budget.tryReserve(cues, 1L))
            assertEquals(4L, cues.size)
            assertEquals(visible, pictures.size)
            next.release()
            assertEquals(budget.softBytes, budget.check().remainingBytes)
            pin.release()
        }
    }

    @Test fun failedForegroundShareStillOwesReclaimButAbandonedGrowthDoesNot() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val visible = budget.softBytes - 2L
        val pictures = Fake("decoded-pictures", visible, visible)
        val index = Fake("search-index", 3L)
        budget.register(pictures)
        budget.register(index)
        pictures.failingTarget = budget.shareBytes(PoolKind.DECODED_PICTURES)
        assertThrows(IllegalStateException::class.java) { budget.check() }
        pictures.failingTarget = null
        val pin = requireNotNull(budget.tryReserve(pictures, 1L))
        assertEquals(2L, index.size)
        index.failingTarget = 0L
        assertThrows(IllegalStateException::class.java) { pin.tryGrow(budget.hardBytes) }
        assertTrue(pin.tryGrow(1L))
        assertEquals(2L, index.size)
        assertEquals(2L, pin.bytes)
        pin.release()
    }

    @Test fun pinnedOverflowBorrowsOtherSharesAcrossAllTiers() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val pinned = Fake("drawn-pages", budget.hardBytes, budget.hardBytes)
            val others = order.filterNot { it == pinned.name }.map { Fake(it, budget.softBytes) }
            (others + pinned).forEach(budget::register)
            val action = budget.check()
            assertEquals(budget.hardBytes, pinned.size + others.sumOf { it.size })
            assertEquals(budget.hardBytes, action.remainingBytes)
            assertEquals(0L, action.overHardByBytes)
            assertTrue(action.requestStills)
        }
    }

    @Test fun impossiblePinnedOverageIsReportedUntilSafeRelease() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pool = Fake("engine-resources", budget.hardBytes + 9, budget.hardBytes + 9)
        budget.register(pool)
        assertEquals(9L, budget.check().overHardByBytes)
        assertEquals(pool.visible, pool.size)
        pool.visible = 0L
        assertEquals(0L, budget.check().overHardByBytes)
        assertTrue(pool.size <= budget.hardBytes)
    }

    @Test fun aggregateOverflowCannotHideHardCrossing() {
        val budget = MemoryBudget(DeviceTier.Reference)
        budget.register(Fake("measured-text", Long.MAX_VALUE))
        budget.register(Fake("loaded-cues", Long.MAX_VALUE))
        assertTrue(budget.check().requestStills)
        assertEquals(Long.MAX_VALUE, budget.peakBytes)
        assertTrue(budget.check().remainingBytes <= budget.hardBytes)
    }

    @Test fun rejectsInvalidAccountingAndKeepsOriginalPool() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pool = Fake("decoded-packs", 4L)
        budget.register(pool)
        for (bad in listOf(Fake(pool.name, 3L), Fake("unknown", 0L), Fake("search-index", -1L))) {
            assertThrows(IllegalArgumentException::class.java) { budget.register(bad) }
        }
        assertEquals(4L, budget.check().remainingBytes)
        pool.size = -1L
        assertThrows(IllegalArgumentException::class.java) { budget.check() }
    }

    @Test fun registrationRecordsAHardCrossingEvenWhenTheCacheShrinksBeforeFirstCheck() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pictures = Fake("decoded-pictures", budget.hardBytes)
        budget.register(pictures)
        budget.register(Fake("drawn-pages", 1L))
        pictures.size = 0L
        val action = budget.check()
        assertEquals(budget.hardBytes + 1, budget.peakBytes)
        assertEquals(1L, action.remainingBytes)
        assertTrue(action.dropBackdrops && action.requestStills)
        assertFalse(budget.check().requestStills)
    }

    @Test fun visibleGrowthStopsAtTheLastByteAndResumesAfterRelease() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val pictures = Fake("decoded-pictures", budget.hardBytes - 8, budget.hardBytes - 8)
            val pages = Fake("drawn-pages", 0L)
            budget.register(pictures)
            budget.register(pages)
            assertTrue(budget.tryGrow(pages, 8L) {
                pages.size = 8L
                pages.visible = 8L
            })
            assertFalse(budget.tryGrow(pictures, 1L) { error("Spent a pinned byte") })
            for (level in PressureLevel.entries) {
                budget.onPressure(level)
                val action = budget.check()
                assertEquals(budget.hardBytes, action.remainingBytes)
                assertFalse(action.requestStills || action.dropBackdrops)
            }
            pages.visible = 7L
            assertTrue(budget.tryGrow(pictures, 1L) {
                assertEquals(7L, pages.size)
                pictures.size++
                pictures.visible++
            })
            assertEquals(budget.hardBytes, budget.check().remainingBytes)
            assertEquals(budget.hardBytes, budget.peakBytes)
        }
    }

    @Test fun reclaimUsesFixedOrderBeforeGrowthAndCountsOutstandingReservations() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pictures = Fake("decoded-pictures", budget.hardBytes - 10, budget.hardBytes - 10)
        val cues = Fake("loaded-cues", 5L, 2L)
        val index = Fake("search-index", 5L, 3L)
        listOf(pictures, cues, index).forEach(budget::register)
        assertTrue(budget.tryGrow(pictures, 4L) {
            assertEquals(listOf("search-index" to 1L, "loaded-cues" to 3L), targets)
            pictures.size += 4L
            pictures.visible += 4L
        })
        assertFalse(budget.tryGrow(cues, 2L) { error("Reservation counted twice as free") })
        assertTrue(budget.tryGrow(cues, 1L) { cues.size++ })
        assertEquals(budget.hardBytes, budget.peakBytes)
        assertTrue(budget.check().remainingBytes <= budget.hardBytes)
    }

    @Test fun refusesInvalidAndOversizedRequestsWithoutCallingGrowth() {
        val budget = MemoryBudget(DeviceTier.Mid)
        val pool = Fake("decoded-packs", 1L)
        budget.register(pool)
        assertThrows(IllegalArgumentException::class.java) {
            budget.tryGrow(Fake(pool.name, 0L), 1L) { error("Impostor admitted") }
        }
        assertThrows(IllegalArgumentException::class.java) {
            budget.tryGrow(pool, -1L) { error("Negative request admitted") }
        }
        assertFalse(budget.tryGrow(pool, Long.MAX_VALUE) { error("Overflow admitted") })
        assertTrue(targets.isEmpty())
        assertEquals(1L, budget.peakBytes)
    }

    @Test fun callbacksCannotReenterAndFailuresKeepBothPeakAndNextCheck() {
        val budget = MemoryBudget(DeviceTier.Floor)
        val pool = Fake("engine-resources", 0L)
        budget.register(pool)
        assertThrows(IllegalStateException::class.java) {
            budget.tryGrow(pool, 1L) { budget.tryGrow(pool, 1L) { throw AssertionError("Nested growth") } }
        }
        assertThrows(UnsupportedOperationException::class.java) {
            budget.tryGrow(pool, 1L) {
                pool.size = 1L
                throw UnsupportedOperationException()
            }
        }
        assertEquals(1L, budget.peakBytes)
        assertThrows(IllegalStateException::class.java) {
            budget.tryGrow(pool, 1L) { pool.size = budget.hardBytes + 1 }
        }
        assertEquals(budget.hardBytes + 1, budget.peakBytes)
        val action = budget.check()
        assertTrue(action.requestStills && action.dropBackdrops)
        assertEquals(0L, action.overHardByBytes)
    }

    @Test fun cancelledGrowthKeepsTheCauseAndBothChargesWhenSamplingAlsoFails() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val visible = budget.hardBytes - 12L
            val pages = Fake("drawn-pages", visible, visible)
            val pictures = Fake("decoded-pictures", 0L)
            budget.register(pages)
            budget.register(pictures)
            val pending = requireNotNull(budget.tryReserve(pictures, 4L))
            assertTrue(pending.tryGrow(5L))
            val cancelled = CancellationException()
            val failure = runCatching {
                budget.tryGrow(pictures, 3L) {
                    pictures.size = 3L
                    pictures.visible = 3L
                    pages.readsBeforeFailure = 0
                    throw cancelled
                }
            }.exceptionOrNull()
            assertSame(cancelled, failure)
            assertEquals("Meter unavailable", cancelled.suppressed.single().message)
            pending.cancel()
            assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.CRITICAL) }
            pages.readsBeforeFailure = null
            assertFalse(pending.tryGrow(1L))
            assertFalse(pending.retain(1L))
            assertNull(budget.tryReserve(pictures, 1L))
            assertEquals(9L, pending.bytes)
            assertEquals(budget.hardBytes, budget.check().remainingBytes)
            budget.sampleBeforeRefund()
            pictures.visible = 0L
            pictures.size = 0L
            assertNull(budget.tryReserve(pictures, 4L))
            val next = requireNotNull(budget.tryReserve(pictures, 3L))
            repeat(2) { pending.release() }
            assertEquals(visible + 3L, budget.check().remainingBytes)
            next.release()
            assertEquals(visible, budget.check().remainingBytes)
        }
    }

    @Test fun saturatedAggregateCannotHideARequiredReclaim() {
        val budget = MemoryBudget(DeviceTier.Reference)
        val index = Fake("search-index", Long.MAX_VALUE)
        val cues = Fake("loaded-cues", 9L, 9L)
        budget.register(index)
        budget.register(cues)
        assertTrue(budget.tryGrow(cues, budget.hardBytes - 9) {
            assertEquals(0L, index.size)
            cues.size = budget.hardBytes
            cues.visible = cues.size
        })
        assertEquals(Long.MAX_VALUE, budget.peakBytes)
        val action = budget.check()
        assertEquals(budget.hardBytes, action.remainingBytes)
        assertTrue(action.requestStills)
    }

    @Test fun delayedGrowthAndRetainedResultShareTheLastByteAcrossAllTiers() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val pictures = Fake("decoded-pictures", 0L)
            val visible = budget.hardBytes - 4_608L
            val pages = Fake("drawn-pages", visible, visible)
            budget.register(pictures)
            budget.register(pages)
            val first = requireNotNull(budget.tryReserve(pictures, 4_096L))
            val second = requireNotNull(budget.tryReserve(pictures, 512L))
            assertFalse(first.tryGrow(1L))
            assertEquals(4_096L, first.bytes)
            second.release()
            assertTrue(first.tryGrow(512L))
            assertFalse(budget.tryGrow(pages, 1L) { error("Reused pending allocation") })
            assertTrue(first.retain(4_096L))
            assertFalse(first.retain(1L))
            assertFalse(first.tryGrow(1L))
            assertNull(budget.tryReserve(pages, 513L))
            val peer = requireNotNull(budget.tryReserve(pages, 512L))
            for (level in PressureLevel.entries) {
                budget.onPressure(level)
                val action = budget.check()
                assertEquals(budget.hardBytes, action.remainingBytes)
                assertFalse(action.requestStills || action.dropBackdrops)
            }
            peer.release()
            first.release()
            assertEquals(visible, budget.check().remainingBytes)
            assertEquals(budget.hardBytes, budget.peakBytes)
        }
    }

    @Test fun failedSampleAfterChargingRollsBackOnlyTheUndeliveredReservation() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val pool = Fake("loaded-cues", 0L)
            val meter = Fake("drawn-pages", 0L)
            budget.register(pool)
            budget.register(meter)
            val pin = requireNotNull(budget.tryReserve(pool, 9L))
            meter.readsBeforeFailure = 1 // Preflight works, verification fails.
            assertThrows(IllegalStateException::class.java) { budget.tryReserve(pool, 7L) }
            meter.readsBeforeFailure = 1
            assertThrows(IllegalStateException::class.java) { pin.tryGrow(6L) }
            meter.readsBeforeFailure = null
            assertEquals(9L, pin.bytes)
            assertEquals(9L, budget.check().remainingBytes)
            assertTrue(pin.tryGrow(budget.hardBytes - 9L))
            assertNull(budget.tryReserve(pool, 1L))
            pin.release()
            assertEquals(0L, budget.check().remainingBytes)
        }
    }

    @Test fun interruptedRetainRejectsASmallerDuplicateAndPreservesTheVisiblePeak() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val pictures = Fake("decoded-pictures", 0L)
            val meter = Fake("drawn-pages", 0L)
            budget.register(pictures)
            budget.register(meter)
            val pin = requireNotNull(budget.tryReserve(pictures, 9L))
            pictures.size = budget.hardBytes - 8L
            pictures.visible = pictures.size
            meter.readsBeforeFailure = 0
            assertThrows(IllegalStateException::class.java) { pin.retain(5L) }
            meter.readsBeforeFailure = null
            assertFalse(pin.retain(1L))
            assertEquals(9L, pin.bytes)
            budget.onPressure(PressureLevel.CRITICAL)
            assertNull(budget.tryReserve(pictures, 1L))
            pin.cancel()
            pin.release()
            val action = budget.check()
            assertEquals(pictures.visible, action.remainingBytes)
            assertEquals(budget.hardBytes + 1L, budget.peakBytes)
            assertTrue(action.dropBackdrops && action.requestStills)
            assertFalse(budget.check().requestStills)
        }
    }

    @Test fun interruptedRetainStopsGrowthThroughCancellationAndTerminalRetry() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val cues = Fake("loaded-cues", 0L)
        budget.register(cues)
        val pin = requireNotNull(budget.tryReserve(cues, 9L))
        cues.readsBeforeFailure = 0
        assertThrows(IllegalStateException::class.java) { pin.retain(9L) }
        cues.readsBeforeFailure = null
        assertFalse(pin.tryGrow(1L))
        assertFalse(pin.retain(9L))
        pin.cancel()
        cues.readsBeforeFailure = 0
        assertThrows(IllegalStateException::class.java) { pin.release() }
        cues.readsBeforeFailure = null
        assertEquals(9L, budget.check().remainingBytes)
        assertFalse(pin.retain(1L))
        pin.release()
        val retry = requireNotNull(budget.tryReserve(cues, budget.hardBytes))
        pin.release()
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        retry.release()
        assertEquals(0L, budget.check().remainingBytes)
    }

    @Test fun interruptedTerminalReleaseRejectsGrowthAndDeliveryUntilTheRefundSucceeds() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pool = Fake("measured-text", 0L)
        budget.register(pool)
        val pin = requireNotNull(budget.tryReserve(pool, 9L))
        pool.readsBeforeFailure = 0
        repeat(2) { assertThrows(IllegalStateException::class.java) { pin.release() } }
        pool.readsBeforeFailure = null
        assertFalse(pin.tryGrow(1L))
        assertFalse(pin.retain(4L))
        pool.size = budget.hardBytes - 8L
        pool.visible = pool.size
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(9L, pin.bytes)
        assertNull(budget.tryReserve(pool, 1L))
        repeat(2) { pin.release() }
        val action = budget.check()
        assertTrue(action.requestStills && action.dropBackdrops)
        assertEquals(pool.visible, action.remainingBytes)
        assertFalse(budget.check().requestStills)
    }

    @Test fun failedWorkerAndSlotRefundsSurviveCloseAndPendingCriticalTrim() {
        for (tier in DeviceTier.entries) {
            for (workerFirst in listOf(true, false)) {
                val budget = MemoryBudget(tier)
                val baseline = budget.hardBytes - 36L
                val engine = Fake("engine-resources", baseline, baseline)
                val index = Fake("search-index", 1L)
                budget.register(engine)
                budget.register(index)
                val slot = requireNotNull(budget.tryReserve(engine, 32L))
                assertTrue(slot.retain(32L))
                val worker = requireNotNull(budget.tryReserve(engine, 3L))
                worker.cancel()
                engine.readsBeforeFailure = 0
                val first = if (workerFirst) worker else slot
                val last = if (workerFirst) slot else worker
                assertThrows(IllegalStateException::class.java) { first.release() }
                assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.CRITICAL) }
                assertThrows(IllegalStateException::class.java) { last.release() }
                assertEquals(32L, slot.bytes)
                assertEquals(3L, worker.bytes)
                assertEquals(1L, index.size)

                engine.readsBeforeFailure = null
                slot.release()
                budget.onPressure(PressureLevel.MODERATE)
                assertEquals(0L, index.size)
                assertNull(budget.tryReserve(engine, 34L))
                val next = requireNotNull(budget.tryReserve(engine, 33L))
                worker.release()
                assertTrue(next.tryGrow(3L))
                slot.release()
                worker.release()
                assertNull(budget.tryReserve(engine, 1L))
                next.release()
                val action = budget.check()
                assertEquals(baseline, action.remainingBytes)
                assertFalse(action.requestStills || action.dropBackdrops)
                assertEquals(budget.hardBytes, budget.peakBytes)
            }
        }
    }

    @Test fun cancelWaitsForTerminalCleanupAndOldCallbacksCannotReleaseARetry() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pool = Fake("engine-resources", 0L)
        budget.register(pool)
        val pin = requireNotNull(budget.tryReserve(pool, budget.hardBytes))
        val callbacks = ArrayDeque<() -> Unit>()
        callbacks.add { assertFalse(pin.retain(1L)) }
        callbacks.add { pin.release() }
        pin.cancel()
        callbacks.removeFirst().invoke()
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        assertNull(budget.tryReserve(pool, 1L))
        callbacks.removeFirst().invoke()
        val retry = requireNotNull(budget.tryReserve(pool, budget.hardBytes))
        pin.release()
        pin.cancel()
        assertFalse(pin.retain(1L))
        assertFalse(pin.tryGrow(1L))
        assertEquals(0L, pin.bytes)
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        retry.release()
        assertEquals(0L, budget.check().remainingBytes)
    }

    @Test fun pinnedShortfallPersistsThroughCancelAndClearsOnlyAsBytesLeave() {
        val budget = MemoryBudget(DeviceTier.Floor)
        val pool = Fake("decoded-packs", 0L)
        budget.register(pool)
        val first = requireNotNull(budget.tryReserve(pool, 9L))
        val second = requireNotNull(budget.tryReserve(pool, 8L))
        val pages = Fake("drawn-pages", budget.hardBytes, budget.hardBytes)
        budget.register(pages)
        first.cancel()
        for (level in PressureLevel.entries) {
            budget.onPressure(level)
            val action = budget.check()
            assertEquals(17L, action.overHardByBytes)
            assertTrue(action.requestStills && action.dropBackdrops)
            assertFalse(second.tryGrow(1L))
            assertNull(budget.tryReserve(pool, 1L))
        }
        first.release()
        assertEquals(8L, budget.check().overHardByBytes)
        assertTrue(second.retain(3L))
        assertEquals(3L, budget.check().overHardByBytes)
        second.release()
        assertEquals(0L, budget.check().overHardByBytes)
        assertFalse(budget.check().requestStills)
        assertEquals(budget.hardBytes, pages.size)
        assertEquals(budget.hardBytes + 17L, budget.peakBytes)
    }

    @Test fun releaseSamplesAnInterveningOverageAndSaturatedPoolBeforeRefunding() {
        val budget = MemoryBudget(DeviceTier.Mid)
        val pool = Fake("measured-text", 0L)
        budget.register(pool)
        val pin = requireNotNull(budget.tryReserve(pool, 11L))
        pool.size = budget.hardBytes - 10L
        pin.release()
        pool.size = 0L
        assertTrue(budget.check().requestStills)
        assertEquals(budget.hardBytes + 1L, budget.peakBytes)
        val next = requireNotNull(budget.tryReserve(pool, 17L))
        pool.size = Long.MAX_VALUE
        assertTrue(next.retain(8L))
        assertEquals(Long.MAX_VALUE, budget.peakBytes)
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(8L, budget.check().remainingBytes)
        next.release()
    }

    @Test fun pressureAndAdmissionDeductReservationsFromTheRegisteredShare() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val share = budget.shareBytes(PoolKind.DECODED_PICTURES)
        val pool = Fake("decoded-pictures", share)
        budget.register(pool)
        val pin = requireNotNull(budget.tryReserve(pool, 17L))
        budget.onPressure(PressureLevel.LOW)
        assertEquals(share / 2 - 17L, pool.size)
        val peer = requireNotNull(budget.tryReserve(pool, budget.hardBytes - share / 2 + 1L))
        assertEquals(share / 2 - 18L, pool.size)
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(0L, pool.size)
        assertEquals(peer.bytes + pin.bytes, budget.check().remainingBytes)
        peer.release()
        pin.release()
    }

    @Test fun retiringAnIdleStripRecordsTheLastByteBeforeRefundWithoutConsumingFallback() {
        for (tier in DeviceTier.entries) {
            for (excess in listOf(1L, 0L)) {
                val budget = MemoryBudget(tier)
                val pictures = Fake("decoded-pictures", 0L)
                val strips = ThumbnailPool(budget, pictures)
                budget.register(strips)
                val strip = requireNotNull(strips.reserve(2L))
                pictures.size = budget.hardBytes - 2L + excess
                pictures.visible = pictures.size
                strip.retire {}
                assertEquals(budget.hardBytes + excess, budget.peakBytes)
                assertEquals(0L, strips.reservedBytes)
                assertTrue(targets.isEmpty())
                val action = budget.check()
                assertEquals(pictures.visible, action.remainingBytes)
                assertEquals(0L, action.overHardByBytes)
                assertEquals(excess > 0, action.requestStills)
                assertEquals(excess > 0, action.dropBackdrops)
                assertFalse(budget.check().requestStills)
                targets.clear()
            }
        }
    }

    @Test fun samplingInsideTrimUsesThePreTrimTotalAndResetsEvenWhenTheCallbackFails() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pool = object : Pool {
            override val name = "decoded-pictures"
            var size = 0L
            var inTrim = false
            var failed = false

            override fun bytes(): Long {
                assertFalse(inTrim)
                return size
            }

            override fun trim(toBytes: Long) {
                inTrim = true
                try {
                    budget.sampleBeforeRefund()
                    assertThrows(IllegalStateException::class.java) { budget.check() }
                    if (!failed) {
                        failed = true
                        throw UnsupportedOperationException()
                    }
                    size = toBytes
                } finally {
                    inTrim = false
                }
            }
        }
        budget.register(pool)
        pool.size = 1L
        assertThrows(UnsupportedOperationException::class.java) { budget.onPressure(PressureLevel.CRITICAL) }
        pool.size = budget.hardBytes + 1L
        budget.sampleBeforeRefund()
        assertEquals(pool.size, budget.peakBytes)
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(0L, pool.size)
        assertTrue(budget.check().requestStills)
        assertFalse(budget.check().requestStills)
        assertTrue(budget.tryGrow(pool, 1L) {
            assertThrows(IllegalStateException::class.java) { budget.sampleBeforeRefund() }
        })
    }

    @Test fun anInvalidSampleKeepsTheStripChargedUntilRetryWithoutRepeatingInvalidation() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val pictures = Fake("decoded-pictures", 0L)
        val strips = ThumbnailPool(budget, pictures)
        budget.register(strips)
        val strip = requireNotNull(strips.reserve(17L))
        pictures.size = -1L
        assertThrows(IllegalArgumentException::class.java) { strip.retire {} }
        assertEquals(17L, strips.reservedBytes)
        pictures.size = Long.MAX_VALUE
        repeat(2) { strip.retire { error("Already invalidated") } }
        assertEquals(0L, strips.reservedBytes)
        assertEquals(Long.MAX_VALUE, budget.peakBytes)
        pictures.size = 0L
        assertTrue(budget.check().requestStills)
    }

    @Test fun stripRefusesOwnersThatOmitOrDuplicateItsChargeWithoutLeakingBytes() {
        for (copies in listOf(0, 2)) {
            val budget = MemoryBudget(DeviceTier.Lite)
            val pictures = Fake("decoded-pictures", 0L)
            val strips = ThumbnailPool(budget, pictures)
            val owner = object : Pool {
                override val name = pictures.name
                override fun bytes() = strips.bytes() * copies
                override fun trim(toBytes: Long) = Unit
            }
            budget.register(owner)
            val pin = requireNotNull(budget.tryReserve(owner, 7L))
            assertThrows(IllegalArgumentException::class.java) { strips.reserve(3L, owner) }
            assertThrows(IllegalArgumentException::class.java) { strips.reserve(3L, pictures) }
            assertEquals(0L, strips.reservedBytes)
            assertEquals(7L, budget.check().remainingBytes)
            assertEquals(7L, budget.peakBytes)
            pin.release()
        }
    }

    @Test fun failedAggregateAfterStripValidationLeavesNoUnreachableAllowance() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val visible = budget.hardBytes - 9L
        val strips = ThumbnailPool(budget, Fake("decoded-pictures", visible, visible))
        val meter = Fake("loaded-cues", 0L)
        budget.register(strips)
        budget.register(meter)
        val first = requireNotNull(strips.reserve(4L))
        meter.readsBeforeFailure = 1
        assertThrows(IllegalStateException::class.java) { strips.reserve(5L) }
        meter.readsBeforeFailure = null
        assertEquals(4L, strips.reservedBytes)
        val retry = requireNotNull(strips.reserve(5L))
        assertNull(strips.reserve(1L))
        first.retire {}
        retry.retire {}
        assertEquals(visible, budget.check().remainingBytes)
    }

    @Test fun invalidOrNestedReservationChangesLeaveExistingHoldsIntact() {
        val budget = MemoryBudget(DeviceTier.Reference)
        val pool = Fake("loaded-cues", 0L)
        budget.register(pool)
        assertThrows(IllegalArgumentException::class.java) { budget.tryReserve(Fake(pool.name, 0L), 1L) }
        assertThrows(IllegalArgumentException::class.java) { budget.tryReserve(pool, 0L) }
        assertNull(budget.tryReserve(pool, Long.MAX_VALUE))
        val pin = requireNotNull(budget.tryReserve(pool, 5L))
        assertThrows(IllegalArgumentException::class.java) { pin.tryGrow(-1L) }
        assertThrows(IllegalArgumentException::class.java) { pin.retain(6L) }
        assertThrows(IllegalArgumentException::class.java) { pin.retain(0L) }
        assertTrue(budget.tryGrow(pool, 1L) {
            assertThrows(IllegalStateException::class.java) { pin.release() }
            assertThrows(IllegalStateException::class.java) { pin.cancel() }
            assertThrows(IllegalStateException::class.java) { pin.retain(3L) }
            assertThrows(IllegalStateException::class.java) { pin.tryGrow(1L) }
        })
        assertEquals(5L, budget.check().remainingBytes)
        pin.cancel()
        assertFalse(pin.tryGrow(1L))
        pin.release()
        assertEquals(0L, budget.check().remainingBytes)
    }
}
