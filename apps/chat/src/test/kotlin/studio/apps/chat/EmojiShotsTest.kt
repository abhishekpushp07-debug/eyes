package studio.apps.chat

import studio.apps.chat.timeline.Emoji
import studio.apps.chat.timeline.EmojiStyle
import java.util.concurrent.Executor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Typography and invocation counts are explicit screenshot fixture inputs.
@Suppress("MagicNumber")
class EmojiShotsTest {
    @Test
    fun complexClustersAreSizedAsOneAndOnlyOneLoadIsScheduled() {
        val work = mutableListOf<Runnable>()
        var loads = 0
        val policy = Emoji(Executor { work.add(it) }) { loads++ }
        val normal = EmojiStyle(16f, 22f, true)
        assertSame(normal, policy.style("123", normal))
        assertTrue(work.isEmpty())
        for (text in listOf("🧑🏽‍💻", "☀️🇮🇳", "🙂🙂🙂")) {
            assertEquals(EmojiStyle(34f, 34f, false), policy.style(text, normal))
        }
        for (text in listOf("🙂🙂🙂🙂", "x\n🙂\ny", "🙂 ", "")) {
            assertSame(normal, policy.style(text, normal))
        }
        assertEquals(0, loads)
        work.single().run()
        assertEquals(1, loads)
    }

    @Test
    fun unavailableProviderDoesNotChangeText() {
        val policy = Emoji(Executor { it.run() }) { throw SecurityException("Provider unavailable") }
        val normal = EmojiStyle(16f, 22f, true)
        assertSame(normal, policy.style("Key 1️⃣", normal))
    }
}
