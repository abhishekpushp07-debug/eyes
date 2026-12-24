package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.composer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Five composing states, measured at mdpi in each test palette.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ComposerShotsTest {
    @Test
    fun fiveLinesCapGrowthInBothPalettes() {
        val text = "A synthetic line ".repeat(12)
        val rows =
            listOf(
                ComposerState.Idle,
                ComposerState.Composing(text, 10),
                ComposerState.Composing(text, 60),
                ComposerState.Ready("Short"),
                ComposerState.Ready("1\n2\n3\n4\n5"),
                ComposerState.Ready("1\n2\n3\n4\n5\n6"),
            )
        for (dark in listOf(false, true)) {
            val style = sampleComposer(dark)
            val current = mutableStateOf(rows.first())
            val actions = ComposerActions({}, true)
            var height = 0
            withConversation(content = {
                Box { composer(current, sampleWords, style, actions, Modifier.onSizeChanged { height = it.height }) }
            }) { view ->
                val heights =
                    rows.map {
                        current.value = it
                        view.layoutChat()
                        height
                    }
                assertTrue(heights.first() >= 48)
                assertEquals(heights.last(), heights[4])
                assertTrue(heights[4] > heights[3])
            }
        }
    }
}
