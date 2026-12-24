package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.Receipts
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.media.rememberPhotoTicks
import studio.apps.chat.timeline.ThreadTicks
import studio.engine.director.DirectorState
import studio.engine.director.Receipt
import studio.kernel.StoryInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Single synthetic photo with a one-message reveal boundary.
class PhotoLateReceiptTest {
    private val id = 1L
    private val sent = StoryInstant(50)
    private val shown = DirectorState(locked = false, revealed = 1, receipts = persistentMapOf(1 to Receipt.SENT))
    private val hidden = shown.copy(revealed = 0)
    private lateinit var scope: CoroutineScope
    private var draws = 0

    @Test
    fun lateRegistrationReplacesTheStoredStampWithTheSameTickAsAnEarlyMount() {
        val owner = Receipts(ThreadTicks(), shown)
        verify(owner) { owner.sent(id, sent) }
    }

    @Test
    fun lateDirectorStatusArrivesWithoutRemountingThePhotograph() {
        val owner = Receipts(ThreadTicks(), hidden)
        owner.sent(id, sent)
        verify(owner) { scope.launch { owner.update(shown) } }
    }

    private fun verify(
        owner: Receipts,
        publish: () -> Unit,
    ) {
        val expected = registeredFrame()
        withConversation(content = { picture(owner) }) { view ->
            assertTrue("12.30 Stored" in view.mediaLabels())
            val before = view.captureChat()
            val mounted = draws
            publish()
            view.layoutChat()
            assertTrue("12.30" in view.mediaLabels())
            assertFalse("12.30 Stored" in view.mediaLabels())
            assertNull(owner.attach(id))
            val live = view.captureChat()
            assertFalse(live.sameAs(before))
            assertTrue(live.sameAs(expected))
            scope.launch { owner.update(hidden) }
            view.layoutChat()
            assertTrue(before.sameAs(view.captureChat()))
            assertTrue("12.30 Stored" in view.mediaLabels())
            scope.launch { owner.update(shown) }
            view.layoutChat()
            assertTrue(expected.sameAs(view.captureChat()))
            assertEquals(mounted, draws)
        }
        assertTrue(assertNotNull(owner.attach(id)).hasReceipt)
        owner.detach(id)
    }

    private fun registeredFrame(): Bitmap {
        val owner = Receipts(ThreadTicks(), shown)
        owner.sent(id, sent)
        lateinit var frame: Bitmap
        withConversation(content = { picture(owner) }) { view ->
            assertTrue("12.30" in view.mediaLabels())
            frame = view.captureChat()
        }
        return frame
    }

    @Composable
    private fun picture(owner: Receipts) {
        scope = rememberCoroutineScope()
        val ticks = rememberPhotoTicks(owner, id, outgoing = true)
        val bubble = PhotoBubble("12.30", true, receipt = "Stored")
        photoBubbleView(bubble, DpSize(240.dp, 180.dp), PhotoActions({}, {}, ticks)) {
            SideEffect { draws++ }
            Box(Modifier.fillMaxSize())
        }
    }
}
