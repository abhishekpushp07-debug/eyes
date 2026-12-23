package studio.media

import studio.media.image.ImageSetup
import studio.media.image.PackFetcher
import studio.media.image.PackKey
import studio.media.image.PackRead
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

// Pixel and byte literals describe independent boundary fixtures.
@Suppress("MagicNumber")
class PackFetcherTest {
    @Test
    fun passesOnlyValidatedOpaqueIdsToThePack() {
        val uri = "pack://mini/first-picture"
        val fetcher =
            PackFetcher { title, asset ->
                assertEquals("mini", title.value)
                assertEquals("first-picture", asset.value)
                "payload".byteInputStream()
            }
        assertEquals(uri, PackKey.parse(uri)?.uri)
        val read = assertIs<PackRead.Open>(fetcher.open(uri))
        assertEquals("payload", read.stream.use { it.readBytes().decodeToString() })
    }

    @Test
    fun noOtherSchemeOrPathReachesTheOpener() {
        val fetcher = PackFetcher { _, _ -> error("unexpected access") }
        val bad =
            listOf(
                "https://mini/a",
                "file:///mini/a",
                "pack://user@mini/a",
                "pack://mini:443/a",
                "pack://mini",
                "pack:///a",
                "pack://mini/",
                "pack://mini/a/../b",
                "pack://mini/%2f",
                "pack://mini/a#b",
                "pack://mini/a?x",
                "pack://mini/a/b",
                "pack://mini/a\nb",
            )
        for (uri in bad) {
            assertNull(PackKey.parse(uri))
            assertEquals(PackRead.InvalidKey, fetcher.open(uri))
        }
    }

    @Test
    fun missingAndUnreadableAreClosedResults() {
        val uri = "pack://mini/unknown"
        assertEquals(PackRead.Missing, PackFetcher { _, _ -> null }.open(uri))
        assertEquals(PackRead.Unreadable, PackFetcher { _, _ -> throw IOException() }.open(uri))
        assertEquals(PackRead.Unreadable, PackFetcher { _, _ -> throw SecurityException() }.open(uri))
        assertEquals(PackRead.Unreadable, PackFetcher { _, _ -> throw IllegalArgumentException() }.open(uri))
    }

    @Test
    fun bytesAreRoundedDownAndCannotWrapOnLargeMemoryClasses() {
        assertEquals(16_106_127L, ImageSetup.cacheBytes(128, floorTier = true))
        assertEquals(53_687_091L, ImageSetup.cacheBytes(256, floorTier = false))
        assertEquals(0L, ImageSetup.cacheBytes(-1, floorTier = true))
        assertEquals(3_435_973_836L, ImageSetup.cacheBytes(16_384, floorTier = false))
    }
}
