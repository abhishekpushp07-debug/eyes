@file:Suppress("MagicNumber") // Pixels and milliseconds.

package studio.surfaces.search

import android.view.View.MeasureSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.search.PhoneSearch
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.SeasonId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.surfaces.label
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Beside large letters the button of a found message stands under its line. A finger has to reach it there too, for the last
 * line of a long list as well, and then the yes. Nothing here presses a button that is not on the glass.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class FoundButtonTest : ConversationFixture() {
    private val frames = ViewFrames()
    private var use = ""
    private var yes = ""

    @Test
    fun theFirstAndTheLastLineOfALongListAreAnsweredByAFinger() {
        for (letters in LETTERS) {
            for (last in listOf(
                false,
                true,
            )) {
                assertEquals(listOf(true), answered(letters, last), "$letters, last: $last")
            }
        }
    }

    @Config(qualifiers = "w360dp-h568dp-mdpi")
    @Test
    fun onTheSmallestPhoneToo() = theFirstAndTheLastLineOfALongListAreAnsweredByAFinger()

    private fun answered(
        letters: Float,
        last: Boolean,
    ): List<Boolean> {
        val given = mutableListOf<Boolean>()
        RuntimeEnvironment.setFontScale(letters)
        try {
            evening().use { run -> given.search(run, "$letters") { reach(last) } }
        } finally {
            RuntimeEnvironment.setFontScale(PLAIN)
        }
        return given
    }

    private fun evening(): VirtualDirector<TitleSession, SessionState> {
        val title = title()
        val header = PackHeader(title.manifest.id, SeasonId("s"), 1, "", date, "")
        val option = OptionDef("B", targets = listOf(Target.Message(chat.id, TERM)))
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "A", null, listOf(option))
        val said = List(MANY) { Op.Say(sender.id, Body.Text("$TERM ${it + 1} $LONG"), at) }
        return playing(
            title,
            EpisodePack(header, listOf(Op.Enter(context)) + said + Op.Ask(0) + Op.Lock("", true), listOf(ask)),
        )
    }

    private fun MutableList<Boolean>.search(
        run: VirtualDirector<TitleSession, SessionState>,
        where: String,
        play: ComposeView.() -> Unit,
    ) {
        val page =
            SearchResults(
                run.director,
                SearchSurface {
                    _,
                    _,
                    ->
                    error("A touch on the button is none on the line: $where")
                },
            )
        PhoneSearch(run.director, title()).use { index ->
            val answer = SearchAnswer({ error("Unexpected miss at $where") }, ::add)
            val actions = SearchActions(index, EmptyCoroutineContext, {}, persistentListOf(), answer)
            frames.mount { view ->
                view.setContent {
                    StudioTheme(dark = false, reduceMotion = true) {
                        use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                        yes = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                        searchLayer(minimized = false, overChat = false, minimize = {}) {
                            Column { ConversationSearch(page, SearchScope(), actions, TextFieldState(TERM)) }
                        }
                    }
                }
                view.play()
                run.advanceUntilIdle()
            }
        }
        page.close()
    }

    /** Draws the list up until it stays where it is, touches the button of the line at that end, and then the yes. */
    private fun ComposeView.reach(last: Boolean) {
        val hand = ViewHand(this)
        var before: Any? = null
        while (last && before != lines().map { it.boundsInRoot }) {
            before = lines().map { it.boundsInRoot }
            val list = nodes().single { it.tag() == "search.results" }.boundsInRoot
            hand.down(Offset(list.center.x, list.bottom - EDGE))
            hand.moves(Offset(list.center.x, list.top + EDGE))
            frames.advance(REST_MS)
            hand.up()
            frames.advance(REST_MS)
        }
        val line = lines().let { if (last) it.last() else it.first() }
        assertEquals("search.result.${if (last) MANY else 1}", line.tag())
        hand.tap(whole(use).single { it.isOf(line.boundsInRoot) }.center)
        frames.advance(REST_MS)
        hand.tap(whole(yes).single().center)
        frames.advance(REST_MS)
    }

    private fun ComposeView.lines() = nodes().filter { it.tag().orEmpty().startsWith("search.result.") }

    /** Beside its line, or right under it. */
    private fun Rect.isOf(line: Rect) = center.y in line.top..line.bottom || abs(top - line.bottom) < EDGE

    /** What stands on the glass with its whole face, large enough for a finger. */
    private fun ComposeView.whole(label: String): List<Rect> {
        val named = nodes().filter { it.label == label }
        val glass = Rect(0f, 0f, width.toFloat(), height.toFloat())
        val found =
            named
                .filter { it.boundsInRoot.height + 1 >= it.size.height && it.boundsInRoot.width + 1 >= it.size.width }
                .map { it.boundsInRoot }
                .filter { it.height >= TARGET && it.width >= TARGET && it.intersect(glass) == it }
        assertTrue(found.isNotEmpty(), "'$label' stands whole on the glass: ${named.map { it.boundsInRoot }} in $glass")
        return found
    }

    private fun SemanticsNode.tag() = config.getOrNull(SemanticsProperties.TestTag)

    private fun ComposeView.nodes(): List<SemanticsNode> {
        frames.advance(SETTLE_MS)
        val glass = resources.displayMetrics
        measure(exactly(glass.widthPixels), exactly(glass.heightPixels))
        layout(0, 0, glass.widthPixels, glass.heightPixels)
        val root = getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(true)
    }

    private fun exactly(pixels: Int) = MeasureSpec.makeMeasureSpec(pixels, MeasureSpec.EXACTLY)

    private companion object {
        const val PLAIN = 1f
        val LETTERS = listOf(PLAIN, 1.5f, 2f)
        const val MANY = 12
        const val TARGET = 48f
        const val EDGE = 6f
        const val SETTLE_MS = 160L
        const val REST_MS = 800L
        const val LONG = "and then he wrote about the whole long way home and what he had seen there on the bridge"
    }
}
