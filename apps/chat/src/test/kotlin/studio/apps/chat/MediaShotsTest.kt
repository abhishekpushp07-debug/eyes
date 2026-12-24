package studio.apps.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.DocCard
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.PackArtwork
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.docCardView
import studio.apps.chat.media.documentPanel
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.photoBubbleView
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class MediaShotsTest {
    private val title = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$title/s1/e01.pack")).getOrNull())
    private val photos =
        pack.header.assetRefs
            .filter { it.kind == "image" }
            .map { checkNotNull(it.op) }
    private val voice =
        body(
            checkNotNull(
                pack.header.assetRefs
                    .single { it.kind == "voice" }
                    .op,
            ),
        )
    private val document = DocCard("notes.txt", 1, "Text", "Line one\nLine two\nLine three\nLine four")
    private val small = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)

    private fun body(index: Int) = (pack.ops[index] as Op.Say).body as Body.Media

    @Test
    fun render() {
        check(photos.isNotEmpty())
        for (dark in listOf(false, true)) {
            val tall = ShotConfig.PhoneTall.copy(dark = dark)
            for (missing in listOf(false, true)) {
                photos.chunked(2).forEachIndexed { index, group ->
                    passage("media-passage-$index-$missing", tall) {
                        Column(verticalArrangement = Arrangement.spacedBy(MediaTokens.gap)) {
                            group.forEach { photo(it, missing) }
                        }
                    }
                }
                passage("media-note-$missing", tall) { sampleVoice(false, true, missing, voice) }
            }
            passage("media-document", tall) {
                Column {
                    docCardView(document)
                    documentPanel(document)
                }
            }
            album(tall)
        }
        passage("media-voice", small) { sampleVoice(false, true, false, voice) }
        album(small)
    }

    private fun album(config: ShotConfig) {
        passage("media-album", config) { albumGrid(6, {}) { cornerImage(it % 2 == 0) } }
    }

    private fun passage(
        name: String,
        config: ShotConfig,
        content: @Composable () -> Unit,
    ) {
        val screen = LiveScenes(config.dark, config.widthDp)
        Shot.capture(name, config) {
            StudioTheme(dark = config.dark, reduceMotion = true) {
                mediaTheme {
                    screen.show(LiveScene.READY, passage = {
                        Box(
                            Modifier.fillMaxSize().padding(MediaTokens.inset),
                            contentAlignment = Alignment.BottomStart,
                        ) { content() }
                    })
                }
            }
        }
    }

    @Composable
    private fun photo(
        operation: Int,
        missing: Boolean,
    ) {
        val image = checkNotNull(PackArtwork.resolve(pack, operation, 0, "Sender", "13.05"))
        val caption = body(operation).caption.takeIf { it.isNotBlank() }
        val card = PhotoBubble(image.card.time, outgoing = false, caption = caption)
        val size = DpSize(240.dp, (240f / image.card.ratio).dp)
        photoBubbleView(card, size, PhotoActions({}, {})) {
            if (missing) image.draw() else cornerImage(alternate = operation % 2 == 0)
        }
    }
}
