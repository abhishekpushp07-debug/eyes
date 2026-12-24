package studio.apps.chat

import studio.apps.chat.media.LoopClip
import studio.apps.chat.media.LoopMetadata
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Byte offsets and fields in a synthetic WebP container header.
class LoopMetadataTest {
    @Test
    fun onlyMatchingFrameDurationsCanReachTheDecoder() {
        val bytes = container(4000, 2000)
        val clip = LoopClip(bytes.size.toLong(), 6000L, 1024L)
        assertTrue(LoopMetadata.matches(clip, bytes))
        assertFalse(LoopMetadata.matches(clip, container(4000, 2001)))
        assertFalse(LoopMetadata.matches(clip.copy(durationMs = 5999L), bytes))
        assertFalse(LoopMetadata.matches(clip.copy(encodedBytes = Long.MAX_VALUE), bytes))
    }

    @Test
    fun actualHeadersStillEnforceLimitsWhenLengthAndDurationWereNotProvided() {
        val clip = LoopClip(null, null, 1024L)
        assertTrue(LoopMetadata.matches(clip, container(4000, 2000)))
        assertFalse(LoopMetadata.matches(clip, container(4000, 2001)))
        assertFalse(LoopMetadata.matches(clip, container(0)))
        assertFalse(LoopMetadata.matches(clip, container(1).copyOf(2_000_001)))
        assertFalse(LoopMetadata.matches(clip.copy(durationMs = 100L), container(101)))
    }

    @Test
    fun truncatedHeadersAndOverflowingChunkLengthsFailClosed() {
        val bytes = container(250, 250)
        val clip = LoopClip(bytes.size.toLong(), 500L, 1024L)
        for (size in bytes.indices) {
            val partial = bytes.copyOf(size)
            assertFalse(LoopMetadata.matches(clip.copy(encodedBytes = size.toLong()), partial))
        }
        val corrupt = bytes.copyOf()
        ByteBuffer.wrap(corrupt).order(ByteOrder.LITTLE_ENDIAN).putInt(16, -1)
        assertFalse(LoopMetadata.matches(clip, corrupt))
        bytes[12] = 0
        assertFalse(LoopMetadata.matches(clip, bytes))
    }

    private fun container(vararg times: Int): ByteArray {
        val length = 12 + 14 + times.size * 24
        val data = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN)
        data.put("RIFF".encodeToByteArray()).putInt(length - 8).put("WEBP".encodeToByteArray())
        data.put("ANIM".encodeToByteArray()).putInt(6).put(ByteArray(6))
        for (time in times) {
            data
                .put("ANMF".encodeToByteArray())
                .putInt(16)
                .put(ByteArray(12))
                .putInt(time)
        }
        return data.array()
    }
}
