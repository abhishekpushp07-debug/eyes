package studio.apps.chat

import android.provider.Settings
import androidx.compose.runtime.Composable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.chat.watch.watched
import studio.apps.chat.watch.watcherScreen
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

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
        for (size in sizes) shot(name, size) { watcherScreen(host, page) {} }
    }

    private fun shot(
        name: String,
        size: ShotConfig,
        content: @Composable () -> Unit,
    ) = Shot.capture(name, size) { StudioTheme(dark = size.dark, reduceMotion = true, content = content) }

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
            for (size in every) shot("watcher-row", size) { plugin.Screen(conversation.route, phone.host) }
        }
    }
}
