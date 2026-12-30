import org.junit.Assert.*
import org.junit.Test
import studio.media.image.SizedDecode.Picture
import studio.media.image.SizedDecode.Raster
import studio.media.image.SizedDecode.Request
import studio.media.image.SizedDecode.Size
import studio.media.image.TierBuckets
import studio.media.image.TierBuckets.Slot
import studio.platform.device.DeviceTier
import studio.platform.memory.*

class ViewportPressureTest {
    private val box = Size(8, 8)
    private val cold = Picture("cold", Size(4, 4))
    private val next = Picture("next", box)

    @Test fun visibleSlotAndPendingDecodeSurviveCriticalPressure() = duringGrowth(tile = false, excess = 0)
    @Test fun visibleTileAndPendingDecodeSurviveCriticalPressure() = duringGrowth(tile = true, excess = 0)
    @Test fun growthOneBytePastTheRestoredBoundIsRefused() = duringGrowth(tile = true, excess = 1)

    @Test fun interruptedTrimRestoresPeersAndRetriesTheStrongestSignal() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val hard = budget.hardBytes
        val peers = 128L
        var bound = 0L
        var resident = 64L
        var pinned = 16L
        var calls = 0
        var broken = false
        val pictures = ViewportPool(budget, {
            check(!broken || bound <= peers) { "Interrupted measurement" }
            resident
        }) { proposed ->
            calls++
            val limit = hard - proposed
            if (limit < pinned) false else {
                resident = minOf(resident, limit)
                bound = proposed
                true
            }
        }
        budget.register(pictures)
        val pin = checkNotNull(budget.tryReserve(pictures, peers))
        assertTrue(pictures.tryOtherBytes(peers))
        broken = true
        assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.CRITICAL) }
        assertEquals(peers, bound)
        assertTrue(resident in pinned until 64L)
        broken = false
        calls = 0
        budget.onPressure(PressureLevel.MODERATE)
        assertEquals(pinned, resident)
        assertEquals(peers, bound)
        assertTrue(calls <= 15)
        calls = 0
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(pinned, resident)
        assertEquals(peers, bound)
        assertTrue(calls <= 3)
        pinned = 0L
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(0L, resident)
        assertEquals(peers, bound)
        assertEquals(peers + 64L, budget.peakBytes)
        pin.release()
        assertTrue(pictures.tryOtherBytes(0L))
        assertEquals(0L, budget.check().remainingBytes)
    }

    private fun duringGrowth(tile: Boolean, excess: Long) {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val hard = budget.hardBytes
            val order = mutableListOf<String>()
            val peer = object : Pool {
                override val name = PoolKind.DRAWN_PAGES.id
                override fun bytes() = hard - 640
                override fun trim(toBytes: Long) { order += name }
            }
            lateinit var pictures: ViewportPool
            var reads = 0
            val cache = TierBuckets<Request>(tier, hard, false, {
                Raster(it.output.width, it.output.height, false)
            }, { if (it.picture == cold) 64 else 288 }, { fail("Unexpected discard") }) { request, grow ->
                reads++
                if (request.picture != cold) assertTrue(grow(32L))
                if (request.picture == next) {
                    assertEquals(640L, pictures.bytes())
                    budget.onPressure(PressureLevel.CRITICAL)
                    assertEquals(listOf(peer.name, pictures.name), order.distinct())
                    assertEquals("Only the offscreen 64 bytes can leave", 576L, pictures.bytes())
                    assertEquals(excess == 0L, grow(64L + excess))
                    if (excess > 0L) return@TierBuckets null
                }
                request
            }
            pictures = ViewportPool(budget, cache::accountedBytes) {
                order += pictures.name
                cache.tryOtherBytes(it)
            }
            budget.register(pictures)
            budget.register(peer)
            assertTrue(pictures.tryOtherBytes(peer.bytes()))
            order.clear()
            val edge = cache.limits.tile + 8
            val anchor = Picture("anchor", Size(edge, edge))
            fun read() = if (tile) cache.zoomTile(anchor, 3.0, 1, 1) else cache.load(anchor, Slot.ViewerRest, box)
            cache.viewport(mapOf(anchor.id to 0, next.id to 0, cold.id to 1))
            val visible = checkNotNull(read())
            checkNotNull(cache.load(cold, Slot.Bubble, box))
            val result = cache.load(next, Slot.Bubble, box)
            assertEquals(excess == 0L, result != null)
            assertSame(visible, read())
            assertEquals(3, reads)
            assertEquals(if (result == null) 288L else 576L, pictures.bytes())
            val action = budget.check()
            assertEquals(peer.bytes() + pictures.bytes(), action.remainingBytes)
            assertFalse(action.requestStills || action.dropBackdrops)
            assertEquals(hard, budget.peakBytes)
            assertEquals(640L, cache.peakBytes)
            cache.viewport(emptyMap())
            budget.onPressure(PressureLevel.CRITICAL)
            assertEquals(0L, pictures.bytes())
        }
    }

    @Test fun oneReservationAndTwoVisibleVariantsAreEachCountedOnce() {
        for (tier in DeviceTier.entries) for (level in PressureLevel.entries) {
            val budget = MemoryBudget(tier)
            val hard = budget.hardBytes
            val cache = TierBuckets<Request>(tier, hard, false, {
                Raster(it.output.width, it.output.height, false)
            }, { if (it.picture == cold) 64 else 256 }, { fail() }) { request, _ -> request }
            val pictures = ViewportPool(budget, cache::accountedBytes, cache::tryOtherBytes)
            budget.register(pictures)
            val edge = cache.limits.tile + 8
            val picture = Picture("visible", Size(edge, edge))
            cache.viewport(mapOf(picture.id to 0))
            val slot = checkNotNull(cache.load(picture, Slot.ViewerRest, box))
            val tile = checkNotNull(cache.zoomTile(picture, 3.0, 1, 1))
            checkNotNull(cache.load(cold, Slot.Bubble, box))
            val share = budget.shareBytes(PoolKind.DECODED_PICTURES)
            val charge = when (level) {
                PressureLevel.MODERATE -> share * 3 / 4 - 1
                PressureLevel.LOW -> share / 2 - 1
                PressureLevel.CRITICAL -> 1L
            }
            val pin = checkNotNull(budget.tryReserve(pictures, charge))
            assertTrue(pictures.tryOtherBytes(charge))
            budget.onPressure(level)
            assertEquals(512L, pictures.bytes())
            assertSame(slot, cache.load(picture, Slot.ViewerRest, box))
            assertSame(tile, cache.zoomTile(picture, 3.0, 1, 1))
            assertEquals(charge + 512, budget.check().remainingBytes)
            assertEquals(charge + 576, budget.peakBytes)
            assertFalse(pin.tryGrow(hard - charge - 511))
            assertTrue(pin.tryGrow(hard - charge - 512))
            assertTrue(pictures.tryOtherBytes(pin.bytes))
            assertEquals(hard, budget.check().remainingBytes)
            pin.release()
            assertTrue(pictures.tryOtherBytes(0))
            assertEquals(512L, budget.check().remainingBytes)
        }
    }
}
