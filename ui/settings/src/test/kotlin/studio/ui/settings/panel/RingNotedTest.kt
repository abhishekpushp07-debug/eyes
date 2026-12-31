package studio.ui.settings.panel

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.panel.PanelLine
import studio.script.model.Words
import studio.script.model.words.P57Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals

/** The desk writes on another thread, and a cheap phone needs its time for it. "Noted" is said when it is true. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
@Suppress("MagicNumber") // One line of a story that does not exist.
internal class RingNotedTest {
    private val here = PanelLine(season = 1, episode = 2, line = 40, edition = 1)
    private val words = Words.of("en")

    @Test
    fun theRingClosesWhenTheTapLiesOnTheDisk() {
        val state = LostMeState({ here }, { _, _ -> }) { _, _ -> }
        var held: PanelLine? by mutableStateOf(null)
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                CompositionLocalProvider(LocalStudioLexicon provides words) {
                    StudioTheme { LostMe(state, held = held) }
                }
            }

            /** What the ring says, and whether the card stands below it. Its head says "noted" as well. */
            fun says(): Pair<String, Boolean> {
                val nodes = view.nodes { frames.advance(FRAMES_MS) }
                val ring = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }.single()
                return ring to nodes.any { words.text(P57Words.LOST_ASK) in it.texts() }
            }
            val ready = words.text(P57Words.LOST_READY) to false
            assertEquals(ready, says())
            state.tap()
            assertEquals(ready, says(), "the disk has not answered yet")
            held = here.copy(line = 1)
            assertEquals(ready, says(), "that is the tap before this one")
            held = here
            assertEquals(words.text(P57Words.LOST_NOTED) to true, says())
            state.undo()
            assertEquals(ready, says())
        }
    }

    private companion object {
        const val FRAMES_MS = 400L
    }
}
