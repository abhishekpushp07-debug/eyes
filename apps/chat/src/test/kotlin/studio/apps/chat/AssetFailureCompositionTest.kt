package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.AssetFormat
import studio.apps.chat.media.AssetResult
import studio.apps.chat.media.AttachmentRequest
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.assetUnavailableView
import studio.kernel.AssetId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Nine-kind fault matrix and measured reservation dimensions.
class AssetFailureCompositionTest {
    private val kinds = listOf("text", "photo", "album", "voice", "forward", "doc", "location", "ride", "loop")
    private val size = DpSize(240.dp, 180.dp)
    private val diagnostics = mutableListOf<AssetId>()
    private val failures = AssetFailures { id, _ -> diagnostics.add(id) }
    private val card = mutableStateOf<AssetResult.Unavailable<DpSize>?>(null)

    @Test
    fun allTwentySevenFaultsDrawTheReservedFallbackWithVoiceTextExpanded() {
        withConversation(content = {
            card.value?.let {
                val transcript = if (it.expandTranscript) Transcript("Spoken words") else null
                assetUnavailableView(it.reserved, it.kind, transcript = transcript)
            }
        }) { view ->
            for (kind in kinds) {
                for (input in inputs(kind)) {
                    card.value = fail(kind, input)
                    view.layoutChat()
                    val labels = view.mediaLabels()
                    assertTrue(kind in labels)
                    assertTrue("Unavailable" in labels)
                    assertEquals(kind == "voice", "Spoken words" in labels)
                    val target =
                        view.mediaNodes().single {
                            it.config.getOrNull(SemanticsProperties.StateDescription) == "Unavailable"
                        }
                    assertEquals(240f, target.boundsInRoot.width)
                    assertEquals(180f, target.boundsInRoot.height)
                    // The time of a photo lies in the lower corner.
                    val word = view.timelineText("Unavailable").boundsInRoot
                    assertTrue(word.bottom < target.boundsInRoot.center.y)
                }
            }
            assertEquals(27, diagnostics.distinct().size)
            assertEquals(27, failures.count)
        }
    }

    private fun inputs(kind: String): List<ByteArray> {
        val other = if (kind == "voice") "RIFF0000WEBP" else "OggS00000000"
        return listOf(byteArrayOf(), ByteArray(20) { it.toByte() }, other.encodeToByteArray())
    }

    private fun fail(
        kind: String,
        bytes: ByteArray,
    ): AssetResult.Unavailable<DpSize> {
        val format = if (kind == "voice") AssetFormat.OGG else AssetFormat.WEBP
        val request = AttachmentRequest(AssetId("$kind-${bytes.size}"), kind, format, size)
        val failed = failures.load(request, { bytes }) { error("decoder reached") }
        return assertIs<AssetResult.Unavailable<DpSize>>(failed)
    }
}
