package studio.apps.evidence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.apps.evidence.card.PinThumbnail
import studio.script.model.ir.AssetRef
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Icon
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PinCardShotsTest {
    @Test
    fun sizesAndThumbnailStatesAtLargeFont() {
        for (size in CardSize.entries) {
            for (photo in listOf(false, true)) checkPair(size, photo)
        }
    }

    private fun checkPair(
        size: CardSize,
        photo: Boolean,
    ) {
        val slot = CardPhotos()
        val asset = AssetRef("cover", "image", placeholder = false)
        val match = if (photo) asset.id else null
        val short = PinCardData("a", "Location", "Notes", match, false)
        val long = PinCardData("b", LONG_TITLE, "Messages", match, true)
        val layouts = mutableMapOf<String, TextLayoutResult>()
        val audit: (TextLayoutResult) -> Unit = { layouts[it.layoutInput.text.text] = it }
        val config = ShotConfig(WIDTH, HEIGHT, dark = photo, fontScale = ShotConfig.LARGE_FONT)
        Shot.capture("pin-${size.name}-$photo", config) {
            StudioTheme(dark = config.dark) {
                CompositionLocalProvider(LocalTextLayoutAudit provides audit) {
                    Column(
                        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space12),
                        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
                    ) {
                        PinCard(short, size, thumbnail = PinThumbnail(asset, slot))
                        PinCard(long, size, thumbnail = PinThumbnail(asset, slot))
                    }
                }
            }
        }
        assertFalse(layouts.getValue(short.title).hasVisualOverflow)
        val title = layouts.getValue(long.title)
        val last = title.lineCount.dec()
        assertTrue(title.getLineEnd(last, visibleEnd = true) >= REQUIRED_CHARS)
        when (size) {
            CardSize.Row -> assertEquals(SINGLE_LINE, title.lineCount)
            CardSize.Tile -> assertEquals(TILE_LINES, title.lineCount)
            CardSize.Full -> assertFalse(title.hasVisualOverflow)
        }
        assertEquals(size != CardSize.Row, layouts.containsKey(short.source))
        assertEquals(photo && size != CardSize.Row, slot.requested)
    }
}

internal class CardPhotos : PhotoSlot {
    var requested = false

    override fun thumbnailSize(bounds: IntSize): IntSize {
        assertEquals(IntSize(EDGE, EDGE), bounds)
        return IntSize(BUCKET, BUCKET)
    }

    @Composable
    override fun Image(
        asset: PhoneImage,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    ) {
        assertEquals("cover", asset.ref.id)
        assertEquals(IntSize(BUCKET, BUCKET), sizePx)
        requested = true
        Box(modifier.background(Studio.colors.accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Image, null, tint = Studio.colors.onAccent)
        }
    }

    override fun viewerSize(
        window: IntSize,
        source: IntSize,
    ): Nothing = error("No viewer in pin cards")

    override fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    ): Nothing = error("No prefetch from a card")

    override suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    ): Nothing = error("No viewer in pin cards")
}

private const val SINGLE_LINE = 1
private const val TILE_LINES = 2
private const val LONG_TITLE = "West walkway maintenance schedule for the first weekend in September"
private const val REQUIRED_CHARS = 12
private const val WIDTH = 320
private const val HEIGHT = 448
private const val EDGE = 48
private const val BUCKET = 64
