import android.view.Surface
import java.util.concurrent.CancellationException
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.ClipHost
import studio.media.video.host.DecoderLease
import studio.media.video.host.MediaVideoEngine
import studio.platform.device.DeviceTier
import studio.platform.memory.*

class SharedPicturesTest {
    private class Pictures(var resident: Long) : Pool {
        override val name = PoolKind.DECODED_PICTURES.id
        override fun bytes() = resident
        override fun trim(toBytes: Long) {
            resident = minOf(resident, maxOf(128L, toBytes))
        }
    }

    private class Host : ClipHost {
        var decodes = 0
        var releases = 0
        var cleared = 0
        override fun acquire(clip: ClipRef, frame: Int): Boolean {
            decodes++
            return true
        }
        override fun release(frame: Int) { releases++ }
        override fun clearPicture() { cleared++ }
        override fun takeVoice() = true
        override fun dropVoice() = Unit
        override fun keepScreenOn(enabled: Boolean) = Unit
    }

    private fun play(owner: DecoderLease) =
        MediaVideoEngine(owner, FakeVideoEngine { 0L }).open(ClipRef(AssetId("synthetic"), true, false, 24, 24))
            .also {
                it.attach(Surface())
                it.play()
            }

    @Test fun failedPictureTrimMustReachTheActiveDecoderBeforeAdmission() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val pictures = object : Pool {
                override val name = PoolKind.DECODED_PICTURES.id
                var failing = true
                override fun bytes() = 128L
                override fun trim(toBytes: Long) {
                    if (failing) {
                        assertEquals(0L, toBytes)
                        error("Trim unavailable")
                    }
                }
            }
            val strips = ThumbnailPool(budget, pictures)
            val host = Host()
            val owner = DecoderLease(host, budget, 4096L, 512L, strips)
            val strip = requireNotNull(strips.reserve(32L, owner))
            val clip = play(owner)
            assertThrows(IllegalStateException::class.java) { budget.onPressure(PressureLevel.CRITICAL) }
            assertThrows(IllegalStateException::class.java) { strips.reserve(1L, owner) }
            assertEquals(32L, strips.reservedBytes)
            assertEquals(0, host.releases)
            pictures.failing = false
            val available = budget.hardBytes - 128 - 512 - 32
            val pin = requireNotNull(budget.tryReserve(owner, available))
            assertEquals(1, host.releases)
            assertEquals(0, host.cleared)
            assertNull(budget.tryReserve(owner, 1L))
            assertEquals(budget.hardBytes, budget.check().remainingBytes)
            assertEquals(budget.hardBytes, budget.peakBytes)
            pin.release()
            clip.play()
            assertEquals(2, host.decodes)
            assertEquals(128L + 512 + 4096 + 32, budget.check().remainingBytes)
            strip.retire {}
            clip.close()
            assertEquals(128L, budget.check().remainingBytes)
            assertEquals(1, host.cleared)
        }
    }

    @Test fun pressureDeductsBothReservationsAndTheClipFromOneShare() {
        for (tier in DeviceTier.entries) {
            val budget = MemoryBudget(tier)
            val share = budget.shareBytes(PoolKind.DECODED_PICTURES)
            val pictures = Pictures(share)
            val strips = ThumbnailPool(budget, pictures)
            val host = Host()
            val owner = DecoderLease(host, budget, 4096L, 512L, strips)
            assertThrows(IllegalArgumentException::class.java) { budget.register(strips) }
            assertThrows(IllegalArgumentException::class.java) { budget.tryReserve(strips, 1L) }
            val strip = requireNotNull(strips.reserve(32L, owner))
            val pin = requireNotNull(budget.tryReserve(owner, 64L))
            val clip = play(owner)
            budget.onPressure(PressureLevel.LOW)
            assertEquals(share / 2 - 32 - 64 - 4096 - 512, pictures.resident)
            assertEquals(share / 2, budget.check().remainingBytes)
            assertEquals(0, host.releases)
            assertTrue(pin.retain(16L))
            budget.onPressure(PressureLevel.CRITICAL)
            assertEquals(1, host.releases)
            assertEquals(0, host.cleared)
            assertEquals(128L + 32 + 16 + 512, budget.check().remainingBytes)
            clip.play()
            assertEquals(2, host.decodes)
            assertEquals(128L + 32 + 16 + 512 + 4096, budget.check().remainingBytes)
            clip.close()
            assertEquals(1, host.cleared)
            pin.release()
            strip.retire {}
            assertEquals(128L, budget.check().remainingBytes)
        }
    }

    @Test fun lastDrawSamplesTheSharedOwnerAfterRetirementEvenOnCancellation() {
        for (cancelled in listOf(false, true)) {
            for (excess in listOf(0L, 1L)) {
                val budget = MemoryBudget(DeviceTier.Lite)
                val pictures = Pictures(128L)
                val strips = ThumbnailPool(budget, pictures)
                val host = Host()
                val owner = DecoderLease(host, budget, 4096L, 512L, strips)
                val strip = requireNotNull(strips.reserve(32L, owner))
                val pin = requireNotNull(budget.tryReserve(owner, 64L))
                val clip = play(owner)
                val draws = mutableListOf<Continuation<Boolean>>()
                val results = mutableListOf<Result<Boolean>>()
                val task: suspend () -> Boolean = { strip.draw { suspendCoroutine { draws += it } } }
                repeat(2) { task.startCoroutine(Continuation(EmptyCoroutineContext) { results += it }) }
                strip.retire {}
                draws.first().resume(true)
                assertEquals(32L, strips.reservedBytes)
                pictures.resident = budget.hardBytes - 4096 - 512 - 64 - 32 + excess
                if (cancelled) draws.last().resumeWithException(CancellationException()) else draws.last().resume(true)
                assertEquals(2, results.size)
                if (cancelled) assertTrue(results.last().exceptionOrNull() is CancellationException)
                else assertTrue(results.last().getOrThrow())
                assertEquals(0L, strips.reservedBytes)
                assertEquals(budget.hardBytes + excess, budget.peakBytes)
                assertEquals(0, host.releases)
                assertEquals(0, host.cleared)
                pictures.resident = 128L
                val action = budget.check()
                assertEquals(128L + 4096 + 512 + 64, action.remainingBytes)
                assertEquals(excess > 0, action.requestStills)
                assertEquals(excess > 0, action.dropBackdrops)
                assertFalse(budget.check().requestStills)
                pin.release()
                clip.close()
            }
        }
    }

    @Test fun cancelledDrawKeepsItsFailureAndChargeWhenAnotherPoolCannotReportUntilRetry() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val strips = ThumbnailPool(budget, Pictures(128L))
        budget.register(strips)
        val pages = object : Pool {
            override val name = PoolKind.DRAWN_PAGES.id
            var size = 0L
            override fun bytes() = size
            override fun trim(toBytes: Long) = Unit
        }
        budget.register(pages)
        val strip = requireNotNull(strips.reserve(32L))
        val cancelled = CancellationException()
        var result: Result<Boolean>? = null
        val task: suspend () -> Boolean = {
            strip.draw {
                strip.retire {}
                pages.size = -1L
                throw cancelled
            }
        }
        task.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        assertSame(cancelled, result?.exceptionOrNull())
        assertTrue(cancelled.suppressed.single() is IllegalArgumentException)
        assertEquals(32L, strips.reservedBytes)
        pages.size = 0L
        strip.retire { error("Already invalidated") }
        assertEquals(128L, budget.check().remainingBytes)
    }

    @Test fun cancelledWorkAndRetiringStripPinTheLastByteUntilTheirOwnTerminalCallbacks() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val strips = ThumbnailPool(budget, Pictures(128L))
        val host = Host()
        val owner = DecoderLease(host, budget, 4096L, 512L, strips)
        val strip = requireNotNull(strips.reserve(32L, owner))
        val pin = requireNotNull(budget.tryReserve(owner, budget.hardBytes - 128 - 32 - 4096 - 512))
        val clip = play(owner)
        assertEquals(1, host.decodes)
        lateinit var draw: Continuation<Boolean>
        var finished = false
        val task: suspend () -> Boolean = { strip.draw { suspendCoroutine { draw = it } } }
        task.startCoroutine(Continuation(EmptyCoroutineContext) { finished = it.getOrThrow() })
        strip.retire {}
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(1, host.releases)
        assertTrue(pin.tryGrow(4096L))
        pin.cancel()
        assertFalse(pin.retain(1L))
        assertFalse(finished)
        assertNull(strips.reserve(1L, owner))
        assertNull(budget.tryReserve(owner, 1L))
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        draw.resume(true)
        assertTrue(finished)
        assertNull(strips.reserve(33L, owner))
        val next = requireNotNull(strips.reserve(32L, owner))
        strip.retire { error("stale invalidation") }
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        pin.release()
        clip.play()
        pin.release()
        assertEquals(2, host.decodes)
        assertEquals(128L + 32 + 4096 + 512, budget.check().remainingBytes)
        next.retire {}
        clip.close()
        assertEquals(128L, budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }
}
