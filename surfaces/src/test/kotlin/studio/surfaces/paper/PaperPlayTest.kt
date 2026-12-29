package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** Every paper tool played as somebody plays it who cannot see the screen: by what it says and by single taps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperPlayTest {
    private val sent = mutableListOf<Target>()

    @Test
    fun thePieceIsLaidAgainstTheTearAndSaysWhereTheLightIs() =
        play(PaperSample.torn) {
            assertFalse(says("Lay it against the tear"))
            press("Half from the bin")
            assertFalse(says("Use this piece"))
            pick("Lay it against the tear")
            advance(SETTLE)
            assertFalse(state().contains("The edges meet"))
            pick("Use this piece")
            assertEquals(listOf(Target.File(AssetId("far"))), sent)

            press("Half from the coat")
            pick("Lay it against the tear")
            advance(SETTLE)
            assertTrue(state(), state().contains("The edges meet"))
            pick("Use this piece")
            assertEquals(Target.File(AssetId("near")), sent.last())
        }

    @Test
    fun theLetterIsFoldedAndPushedIntoBothEnvelopes() =
        play(PaperSample.folded) {
            creases().forEach { check(it.action()) }
            press("Small envelope")
            pick("Slide it in")
            advance(SETTLE)
            assertTrue(says("Too wide by 50 mm"))
            press("Long envelope")
            pick("Slide it in")
            advance(SETTLE)
            assertTrue(says("It goes in"))
            pick("Use this envelope")
            assertEquals(listOf(Target.File(AssetId("long"))), sent)
        }

    @Test
    fun aWordIsLaidOverABar() =
        play(PaperSample.covered) {
            assertFalse(says("Use this bar"))
            press("Covered, letters: 6")
            assertFalse(says("Use this bar"))
            pick("Weatherby")
            assertTrue(says("Weatherby is too long by 3"))
            pick("Norton")
            pick("Use this bar")
            val bar = Target.Hotspot(AssetId("receipt"), "bar-1")
            assertEquals(listOf(Target.Against(ClaimId("norton"), bar)), sent)
        }

    @Test
    fun aBarThatOnlyTheLaterCopyHasIsTheAnswerItself() =
        play(PaperSample.copies) {
            press("Covered, letters: 6")
            pick("Use this bar")
            assertEquals(listOf(Target.Hotspot(AssetId("second"), "bar-1")), sent)
        }

    @Test
    fun tooLittleIsNoMissAndEnoughIsSaidWithItsPlaces() =
        play(PaperSample.machines) {
            keep("Line gap")
            pick("One machine")
            assertTrue(says("Too little to be sure yet."))
            assertEquals(emptyList<Target>(), sent)
            keep("After a full stop")
            assertFalse(says("Too little to be sure yet."))
            pick("One machine")
            val places = setOf("leading", "after-stop").map { Target.Hotspot(AssetId("second"), it) }
            assertEquals(listOf(Target.Against(ClaimId("same"), SetOf(places.toSet()))), sent)
        }

    private fun play(
        question: Papers.Question,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                PaperSample.desk(question, { sent += it }).paperTool()
            }
        },
        game,
    )

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label || text in it.description }

    private fun SpokenScreen.press(description: String) {
        val here = nodes().filter { description in it.description && it.click() != null }
        check(here.last().click()?.invoke() == true)
    }

    private fun SpokenScreen.keep(row: String) {
        val nodes = nodes()
        val at = nodes.indexOfFirst { row in it.description && it.click() != null }
        val box = nodes.drop(at).first { it.config.getOrNull(SemanticsProperties.ToggleableState) != null }
        check(box.click()?.invoke() == true)
    }

    private fun SpokenScreen.state() =
        nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }.joinToString()

    private fun SpokenScreen.creases() =
        nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }

    private fun SemanticsNode.click() = config.getOrNull(SemanticsActions.OnClick)?.action

    private companion object {
        const val SETTLE = 400L
    }
}
