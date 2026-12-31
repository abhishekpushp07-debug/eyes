package studio.apps.casefile

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View.MeasureSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals

/** 360 by 568, letters of 2.0 and every word of the story twice: nothing is cut off, and every control takes a thumb. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Pixels of the small glass.
internal class CaseFileSmallGlassTest {
    private val file = PagesSample.file.twice()

    @Test
    fun theFirstPageHasRoom() {
        val state = CaseFileState()
        state.show(file)
        whole("first") { TonightPage(state.page.value, PageHands(), EveningSample.pictures) }
        state.choose(EveningSample.tarn)
        whole("face") { TonightPage(state.page.value, PageHands(), EveningSample.pictures) }
    }

    @Test
    fun aPaperAFactAndTheSearchHaveRoom() {
        whole("paper") { ExhibitPage(file, file.exhibits.first(), LeafHands(), null) }
        whole("fact") { FactPage(file, file.proved.single(), LeafHands()) }
        whole("search") { SearchPage(CaseSearch(file), SearchPlace(), LeafHands()) }
    }

    /** What does not fit on the glass may be scrolled to, but no line that stands there ends in the middle. */
    private fun whole(
        name: String,
        content: @Composable () -> Unit,
    ) = ViewFrames().run {
        mount { view ->
            view.setContent {
                StudioTheme(dark = true, reduceMotion = true) {
                    val large = Density(LocalDensity.current.density, TWICE)
                    CompositionLocalProvider(
                        LocalStudioLexicon provides Words.of("en"),
                        LocalDensity provides large,
                        content = content,
                    )
                }
            }
            repeat(PASSES) {
                advance(SETTLE)
                view.measure(exactly(NARROW), exactly(SHORT))
                view.layout(EveningSample.NONE, EveningSample.NONE, NARROW, SHORT)
            }
            val nodes = view.nodes()
            assertEquals(emptyList(), nodes.filter { it.isCut() }.map { it.words() }, "$name: words are cut off")
            val small = nodes.filter { SemanticsActions.OnClick in it.config && it.isSmall() }
            assertEquals(emptyList(), small.map { "${it.words()} ${it.size}" }, "$name: too small for a thumb")
        }
    }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        val root = getChildAt(EveningSample.NONE) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
    }

    /** A folded day shows two lines and no more, and that is meant so. */
    private fun SemanticsNode.isCut(): Boolean =
        layout()?.run { hasVisualOverflow && layoutInput.maxLines > FOLDED } == true

    private fun SemanticsNode.layout(): TextLayoutResult? {
        val found = mutableListOf<TextLayoutResult>()
        if (SemanticsActions.GetTextLayoutResult !in config) return null
        config[SemanticsActions.GetTextLayoutResult].action?.run { invoke(found) }
        return found.firstOrNull()
    }

    private fun SemanticsNode.words(): String =
        layout()
            ?.layoutInput
            ?.text
            ?.text
            .orEmpty()

    private fun SemanticsNode.isSmall() = size.width < THUMB || size.height < THUMB

    private fun CaseFile.twice(): CaseFile =
        copy(
            days = days.map { it.copy(moments = it.moments.map(::twice).toPersistentList()) }.toPersistentList(),
            exhibits = exhibits.map { it.copy(title = twice(it.title), words = twice(it.words)) }.toPersistentList(),
            proved = proved.map { it.copy(answer = twice(it.answer)) }.toPersistentList(),
            open = open.map { it.copy(words = twice(it.words)) }.toPersistentList(),
        )

    private fun twice(moment: CaseFile.Moment) = moment.copy(words = twice(moment.words))

    private fun twice(answer: CaseFile.Answer) = answer.copy(asked = twice(answer.asked), said = twice(answer.said))

    private fun twice(words: String) = "$words $words"

    private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)

    private companion object {
        const val NARROW = 360
        const val SHORT = 568
        const val TWICE = 2f
        const val PASSES = 2
        const val SETTLE = 400L
        const val FOLDED = 2
        const val THUMB = 48
    }
}
