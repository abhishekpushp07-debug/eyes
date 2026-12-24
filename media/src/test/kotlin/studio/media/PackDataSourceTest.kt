package studio.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.media.audio.PackDataSource
import studio.media.image.PackFetcher
import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Explicit offsets and lengths for byte-range boundary cases.
class PackDataSourceTest {
    private val address = Uri.parse("pack://mini/tone")
    private var closes = 0
    private val packs =
        PackFetcher { _, _ ->
            object : ByteArrayInputStream("0123456789".encodeToByteArray()) {
                override fun skip(n: Long): Long = 0L

                override fun close() {
                    closes++
                    super.close()
                }
            }
        }

    @Test
    fun explicitRangesNeverCrossTheDeclaredAssetEvenWhenReadersInterleave() {
        val shared = PackFetcher { _, _ -> "0123456789adjacent".byteInputStream() }
        val first = PackDataSource(shared) { 10L }
        val second = PackDataSource(shared) { 10L }
        val output = ByteArray(12)
        try {
            val nearEnd =
                DataSpec
                    .Builder()
                    .setUri(address)
                    .setPosition(8)
                    .setLength(9)
                    .build()
            assertEquals(9L, first.open(nearEnd))
            assertEquals(10L, second.open(DataSpec(address)))
            assertEquals(1, first.read(output, 0, 1))
            assertEquals(2, second.read(output, 1, 2))
            assertEquals(1, first.read(output, 3, 8))
            assertEquals("8019", output.decodeToString(0, 4))
            assertEquals(C.RESULT_END_OF_INPUT, first.read(output, 0, 1))
            first.close()
            assertEquals(8, second.read(output, 0, 12))
            assertEquals("23456789", output.decodeToString(0, 8))
            first.open(nearEnd.buildUpon().setPosition(10).build())
            assertEquals(C.RESULT_END_OF_INPUT, first.read(output, 0, 1))
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun actualTruncationBeforeTheDeclaredEndRemainsAnError() {
        val source = PackDataSource(packs) { 14L }
        val output = ByteArray(16)
        try {
            source.open(DataSpec(address))
            assertEquals(10, source.read(output, 0, output.size))
            assertFailsWith<EOFException> { source.read(output, 0, output.size) }
        } finally {
            source.close()
        }
        assertEquals(1, closes)
    }

    @Test
    fun seekingReopensAndSkipsWhenSkipIsUnsupported() {
        val source = PackDataSource(packs) { 10L }
        val output = ByteArray(8)
        assertEquals(
            3L,
            source.open(
                DataSpec
                    .Builder()
                    .setUri(address)
                    .setPosition(4)
                    .setLength(3)
                    .build(),
            ),
        )
        assertEquals(address, source.uri)
        assertEquals(3, source.read(output, 2, 5))
        assertEquals("456", output.decodeToString(2, 5))
        assertEquals(0, source.read(output, 0, 0))
        assertEquals(C.RESULT_END_OF_INPUT, source.read(output, 0, 1))
        assertEquals(
            8L,
            source.open(
                DataSpec
                    .Builder()
                    .setUri(address)
                    .setPosition(2)
                    .build(),
            ),
        )
        assertEquals(1, closes)
        source.close()
        source.close()
        assertNull(source.uri)
        assertEquals(2, closes)
    }

    @Test
    fun failuresNeverLeaveAnOpenStreamOrUseAnotherScheme() {
        val source = PackDataSource(packs) { null }
        assertFailsWith<IOException> { source.open(DataSpec(Uri.parse("https://example.invalid/tone"))) }
        assertEquals(0, closes)
        assertFailsWith<EOFException> {
            source.open(
                DataSpec
                    .Builder()
                    .setUri(address)
                    .setPosition(11)
                    .build(),
            )
        }
        assertNull(source.uri)
        assertEquals(1, closes)
        assertEquals(C.LENGTH_UNSET.toLong(), source.open(DataSpec(address)))
        source.close()
    }
}
