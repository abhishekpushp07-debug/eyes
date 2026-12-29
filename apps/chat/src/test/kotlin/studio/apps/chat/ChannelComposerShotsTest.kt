package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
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

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChannelComposerShotsTest {
    private val long =
        "The spare key is under the third pot on the jetty, beside the dead lemon tree. Take the last tram."

    /** The first row of each pair is an ordinary message that waits to be sent, the second can go more than one way. */
    @Test
    fun wordsWithMoreThanOneWay() {
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                Shot.capture("channel-composer", ShotConfig(WIDTH, HEIGHT, dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        Column(
                            Modifier.fillMaxSize().background(Studio.colors.surface0),
                            Arrangement.spacedBy(Studio.dimens.space16),
                        ) {
                            for (words in listOf(ChannelFixture.WORDS, long)) {
                                val ready = mutableStateOf(ComposerState.Ready(words))
                                val style = studioComposerStyle()
                                composer(ready, sampleWords, style, ComposerActions({}, true))
                                val two = TwoButtons({}, true, "Send another way, 2 more") {}
                                composer(ready, sampleWords, style, two)
                            }
                        }
                    }
                }
            }
        }
    }
}
