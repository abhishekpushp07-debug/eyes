package studio.apps.chat

import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.AssetFault
import studio.apps.chat.media.AssetFormat
import studio.apps.chat.media.AssetResult
import studio.apps.chat.media.AttachmentRequest
import studio.kernel.AssetId
import java.io.IOException
import java.util.concurrent.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame

// Buffer sizes and expected matrix cardinality are fixture inputs.
@Suppress("MagicNumber")
class AssetFailuresTest {
    private val kinds = listOf("text", "photo", "album", "voice", "forward", "doc", "location", "ride", "loop")
    private val diagnostics = mutableListOf<Pair<AssetId, AssetFault>>()
    private val failures = AssetFailures { id, reason -> diagnostics.add(id to reason) }
    private val webp = "RIFF0000WEBP".encodeToByteArray()
    private val ogg = "OggS00000000".encodeToByteArray()
    private val reserved = Pair(240, 180)

    @Test
    fun nineKindsTimesThreeFaultsNeverRetryAndKeepTheReservation() {
        for (kind in kinds) {
            val format = if (kind == "voice") AssetFormat.OGG else AssetFormat.WEBP
            val wrong = if (format == AssetFormat.WEBP) ogg else webp
            val cases =
                mapOf(
                    AssetFault.EMPTY to byteArrayOf(),
                    AssetFault.CORRUPT to ByteArray(64) { (it * 37).toByte() },
                    AssetFault.TYPE to wrong,
                )
            for ((fault, bytes) in cases) {
                val id = AssetId("$kind-${fault.name.lowercase()}")
                val request = AttachmentRequest(id, kind, format, reserved)
                val result = failures.load(request, { bytes }) { error("invalid input reached decoder") }
                val card = assertIs<AssetResult.Unavailable<*>>(result)
                assertSame(reserved, card.reserved)
                assertEquals(fault, card.reason)
                assertEquals(kind == "voice", card.expandTranscript)
                assertEquals(id to fault, diagnostics.last())
                val retry = failures.load(request, { error("retry") }) { error("retry") }
                assertEquals(card, assertIs<AssetResult.Unavailable<*>>(retry))
            }
        }
        assertEquals(27, failures.count)
        assertEquals(27, diagnostics.size)
    }

    @Test
    fun truncatedMissingAndDecoderFailuresAreContainedButCancellationEscapes() {
        val request = AttachmentRequest(AssetId("sample"), "photo", AssetFormat.WEBP, reserved)
        val cancelled = CancellationException()
        assertSame(
            cancelled,
            assertFailsWith<CancellationException> {
                failures.load(request, { webp }) { throw cancelled }
            },
        )
        assertEquals(0, failures.count)
        assertEquals(AssetResult.Loaded("ok"), failures.load(request, { webp }) { "ok" })
        failures.load(request, { webp }) { throw IllegalArgumentException("sensitive input") }
        failures.load(request.copy(assetId = AssetId("missing")), { null }) { "ok" }
        failures.load(request.copy(assetId = AssetId("short")), { byteArrayOf(1) }) { "ok" }
        failures.load(request.copy(assetId = AssetId("io")), { throw IOException() }) { "ok" }
        assertEquals(
            listOf(AssetFault.CORRUPT, AssetFault.MISSING, AssetFault.TRUNCATED, AssetFault.UNREADABLE),
            diagnostics.map { it.second },
        )
    }
}
