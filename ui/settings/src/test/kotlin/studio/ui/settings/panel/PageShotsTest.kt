package studio.ui.settings.panel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.panel.PanelYes
import studio.script.model.Words
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.matrix
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
@Suppress("MagicNumber") // Fixed sample screens.
internal class PageShotsTest {
    private val empty = SamplePage.empty
    private val full = SamplePage.full

    private fun asked() = PageState(NoActions).apply { askToLeave() }

    @Test
    fun emptyFullStoppedAndAfterLeaving() {
        val stopped = full.copy(yes = PanelYes(promise = WORDING), records = full.records.take(1), words = emptyList())
        val screens =
            listOf(
                Triple("hi-Latn", empty, PageState(NoActions)),
                Triple("en", full, asked()),
                Triple("hi", stopped, PageState(NoActions).apply { askToLeave(byPromise = true) }),
                Triple("hi-Latn", empty, asked().apply { leave() }),
            )
        Shot.matrix("page", scales = listOf(1.5f), devices = listOf(ShotConfig(4 * 360, 2700))) {
            Row {
                for ((tag, page, state) in screens) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of(tag)) {
                        Box(Modifier.width(360.dp).fillMaxHeight()) { YourPage(page, state) {} }
                    }
                }
            }
        }
    }

    @Test
    fun aSwitchWorksAtOnceAndTakingThePromiseBackIsLeaving() {
        val words = Words.of("en")
        var page by mutableStateOf(full)
        val state =
            PageState(
                object : PageActions by NoActions {
                    override fun agree(yes: PanelYes) {
                        page = page.copy(yes = yes)
                    }
                },
            )
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme { CompositionLocalProvider(LocalStudioLexicon provides words) { YourPage(page, state) {} } }
            }

            fun stops() = view.nodes(height = 2400) { frames.advance(32) }

            fun press(key: String) {
                val stop = stops().single { it.isButton && words.text(key) in it.texts() }
                assertEquals(true, stop.config[SemanticsActions.OnClick].action?.invoke())
            }

            fun shows(key: String) = stops().any { words.text(key) in it.texts() }

            val row = listOf("4 Oct 2024 · Day 2, line 61", "This lost you. Who is this?")
            assertEquals(1, stops().count { it.texts() == row }, "one stop for one record")
            assertEquals(
                3,
                stops().count {
                    SemanticsProperties.ToggleableState in it.config &&
                        it.texts().first() in yeses(words)
                },
            )
            assertEquals(false, shows(P57PageWords.PAGE_STOPPED))
            press(P57Words.YES_COUNTS)
            assertEquals(null to WORDING, page.yes.counts to page.yes.promise)
            assertEquals(true, shows(P57PageWords.PAGE_STOPPED))
            press(P57Words.YES_PROMISE)
            assertEquals(WORDING, page.yes.promise, "nothing is taken back before he was asked")
            val order = stops().flatMap { it.texts() }
            val asked = order.indexOf(words.text(P57PageWords.LEAVE_ASK))
            assertEquals(
                order.indexOf(words.text(P57Words.YES_PROMISE)) + 1,
                asked,
                "the question stands where he asked",
            )
            press(P57PageWords.LEAVE_STAY)
            assertEquals(false, shows(P57PageWords.LEAVE_ASK))
        }
    }

    private fun yeses(words: Lexicon) =
        listOf(P57Words.YES_PROMISE, P57Words.YES_COUNTS, P57PageWords.YES_ROAD).map(words::text)
}
