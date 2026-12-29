package studio.apps.chat

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.runtime.Composable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.chat.watch.watched
import studio.apps.chat.watch.watcherScreen
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertTrue

@Suppress("MagicNumber") // A narrow phone in dp and places in a story of ten ops.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WatcherShotsTest {
    private val quiet = ShotConfig(360, 640)
    private val every =
        listOf(1f, ShotConfig.ACCESSIBLE_FONT).flatMap { scale ->
            listOf(false, true).map { quiet.copy(dark = it, fontScale = scale) }
        }

    private fun WatchedConversation.page(
        name: String,
        sizes: List<ShotConfig>,
    ) = given().use { time ->
        val host = InstalledChat(time.director, title, pack).host
        val row = pill(time)
        val page =
            checkNotNull(
                time.director.state.value
                    .watched(row.seq, WatchedConversation.LINE),
            )
        for (size in sizes) shot(name, size, WatchedConversation.LINE) { watcherScreen(host, page) {} }
    }

    /** The ticks and the words in the composer come with the second frame, so a picture waits until the page stands. */
    private fun shot(
        name: String,
        size: ShotConfig,
        last: String,
        content: @Composable () -> Unit,
    ) {
        lateinit var frame: Bitmap
        withConversation(ChatViewport(size.widthDp, size.heightDp, size.fontScale), {
            StudioTheme(dark = size.dark, reduceMotion = true, content = content)
        }) { view ->
            view.settleChat(SETTLE_FRAMES)
            view.layoutChat()
            val said = view.chatNodes().mapNotNull { it.chatLabel() } + view.chatTexts()
            assertTrue(said.any { last in it }, "$name stands: $said")
            frame = view.captureChat()
        }
        frame.captureInstalled(name, size)
    }

    @Test
    fun halfRead() = WatchedConversation().page("watcher-half", every)

    @Test
    fun noneRead() = WatchedConversation(from = 6, until = null).page("watcher-none", every.take(2))

    @Test
    fun allRead() = WatchedConversation(until = null).page("watcher-all", every.take(2))

    @Test
    fun halfReadWithStrongLetters() {
        val settings = RuntimeEnvironment.getApplication().contentResolver
        Settings.Secure.putInt(settings, "high_text_contrast_enabled", 1)
        WatchedConversation().page("watcher-lined", every.take(2))
    }

    /** The chat it stands in, with the row that can be opened. */
    @Test
    fun theRowThatGivesItAway() {
        val conversation = WatchedConversation()
        conversation.given().use { time ->
            val phone = InstalledChat(time.director, conversation.title, conversation.pack)
            val plugin = ChatPlugins.forTitle(conversation.title).single { it.kind == "chat" }
            for (size in every) shot("watcher-row", size, "Shut it.") { plugin.Screen(conversation.route, phone.host) }
        }
    }

    private companion object {
        const val SETTLE_FRAMES = 40
    }
}
