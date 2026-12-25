package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.QuestionBar
import studio.ui.phone.shell.questionFrame
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class QuestionBarShotsTest {
    @Test
    fun homeConversationAndExpandedPrompt() {
        for (dark in listOf(false, true)) {
            draw("home", dark)
            draw("conversation", dark)
            draw("expanded", dark)
        }
    }

    private fun draw(
        destination: String,
        dark: Boolean,
    ) {
        val ask =
            QuestionBar.visible(
                "When did the call end?\nSelect the message sent immediately after it.",
                "search",
                false,
            )
        Shot.capture("question-$destination", ShotConfig.PhoneTall.copy(dark = dark)) {
            StudioTheme(dark = dark) {
                questionFrame(ask, initiallyExpanded = destination == "expanded") {
                    Column(
                        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16),
                        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
                    ) {
                        if (destination == "home") {
                            Text("12:16", style = Studio.type.title)
                            Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space24)) {
                                for (icon in listOf(Icons.Phone, Icons.Folder, Icons.Camera)) {
                                    Icon(icon, null, Modifier.size(Studio.dimens.space32), Studio.colors.accent)
                                }
                            }
                        } else {
                            Text("Dispatch", style = Studio.type.title)
                            Text(
                                "I’m back at the desk.",
                                Modifier.background(Studio.colors.bubbleIn).padding(Studio.dimens.space12),
                            )
                        }
                    }
                }
            }
        }
    }
}
