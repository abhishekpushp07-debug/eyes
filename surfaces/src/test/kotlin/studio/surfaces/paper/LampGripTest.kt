package studio.surfaces.paper

import android.graphics.Bitmap
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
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
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import kotlin.math.roundToInt

/** The lamp under a hand that trembles, that holds the sheet with two fingers, and that is called away in the middle. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LampGripTest {
    private val door = PaperDoor()
    private lateinit var view: View

    /** No finger lies still. What moves less than a touch may move is a touch, and the lamp hangs where it hung. */
    @Test
    fun aFingerThatTremblesStillFindsTheMark() =
        play {
            press(LEFT)
            val at = mark().boundsInRoot.center
            hand {
                down(listOf(at))
                move(listOf(at + Offset(5f, 3f)))
                up()
            }
            advance(LONG)
            assertTrue("Nothing was chosen", nodes().any { it.clickable && it.label() == "Use this mark" })
            assertEquals(LEFT, stop())
        }

    /** Two fingers push the sheet. They never go up together, and the one that stays a moment longer is not the lamp's. */
    @Test
    fun twoFingersMoveTheSheetAndNeverTheLamp() =
        play {
            press(LEFT)
            val before = mark().boundsInRoot
            val at = before.center
            hand {
                down(listOf(at - Offset(30f, 0f), at + Offset(30f, 0f)))
                move(listOf(at - Offset(60f, 0f), at + Offset(60f, 0f)))
                move(listOf(at + Offset(-20f, 60f), at + Offset(100f, 60f)))
            }
            advance(LONG)
            assertEquals("Two fingers", LEFT, stop())
            assertTrue("$before", mark().boundsInRoot.height > before.height * 1.3f)
            hand {
                up(1)
                move(listOf(at + Offset(130f, 60f)))
                up()
            }
            advance(LONG)
            assertEquals("The one that stayed", LEFT, stop())
        }

    /** The ring around a mark is for the eye. A reader has to be told which of the marks answers the question. */
    @Test
    fun theChosenMarkIsToldAsChosen() =
        play {
            press(LEFT)
            assertFalse(mark().chosen())
            mark().activate()
            advance(LONG)
            assertTrue(mark().chosen())
        }

    /** And who sees the page has to see it on the page: the line around the place, and nothing else there is another. */
    @Test
    fun theChosenMarkHasALineAroundIt() =
        play {
            press(LEFT)
            val plain = drawn().at(mark())
            mark().activate()
            advance(LONG)
            val ringed = drawn().at(mark())
            assertEquals(plain.width to plain.height, ringed.width to ringed.height)
            val line = plain.changes(ringed).filter { it.x < LINE || it.x >= plain.width - LINE }
            assertTrue("${line.size} of ${plain.height}", line.size > plain.height)
        }

    /** Back in the middle of a stroke. A phone that shows stills has no picture for a lamp that hangs between two of them. */
    @Test
    fun aLampLeftBetweenTwoStillsComesBackAtAStop() =
        play {
            val at = nodes().single { it.description == "Pad" }.boundsInRoot.center
            hand {
                down(listOf(at))
                // More than half of the way from overhead to the rim, 144 of 360 dp.
                move(listOf(at - Offset(100f, 0f)))
            }
            advance(LONG)
            val between = drawn()
            door.close()
            nodes()
            hand { cancel() }
            door.open = true
            advance(LONG)
            val back = drawn()
            assertTrue("The lamp still hangs between two stills", between.changes(back).isNotEmpty())
            val here = stop()
            press(here)
            assertEquals("At $here", 0, back.changes(drawn()).size)
        }

    /** He brought the number closer, went to the talk and came back. The sheet lies as he left it. */
    @Test
    fun aSheetThatWasBroughtCloserIsStillCloseAfterBack() =
        play {
            press(LEFT)
            val before = mark().boundsInRoot
            val at = before.center
            hand {
                down(listOf(at - Offset(30f, 0f), at + Offset(30f, 0f)))
                move(listOf(at - Offset(60f, 0f), at + Offset(60f, 0f)))
                up()
            }
            advance(LONG)
            val close = mark().boundsInRoot
            assertTrue("$before $close", close.height > before.height * 1.3f)
            door.close()
            nodes()
            door.open = true
            advance(LONG)
            assertEquals(close, mark().boundsInRoot)
        }

    private val fingers by lazy { PaperHand(view) }

    private fun hand(does: PaperHand.() -> Unit) = fingers.does()

    private fun play(game: SpokenScreen.() -> Unit) =
        spokenScreen({
            view = LocalView.current
            CompositionLocalProvider(
                LocalStudioLexicon provides Words.of("en"),
                LocalDeviceTier provides DeviceTier.LOW,
            ) { door.Room { PaperSample.desk(PaperSample.pressed).paperTool() } }
        }, game)

    private fun SpokenScreen.press(description: String) {
        nodes().single { it.clickable && it.description == description }.activate()
        advance(LONG)
    }

    private fun SpokenScreen.mark(): SemanticsNode =
        nodes().single { it.clickable && it.description == "Pressed into the paper: No 3864" }

    private fun SpokenScreen.stop(): String = nodes().single { it.chosen() && "amp" in it.description }.description

    private fun Bitmap.at(node: SemanticsNode): Bitmap =
        node.boundsInRoot.run {
            Bitmap.createBitmap(this@at, left.roundToInt(), top.roundToInt(), width.roundToInt(), height.roundToInt())
        }

    private fun SemanticsNode.chosen() = config.getOrNull(SemanticsProperties.Selected) == true

    private fun SemanticsNode.label() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

    private companion object {
        const val LEFT = "Low lamp on the left"
        const val LONG = 900L

        /** The line is 1.5 dp wide, on both sides, and its corners are round. */
        const val LINE = 2
    }
}
