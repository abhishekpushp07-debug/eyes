package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.replyChips
import studio.kernel.AppId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Driver and rejection-path tests only. The private production episode has no substitute in this test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class E1ChatFlowTest {
    @Test
    fun semanticDriverInvokesOnlyAvailableControls() {
        val style = sampleComposer(false)
        val state = mutableStateOf<ComposerState>(ComposerState.Ready("Sample"))
        val pressed = mutableListOf<String>()
        val options = listOf(ReplyOption("First", "A"), ReplyOption("Second", "B", false))
        val actions = ComposerActions({ pressed.add("send") }, true)
        withConversation(content = {
            Column {
                composer(state, sampleWords, style, actions)
                replyChips(options, style, "Options", "Disabled") { pressed.add("choice $it") }
            }
        }) { view ->
            val driver = SemanticDriver(view)
            driver.tap(sampleWords.send)
            driver.tap(options.first().label)
            assertFailsWith<IllegalStateException> { driver.tap("Second, Disabled") }
            assertEquals(listOf("send", "choice 0"), pressed)
            assertEquals(2, driver.actions)
        }
    }

    @Test
    fun comparatorRejectsMissingEvidenceBadgeDriftAndDifferentWorlds() {
        val point = UiCheckpoint(ThreadId("fixture"), emptyList(), BottomKind.COMPOSER, StoryClock(10), emptyMap())
        val trace = EpisodeProof(List(10) { point }, "synthetic", 40, 97)
        val wrong =
            listOf(
                trace.copy(checkpoints = emptyList()),
                trace.copy(checkpoints = trace.checkpoints.dropLast(1) + point.copy(clock = StoryClock(11))),
                trace.copy(
                    checkpoints = trace.checkpoints.dropLast(1) + point.copy(badges = mapOf(AppId("chat") to 1)),
                ),
                trace.copy(worldHash = "different"),
                trace.copy(journalSize = 39),
                trace.copy(lastLine = 96),
            )
        for (bad in wrong) assertFailsWith<IllegalStateException> { compareEpisode(trace, bad, 40, 1000) }
    }
}
