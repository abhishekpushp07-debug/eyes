package studio.apps.chat

import androidx.emoji2.text.EmojiCompat
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.EmojiStyle
import studio.apps.chat.timeline.emojiLoader
import java.util.concurrent.Executor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val EXPECTED_LOADS = 1
private const val BODY_SP = 16f
private const val LINE_SP = 22f

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EmojiProviderTest {
    @Test
    fun missingSystemProviderKeepsNormalTextUsableAndNeverStartsAtLaunch() {
        val pending = mutableListOf<Runnable>()
        val renderer = emojiLoader(RuntimeEnvironment.getApplication(), Executor { pending.add(it) })
        val normal = EmojiStyle(BODY_SP, LINE_SP, true)
        assertFalse(EmojiCompat.isConfigured())
        assertSame(normal, renderer.style("Plain", normal))
        assertTrue(pending.isEmpty())
        assertSame(normal, renderer.style("Hello 🙂", normal))
        pending.single().run()
        assertFalse(EmojiCompat.isConfigured())
        assertSame(normal, renderer.style("More 🙂", normal))
        assertEquals(EXPECTED_LOADS, pending.size)
    }
}
