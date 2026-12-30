package studio.apps.files.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.paper.LiftSample.HIDDEN
import studio.apps.files.paper.LiftSample.LIT
import studio.apps.files.paper.LiftSample.NUMBER
import studio.apps.files.paper.LiftSample.layers
import studio.apps.files.paper.LiftSample.relief
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The few words around a paper in the hand: which light is on, room for a thumb, and what a turned phone leaves in the hand. */
@Suppress("MagicNumber") // What a finger needs.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiftWordsTest {
    private val frames = ViewFrames()

    /** The eye sees it by the colour alone. */
    @Test
    fun whichOfTheTwoLightsIsOnIsSaid() =
        frames.read({ LiftedPaper(PaperInHand("Pad") { Box(it) }) { } }) {
            assertEquals(mapOf(LAMP to true, BEHIND to false, DOWN to false), on())
            press(BEHIND)
            assertEquals(mapOf(LAMP to false, BEHIND to true, DOWN to false), on())
        }

    @Test
    fun everyWordHasRoomForAFinger() =
        frames.read({
            Liftable("pad", { PaperInHand("Pad") { Box(it) } }) { lift -> LiftWord { lift(0) } }
        }) {
            assertEquals(emptyList(), narrow())
            press("Lift")
            assertEquals(emptyList(), narrow())
        }

    @Test
    fun whoTurnsThePhoneStillHoldsThePaperInTheSameLight() {
        var kept = SaveableStateRegistry(null) { true }
        var there by mutableStateOf(true)
        frames.read({
            if (there) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides kept) {
                    Liftable("pad", { PaperInHand("Pad", relief = relief, layers = layers) { Box(it) } }) { lift ->
                        LiftWord { lift(0) }
                    }
                }
            }
        }) {
            fun turned() {
                kept = SaveableStateRegistry(kept.performSave()) { true }
                there = false
                assertEquals(emptyList(), spoken())
                there = true
            }
            press("Lift")
            press("Low lamp on the left")
            turned()
            assertTrue(spoken().any { NUMBER in it }, spoken().toString())
            press(BEHIND)
            light(LIT)
            turned()
            assertTrue(spoken().any { HIDDEN in it }, spoken().toString())
        }
    }

    private fun ReaderPlay.on(): Map<String, Boolean?> =
        listOf(LAMP, BEHIND, DOWN).associateWith { word ->
            nodes()
                .first { it.words() == listOf(word) && SemanticsActions.OnClick in it.config }
                .config
                .getOrNull(SemanticsProperties.Selected)
        }

    /** What can be pressed and is smaller than a fingertip. */
    private fun ReaderPlay.narrow(): List<String> =
        nodes()
            .filter { SemanticsActions.OnClick in it.config && (it.size.width < FINGER || it.size.height < FINGER) }
            .map { "${it.words()} ${it.size}" }

    private companion object {
        const val LAMP = "Lamp"
        const val BEHIND = "Light behind the page"
        const val DOWN = "Put down"
        const val FINGER = 48
    }
}
