package studio.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.PackSource
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.media.audio.ClipAssets
import studio.media.audio.PackDataSource
import studio.media.image.PackFetcher
import studio.media.image.PackKey
import studio.platform.AssetPackSource
import java.io.EOFException
import java.io.IOException
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic binary range offsets, edition counters and lengths.
class PackSourceClipTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val title = TitleId("clipping")
    private val asset = AssetId("sample")
    private val key = PackKey(title, asset)
    private val installed = InstalledMedia(app, title, asset)

    @Test
    fun replacingAnEditionKeepsOldHandlesConsistentAndRejectsTheirNextSeek() {
        withSource { packs, first ->
            val source: PackSource = packs
            val old = PackDataSource(ClipAssets(title, mapOf(asset to first), packs::openAsset))
            try {
                assertEquals(10L, old.open(range(0)))
                val fresh = installed.install(2, "ABCDEFGHIJ".encodeToByteArray())
                // Existing callers still read the selected edition.
                val current = assertNotNull(source.openAsset(title, asset).getOrNull())
                assertEquals("ABCDEFGHIJ", current.use { it.readBytes().decodeToString() })
                val verified = assertNotNull(packs.openAsset(title, asset, fresh).getOrNull())
                assertEquals("ABCDEFGHIJ", verified.use { it.readBytes().decodeToString() })
                val failure = packs.openAsset(title, asset, first)
                assertEquals(ProblemCode.PACK_HASH_MISMATCH, failure.problemsOrEmpty().single().code)
                assertEquals("0123456789", old.readText())
                assertFailsWith<IOException> { old.open(range(3)) }
                assertNull(old.uri)
                assertEquals(C.RESULT_END_OF_INPUT, old.read(ByteArray(1), 0, 1))
            } finally {
                old.close()
            }
        }
    }

    @Test
    fun freshVerifiedFileRangesAreIndependentAndStopPreciselyAtTheAssetEnd() {
        withSource { packs, first ->
            val allowed = mutableMapOf(asset to first)
            val assets = ClipAssets(title, allowed, packs::openAsset)
            allowed.clear()
            val head = PackDataSource(assets)
            val tail = PackDataSource(assets)
            try {
                assertEquals(7L, head.open(range(3)))
                assertEquals(12L, tail.open(range(8, 12)))
                assertEquals("89", tail.readText())
                assertEquals("3456789", head.readText())
                assertEquals(0L, tail.open(range(10)))
                assertEquals(C.RESULT_END_OF_INPUT, tail.read(ByteArray(1), 0, 1))
                assertFailsWith<EOFException> { tail.open(range(11)) }
                assertNull(tail.uri)
                assertEquals(2L, head.open(range(1, 2)))
                assertEquals("12", head.readText())
                assertFailsWith<IOException> { head.open(DataSpec(Uri.parse("pack://another/sample"))) }
                assertNull(head.uri)
            } finally {
                head.close()
                tail.close()
            }
        }
    }

    @Test
    fun unknownLengthFilesCannotSeekPastTheEndViaFileInputStreamSkip() {
        withSource { packs, _ ->
            val fetcher = PackFetcher { id, clip -> packs.openAsset(id, clip).getOrNull() }
            val range = PackDataSource(fetcher) { null }
            try {
                assertFailsWith<EOFException> { range.open(range(11)) }
                assertNull(range.uri)
                assertEquals(9L, range.open(range(8, 9)))
                assertEquals("89", range.readText())
            } finally {
                range.close()
            }
        }
    }

    private fun range(
        position: Long,
        length: Long = C.LENGTH_UNSET.toLong(),
    ): DataSpec =
        DataSpec
            .Builder()
            .setUri(key.uri)
            .setPosition(position)
            .setLength(length)
            .build()

    private fun PackDataSource.readText(): String {
        val bytes = ByteArray(16)
        val count = read(bytes, 0, bytes.size)
        assertEquals(C.RESULT_END_OF_INPUT, read(bytes, 0, bytes.size))
        return bytes.decodeToString(0, count)
    }

    private fun withSource(run: (AssetPackSource, ContentHash) -> Unit) {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { worker ->
            val dispatchers = AppDispatchers(worker, worker, worker)
            val packs = AssetPackSource(app, dispatchers, release = true)
            runBlocking(worker) {
                val first = installed.install(1, "0123456789".encodeToByteArray())
                run(packs, first)
            }
        }
    }
}
