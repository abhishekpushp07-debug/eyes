package studio.surfaces.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.testkit.ShotConfig
import kotlin.test.assertTrue

/** Whoever needs large letters reads what he is about to say in full, before he says it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AnswerWordsTest {
    @Test
    fun theChosenPaperIsNamedInFullWithLargeLettersOnASmallPhone() {
        named(PaperSample.folded, "Small envelope", before = "Slide it in")
        named(PaperSample.torn, "Half from the coat", before = "Lay it against the tear")
    }

    private fun named(
        question: Papers.Question,
        paper: String,
        before: String,
    ) = spokenScreen({
        val large = Density(LocalDensity.current.density, ShotConfig.ACCESSIBLE_FONT)
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), LocalDensity provides large) {
            Box(Modifier.requiredWidth(ShotConfig.PhoneSmall.widthDp.dp)) { PaperSample.desk(question).paperTool() }
        }
    }) {
        nodes().last { it.clickable && paper in it.description }.activate()
        pick(before)
        advance(SETTLE)
        val drawn = mutableListOf<TextLayoutResult>()
        val name = nodes().single { it.label == paper }
        assertTrue(
            name.config
                .getOrNull(SemanticsActions.GetTextLayoutResult)
                ?.action
                ?.invoke(drawn) == true,
        )
        assertTrue(drawn.isNotEmpty() && drawn.none { it.hasVisualOverflow }, "$paper is cut off")
    }

    private companion object {
        const val SETTLE = 400L
    }
}
