package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.NarrationProgress
import studio.apps.chat.timeline.narrationRow
import studio.apps.chat.timeline.storyAction
import studio.ui.phone.scene.narrationCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class NarrationRowsShotsTest {
    @Test
    fun onlyReleasedBeatsReachTheCardAndHistoryIsInert() {
        val first = NarrationProgress(listOf("One"), hasNextBeat = true, history = false)
        val all = NarrationProgress(listOf("One", "Two", "Three"), hasNextBeat = false, history = true)
        val row = mutableStateOf(first)
        var observed: Pair<List<String>, Boolean>? = null
        withConversation(content = {
            Column {
                BasicText("Before")
                narrationRow(row.value, "Continue", { error("No tap dispatched") }) { beats, next ->
                    observed = beats to next
                    narrationCard(beats, TextStyle.Default, Color.White, Color.Gray)
                }
                storyAction("Action", TextStyle.Default)
                BasicText("After")
            }
        }) { view ->
            assertEquals(first.revealed to true, observed)
            row.value = all
            view.layoutChat()
            assertEquals(all.revealed to false, observed)
            assertFalse(first.copy(history = true).canHurry)
        }
    }
}
