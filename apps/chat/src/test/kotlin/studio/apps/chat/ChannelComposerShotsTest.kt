package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.TwoButtons
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.studioComposerStyle
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

private const val WIDTH = 360
private const val HEIGHT = 640
private const val ANOTHER = "Send another way, 2 more"

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChannelComposerShotsTest {
    private val long =
        "The spare key is under the third pot on the jetty, beside the dead lemon tree. Take the last tram."

    /** The first row of each pair is an ordinary message that waits to be sent, the second can go more than one way. */
    @Test
    fun wordsWithMoreThanOneWay() =
        capture("channel-composer") { words ->
            val ready = mutableStateOf(ComposerState.Ready(words))
            composer(ready, sampleWords, studioComposerStyle(), ComposerActions({}, true))
            two(ready.value)
        }

    /** Somebody reads along. The first of each pair has stopped at a third, the second was read before the sign came. */
    @Test
    fun wordsThatHaveStopped() =
        capture("channel-stopped") { words ->
            two(ComposerState.Composing(words, "The spare key".length, whole = true))
            two(ComposerState.Composing(words, words.length, whole = true))
        }

    @Composable
    private fun two(state: ComposerState) {
        val actions = TwoButtons({}, true, ANOTHER) {}
        composer(remember(state) { mutableStateOf(state) }, sampleWords, studioComposerStyle(), actions)
    }

    private fun capture(
        name: String,
        pair: @Composable (String) -> Unit,
    ) {
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                Shot.capture(name, ShotConfig(WIDTH, HEIGHT, dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        Column(
                            Modifier.fillMaxSize().background(Studio.colors.surface0),
                            Arrangement.spacedBy(Studio.dimens.space16),
                        ) {
                            for (words in listOf(ChannelFixture.WORDS, long)) pair(words)
                        }
                    }
                }
            }
        }
    }
}
