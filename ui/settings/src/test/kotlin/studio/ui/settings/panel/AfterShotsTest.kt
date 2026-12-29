package studio.ui.settings.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.PanelLine
import studio.panel.PanelReply
import studio.script.model.Words
import studio.script.model.words.P57AfterWords
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.matrix
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
@Suppress("MagicNumber") // Fixed sample screens.
internal class AfterShotsTest {
    private val reply =
        PanelReply(
            PanelLine(season = 1, episode = 2, line = 40, edition = 1),
            clock = "21:14",
            text = "The hint now says what the pin is for.",
        )

    /** The cards as they follow each other, each in another language, the last one with words he lets go. */
    private fun cards(): List<Pair<String, AfterState>> {
        fun from(card: Int) =
            AfterState(AfterQuestion.entries, { _, _ -> }) { _, _ -> }.apply {
                if (card > 0) choose(AfterAnswer.YES)
                if (card > 1) choose(AfterAnswer.PACE)
            }
        val written = from(2)
        written.words.setTextAndPlaceCursorAtEnd("The letter under the stairs.")
        written.ticked = true
        return listOf("hi-Latn" to from(0), "hi" to from(1), "hi-Latn" to from(2), "en" to written)
    }

    @Test
    fun threeQuestionsAndTheReply() {
        Shot.matrix("after", scales = listOf(1f, 1.5f), devices = listOf(ShotConfig(5 * 360, 760))) {
            Row {
                for ((tag, state) in cards()) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of(tag)) {
                        Box(Modifier.width(360.dp).fillMaxHeight()) { AfterEpisode(state) }
                    }
                }
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    val ground = Modifier.background(Studio.colors.surface0).padding(Studio.dimens.space16)
                    Box(ground.fillMaxSize(), Alignment.Center) { Reply(ReplyState(listOf(reply)) {}) }
                }
            }
        }
    }

    @Test
    fun aReplyCountsAsReadWhenItStandsOnTheScreen() {
        val read = mutableListOf<PanelReply>()
        val state = ReplyState(listOf(reply, reply.copy(clock = "22:00")), read::add)
        val words = Words.of("en")
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme { CompositionLocalProvider(LocalStudioLexicon provides words) { Reply(state) } }
            }
            val stops = view.nodes { frames.advance(32) }
            assertEquals(listOf(reply), read)
            val card = listOf("Day 2, 21:14", words.text(P57AfterWords.REPLY_CHANGED), reply.text)
            assertEquals(
                card,
                stops.single { SemanticsProperties.Heading in it.config }.texts(),
                "one stop says it all",
            )
            assertEquals(
                true,
                stops
                    .single { it.isButton }
                    .config[SemanticsActions.OnClick]
                    .action
                    ?.invoke(),
            )
            view.nodes { frames.advance(32) }
            assertEquals(listOf("21:14", "22:00"), read.map { it.clock })
        }
    }
}
