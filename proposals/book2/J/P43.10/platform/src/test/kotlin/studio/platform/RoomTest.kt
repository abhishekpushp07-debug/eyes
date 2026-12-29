package studio.platform

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.platform.storage.Room
import studio.platform.storage.removeMedia
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery

class RoomTest {
    private val media = UnitId("demo", "media", "1")
    private val other = media.copy(version = "2")
    private val pack = media.copy(file = "pack")
    private val sizes = mapOf(media to 12_000_000L, other to 10L, pack to 256L)
    private val channel = FakeDelivery(sizes, sizes.keys)
    private val saved = byteArrayOf(1, 2, 3)
    private var initialFree = 60_000_000L
    private val volume = object : Room<UnitId> {
        override fun freeBytes() = initialFree + (12_000_000L - unitBytes(media))
        override fun unitBytes(unit: UnitId) =
            if (channel.state(unit).value == DeliveryState.Installed) sizes.getValue(unit) else 0
        override fun saveBytes() = saved.size.toLong()
    }

    @Test fun reserveExactlyFiftyDecimalMegabytes() {
        assertFalse(volume.fits(12_000_000))
        initialFree = 63_000_000
        assertTrue(volume.fits(12_000_000))
        initialFree = 62_000_000
        assertTrue(volume.fits(12_000_000))
        assertFalse(volume.fits(12_000_001))
    }

    @Test fun noOverflowOrNegativeRequests() {
        initialFree = Long.MAX_VALUE
        assertFalse(volume.fits(Long.MAX_VALUE))
        assertFalse(volume.fits(-1))
        initialFree = Long.MIN_VALUE
        assertFalse(volume.fits(0))
    }

    @Test fun exactRemovalKeepsPackSaveAndOtherVersion() = runBlocking {
        val allowed = { id: UnitId -> id == media }
        assertFalse(volume.removeMedia(pack, allowed, channel::remove))
        assertFalse(volume.removeMedia(other, allowed, channel::remove))
        assertFalse(volume.removeMedia(media, { false }, channel::remove))
        assertEquals(12_000_000L, volume.unitBytes(media))
        assertTrue(volume.removeMedia(media, allowed, channel::remove))
        assertFalse(volume.removeMedia(media, allowed, channel::remove))
        assertEquals(0L, volume.unitBytes(media))
        assertEquals(72_000_000L, volume.freeBytes())
        assertEquals(256L, volume.unitBytes(pack))
        assertEquals(10L, volume.unitBytes(other))
        assertEquals(3L, volume.saveBytes())
        assertArrayEquals(byteArrayOf(1, 2, 3), saved)
    }

    @Test fun noCreditUntilRescanConfirmsRemoval() = runBlocking {
        assertFalse(volume.removeMedia(media, { true }) {})
        assertEquals(60_000_000L, volume.freeBytes())
    }
}
