package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage
import kotlin.test.Test
import kotlin.test.assertEquals

// Synthetic avatar and independent dp, pixel and sampling dimensions.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChatAvatarsTest {
    @Test
    fun initialLoadsFirstAndCacheIsSizedByPixelRequest() {
        val slot = Portraits()
        val photo = AssetRef("photo", "image", false)
        val label = Modifier.size(48.dp).background(Color.White)
        withConversation(content = {
            Row {
                Box(label) { chatAvatar(slot, PhoneImage(photo)) { BasicText("A") } }
                Box(label) { BasicText("B") }
            }
        }) { view ->
            assertEquals(listOf("A", "B"), view.chatTexts())
            val before = view.chatNodes().last().boundsInRoot
            val initial = view.captureChat()
            assertEquals(Color.White.toArgb(), initial.getPixel(32, 32))
            slot.ready.value = true
            view.settleChat()
            val loaded = view.captureChat()
            assertEquals(Color.Blue.toArgb(), loaded.getPixel(32, 32))
            assertEquals(Color.White.toArgb(), loaded.getPixel(80, 32))
            assertEquals(before, view.chatNodes().last().boundsInRoot)
            assertEquals(setOf(photo to IntSize(96, 96)), slot.requests)
            loaded.recycle()
            initial.recycle()
        }
    }

    private class Portraits : ImageSlot {
        val ready = mutableStateOf(false)
        val requests = mutableSetOf<Pair<AssetRef, IntSize>>()
        private val portrait =
            Bitmap
                .createBitmap(
                    96,
                    96,
                    Bitmap.Config.ARGB_8888,
                ).apply { eraseColor(Color.Blue.toArgb()) }
                .asImageBitmap()

        @Composable
        @Suppress("ktlint:standard:function-naming") // Name from the public ImageSlot.
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) {
            SideEffect { requests += asset.ref to sizePx }
            if (ready.value) androidx.compose.foundation.Image(portrait, contentDescription, modifier)
        }

        override fun prefetch(
            asset: AssetRef,
            sizePx: IntSize,
        ) = error("Unexpected prefetch")
    }
}
