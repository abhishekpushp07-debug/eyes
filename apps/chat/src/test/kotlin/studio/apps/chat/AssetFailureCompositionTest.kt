package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.AssetFormat
import studio.apps.chat.media.AssetResult
import studio.apps.chat.media.AttachmentRequest
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.assetUnavailableView
import studio.apps.chat.media.photoBubbleView
import studio.kernel.AssetId
import studio.ui.kit.StudioTheme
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
                }
            }
            assertEquals(27, diagnostics.distinct().size)
            assertEquals(27, failures.count)
        }
    }

    @Test
    fun shortUnavailableCardsKeepTheAccessibleLabelClearOfTheStatusAndPhotoTime() {
        val name = "Northbound passenger service changes in summer"
        val clock = "12.45"
        val short = DpSize(213.dp, 56.dp)
        val wide = DpSize(192.dp, 64.dp)
        val stamped = mutableStateOf(false)
        withConversation(ChatViewport(320, 640, 2f), {
            StudioTheme {
                if (stamped.value) {
                    photoBubbleView(PhotoBubble(clock, false), wide, PhotoActions({}, {})) {
                        assetUnavailableView(wide, name)
                    }
                } else {
                    assetUnavailableView(short, name)
                }
            }
        }) { view ->
            for (photo in listOf(false, true)) {
                stamped.value = photo
                view.layoutChat()
                val nodes = view.mediaNodes()
                val card = nodes.single { it.config.getOrNull(SemanticsProperties.StateDescription) == "Unavailable" }
                assertEquals(if (photo) 64f else 56f, card.boundsInRoot.height)
                val labels = if (photo) listOf(name, "Unavailable", clock) else listOf(name, "Unavailable")
                assertLabels(nodes, labels)
            }
        }
    }

    private fun assertLabels(
        nodes: List<SemanticsNode>,
        labels: List<String>,
    ) {
        val bounds = mutableListOf<Rect>()
        for (label in labels) {
            val node =
                nodes.single {
                    label in
                        it.config
                            .getOrNull(SemanticsProperties.Text)
                            .orEmpty()
                            .map { it.text }
                }
            assertTrue(bounds.none { it.overlaps(node.boundsInRoot) })
            bounds += node.boundsInRoot
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
            val line = layouts.single()
            assertTrue(!line.isLineEllipsized(0) && !line.didOverflowHeight)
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
