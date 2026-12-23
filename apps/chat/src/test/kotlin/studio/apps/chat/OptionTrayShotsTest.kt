package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.replyChips
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// PhoneSmall, large text, 45-word choice and a disabled retry option.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class OptionTrayShotsTest {
    @Test
    fun longChoicesUseAScrollableTrayAndLeaveTheLastMessageVisible() {
        val style = sampleComposer(false)
        val options = mutableStateOf(listOf(ReplyOption("Short", "Short")))
        var lastTop = 0f
        var lastHeight = 0f
        withConversation(ChatViewport(scale = 1.3f), content = {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomStart) {
                    Box(
                        Modifier.fillMaxWidth().height(52.dp).onGloballyPositioned {
                            lastTop = it.boundsInRoot().top
                            lastHeight = it.size.height.toFloat()
                        },
                    )
                }
                replyChips(options.value, style, "Replies", "Already said") {}
            }
        }) { view ->
            for (size in 2..4) {
                options.value =
                    List(size) { ReplyOption(if (it == 1) "word ".repeat(45) else "Option $it", "line", it != 0) }
                view.layoutChat()
                assertEquals(52f, lastHeight)
                assertTrue(
                    lastTop > 0f && lastTop + lastHeight <= 640f - size * 48,
                    "Top=$lastTop, height=$lastHeight, options=$size",
                )
            }
        }
    }
}
