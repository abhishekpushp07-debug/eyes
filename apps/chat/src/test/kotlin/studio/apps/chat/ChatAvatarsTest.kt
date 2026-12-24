package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChatAvatarsTest {
    @Test
    fun initialLoadsFirstAndCacheIsSizedByPixelRequest() {
        val photo = AssetId("photo")
        val request = CompletableDeferred<ImageBitmap>()
        val sizes = mutableListOf<Int>()
        val images =
            Avatars(12_000) { _, pixels ->
                sizes.add(pixels)
                request.await()
            }
        val label = sampleRow(1).label.copy(avatar = photo, title = "A")
        val other = sampleRow(2).label.copy(title = "B")
        withConversation(content = {
            Column {
                chatAvatar(label, 48.dp, images) { BasicText(it) }
                chatAvatar(other, 48.dp, images) { BasicText(it) }
            }
        }) { view ->
            assertEquals(listOf("A", "B"), view.chatTexts())
            val before = view.chatNodes().last().boundsInRoot
            request.complete(ImageBitmap(48, 48))
            view.settleChat()
            assertEquals(listOf("B"), view.chatTexts())
            assertEquals(before, view.chatNodes().last().boundsInRoot)
        }
        runBlocking {
            assertTrue(images.get(label, 48) != null)
            assertNull(images.get(label.copy(kind = ThreadKind.UNKNOWN_NUMBER), 48))
            assertTrue(images.get(label, 96) != null)
        }
        assertEquals(listOf(48, 96), sizes)
    }
}
