package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.script.model.story.PaperFolds
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** The letter on the table of the real build: what it keeps, what it forgets, and that no crease leaves the paper. */
@Suppress("MagicNumber") // Creases of a letter that is written here.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FoldSurfaceTest {
    private lateinit var view: View

    @Test
    fun aCreaseIsNeverDrawnBesideThePaper() {
        val half = listOf(HALF)
        val tall =
            listOf(emptySet(), setOf(Crease(true, 0))).map { turned ->
                val (plain, crossed) = listOf(PaperFolds(half), PaperFolds(half, half)).map { drawn(it, turned) }
                plain.changes(crossed).tall()
            }
        val (open, folded) = tall
        assertTrue("$open open, $folded folded", folded <= open * HALF + EDGE)
    }

    @Test
    fun aPacketComesOutBeforeItIsFoldedAgain() =
        play {
            packed()
            assertTrue(says(GOES_IN))
            fold()
            assertFalse(says(GOES_IN))
            assertTrue(says(SLIDE))
        }

    /** Without motion nothing is on its way: the first frame after the fold is the last one. */
    @Test
    fun withoutMotionTheFoldIsThereAtOnce() =
        play {
            nodes()
            val before = picture()
            fold()
            advance(FRAME)
            val now = picture()
            advance(LONG)
            assertTrue(before.changes(now).isNotEmpty())
            assertEquals(0, now.changes(picture()).size)
        }

    @Test
    fun whatWasFoldedIsStillFoldedWhenTheAppComesBack() {
        val first = SaveableStateRegistry(null) { true }
        lateinit var left: String
        lateinit var kept: Map<String, List<Any?>>
        play(first) {
            packed()
            left = letter()
            assertTrue(says(GOES_IN))
            kept = first.performSave()
        }
        play(SaveableStateRegistry(kept) { true }) {
            assertEquals(left, letter())
            assertTrue(says(GOES_IN))
        }
    }

    private fun SpokenScreen.packed() {
        repeat(CREASES) { fold(it) }
        nodes().single { it.clickable && "Long envelope" in it.description }.activate()
        pick(SLIDE)
    }

    private fun SpokenScreen.fold(crease: Int = 0) =
        check(nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.CustomActions) }[crease].action())

    private fun SpokenScreen.letter(): String =
        nodes().first { "Letter" in it.description }.config[SemanticsProperties.StateDescription]

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label }

    private fun picture(): Bitmap =
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }

    private fun play(
        kept: SaveableStateRegistry = SaveableStateRegistry(null) { true },
        question: Papers.Question = PaperSample.folded,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            view = LocalView.current
            CompositionLocalProvider(
                LocalStudioLexicon provides Words.of("en"),
                LocalSaveableStateRegistry provides kept,
            ) { PaperSample.desk(question).paperTool() }
        },
        game,
    )

    private fun drawn(
        folds: PaperFolds,
        turned: Set<Crease>,
    ): Bitmap =
        pixels(IntSize(WIDTH, HEIGHT)) {
            PaperSample.desk(PaperSample.folded(folds)).foldSurface(folds, FoldOpening(pose = FoldPose(turned)))
        }

    private companion object {
        const val CREASES = 2
        const val HALF = 0.5
        const val EDGE = 3
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAME = 32L
        const val LONG = 600L
        const val SLIDE = "Slide it in"
        const val GOES_IN = "It goes in"
    }
}
