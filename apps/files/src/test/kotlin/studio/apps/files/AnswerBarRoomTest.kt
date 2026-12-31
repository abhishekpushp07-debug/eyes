package studio.apps.files

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View.MeasureSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.calls.CallActions
import studio.apps.files.calls.FoldedPaper
import studio.apps.files.calls.callRows
import studio.apps.files.calls.savedCalls
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.apps.files.log.nightBook
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.apps.files.calls.words as callWords

/** The lowest phone, the largest letters, words twice as long as ours: the paper scrolls, and what leads on stays in sight. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
internal class AnswerBarRoomTest {
    private val ours = Lexicon.layered(Words.of("en"), callWords)
    private val long = Lexicon(ours.snapshot().mapValues { (_, line) -> "$line $line" })
    private var words = ours
    private val frames = ViewFrames()
    private val rows =
        listOf("22:00", "23:00", "00:00", "01:00", "03:00", "06:00")
            .map { hour ->
                val time = checkNotNull(StoryClock.parse(hour).getOrNull())
                LogEntry(time, "Quiet. Nobody all night at the gate", persistentListOf("P. Moor"))
            }.toPersistentList()
    private val heads = persistentListOf("Time", "Entry", "By")
    private val stretch = Target.Time(StoryClock(ELEVEN), StoryClock(0))

    @Test
    fun aSpaceOfTheBookIsHandedInWhereverHeCanSeeIt() =
        handsIn(
            stretch,
            { it.spoken().startsWith("Between 23:00") },
        ) { nightBook(BOOK, rows, heads, LogAnswers(gap = it)) }

    @Test
    fun aLineOfTheBookIsHandedInWhereverHeCanSeeIt() =
        handsIn(LogRowTarget(BOOK, 2), { "23:00" in it.spoken() && it.press() != null }) {
            nightBook(BOOK, rows, heads, LogAnswers(row = it))
        }

    @Test
    fun aStretchOfThePrintedPageIsHandedInWhereverHeCanSeeIt() =
        handsIn(stretch) { logScreen(BOOK, rows, LogFace(heads.removingAt(2), initialRow = 2), LogAnswers(gap = it)) }

    @Test
    fun aCallIsHandedInWhereverHeCanSeeIt() =
        handsIn(savedCalls.target(2)) { take ->
            val paper = remember { FoldedPaper(savedCalls).apply { hold(2) } }
            callRows(paper, persistentSetOf(), CallActions(answer = take))
        }

    /** What he took is plain to see on the page: both lines are bold, and the bracket comes out of his finger. */
    @Test
    fun theSpaceHeTookIsSeenOnTheBook() =
        show(large = false, { nightBook(BOOK, rows, heads, LogAnswers(gap = {})) }) {
            val finger = nodes().first { it.spoken().startsWith("Between 23:00") }.boundsInRoot.center
            assertEquals(emptySet(), bold())
            ViewHand(this).tap(finger)
            nodes()
            assertEquals(setOf("23:00", "00:00"), bold())
            val page = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
            val stroke = (0 until finger.y.toInt() + 60).filter { Color.luminance(page.getPixel(BRACKET, it)) < 0.5f }
            assertTrue(finger.y.toInt() in stroke.first()..stroke.last(), "$finger, and the bracket at $stroke")
        }

    private fun ComposeView.bold(): Set<String> {
        val all = (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(false)
        val hours = all.filter { it.spoken().length == "23:00".length }
        return hours.filter { it.weight() == FontWeight.Bold }.map { it.spoken() }.toSet()
    }

    private fun SemanticsNode.weight(): FontWeight? {
        val laid = mutableListOf<TextLayoutResult>()
        assertTrue(checkNotNull(config[SemanticsActions.GetTextLayoutResult].action).invoke(laid))
        return laid
            .single()
            .layoutInput.style.fontWeight
    }

    private fun handsIn(
        thing: Target,
        press: ((SemanticsNode) -> Boolean)? = null,
        page: @Composable ((Target) -> Unit) -> Unit,
    ) {
        for (large in listOf(false, true)) {
            val taken = mutableListOf<Target>()
            val take: (Target) -> Unit = { taken += it }
            show(large, { page(take) }) {
                val hand = ViewHand(this)
                if (press != null) hand.tap(nodes().first(press).boundsInRoot.center)
                hand.tap(inSight(LexKeys.EVIDENCE_USE).boundsInRoot.center)
                nodes()
                frames.advance(CONFIRM_MS)
                hand.tap(inSight(LexKeys.DECISION_CONFIRM).boundsInRoot.center)
                nodes()
            }
            assertEquals(listOf(thing), taken)
        }
    }

    /** Whole, large enough for a finger, and beside it the paper has room for a line. */
    private fun ComposeView.inSight(key: String): SemanticsNode {
        val all = nodes()
        val phone = all.single { it.config.getOrNull(SemanticsProperties.TestTag) == PHONE }.boundsInRoot
        val button = all.single { words.text(key) == it.spoken() }
        val at = button.boundsInRoot
        val papers =
            all
                .filter {
                    SemanticsActions.ScrollBy in it.config && it.spoken().isEmpty()
                }.map { it.boundsInRoot }
        assertTrue(
            at.isWithin(phone) && at.height >= TOUCH && at.height >= button.size.height - 1,
            "$key $at in $phone",
        )
        assertTrue(papers.any { it.height >= LINE && !it.overlaps(at) }, "$key at $at leaves the paper $papers")
        return button
    }

    private fun Rect.isWithin(outer: Rect) =
        left >= outer.left && top >= outer.top && right <= outer.right && bottom <= outer.bottom

    private fun show(
        large: Boolean,
        page: @Composable () -> Unit,
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        words = if (large) long else ours
        val letters = Density(1f, if (large) 2f else 1f)
        view.setContent {
            CompositionLocalProvider(LocalStudioLexicon provides words, LocalDensity provides letters) {
                StudioTheme(dark = false) {
                    Box(Modifier.requiredSize(WIDTH.dp, HEIGHT.dp).testTag(PHONE)) { page() }
                }
            }
        }
        view.play()
    }

    private fun SemanticsNode.press() = config.getOrNull(SemanticsActions.OnClick)?.action

    private fun SemanticsNode.spoken(): String =
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        val root = { getChildAt(0) as RootForTest }
        repeat(FRAMES) {
            frames.advance(FRAME_MS)
            val exactly = { size: Int -> MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY) }
            measure(exactly(WIDTH), exactly(HEIGHT))
            layout(0, 0, WIDTH, HEIGHT)
            root().measureAndLayoutForTest()
        }
        return root().semanticsOwner.getAllSemanticsNodes(true)
    }

    private companion object {
        val BOOK = AssetId("gate-book")
        const val PHONE = "phone"

        /** Where the bracket stands in the margin. */
        const val BRACKET = 12
        const val WIDTH = 360
        const val HEIGHT = 568
        const val TOUCH = 48f
        const val LINE = 96f
        const val ELEVEN = 23 * 60
        const val FRAMES = 3
        const val FRAME_MS = 16L
        const val CONFIRM_MS = 400L
    }
}
