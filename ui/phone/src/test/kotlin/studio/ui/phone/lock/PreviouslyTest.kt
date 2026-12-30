package studio.ui.phone.lock

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.words.P72Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.lockStyle
import studio.ui.phone.settleShell
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.withShell
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PreviouslyTest {
    private var road = persistentListOf(scene(ONE, "Who was here?", "Wick."), scene(TWO, "And then?", "Tarn."))
    private var resumed = NONE
    private val back = mutableStateOf(true)

    private fun lock(check: ComposeView.() -> Unit) =
        withShell({
            CompositionLocalProvider(LocalStudioLexicon provides lexicon, LocalRoad provides Road({ road }) {}) {
                StudioTheme(reduceMotion = true) {
                    if (back.value) {
                        recapSurface(
                            Recap(StoryInstant(NOW), persistentListOf()),
                            lockStyle(true),
                            "",
                        ) { resumed++ }
                    }
                }
            }
        }, check)

    @Test
    fun oneCardAfterTheOtherAndThenTheLockItself() =
        lock {
            assertEquals(listOf(LINE), shellText().filter { it == LINE })
            assertTrue(LINE in readAloud(), "${readAloud()}")
            for (moment in road) {
                turn()
                assertTrue(shellText().containsAll(listOf(moment.words, moment.answer?.said)), "${shellText()}")
                assertTrue(readAloud().any { "${moment.words}, ${moment.answer?.said}" in it }, "${readAloud()}")
            }
            turn()
            assertTrue(shellText().none { it == LINE || it == "Tarn." })
        }

    @Test
    fun theWayUpUnlocksOnEveryCardAndOnlyOnce() =
        lock {
            repeat(road.size + TWO) { card ->
                val words = shellNodes().firstOrNull { it.label in listOf(LINE, "Wick.", "Tarn.") }
                swipeUp(words?.boundsInRoot?.center ?: Offset(width / HALF, height / HALF))
                assertEquals(card.inc(), resumed, "card $card")
                if (card <= road.size) turn()
            }
        }

    @Test
    fun aClearSwipeToTheSideTurnsTheCardsBothWays() =
        lock {
            swipe(Offset(-FAR, NEAR))
            assertTrue(LINE in shellText(), "the lock itself has no side")
            turn()
            for (nothing in listOf(Offset(-SHORT, NEAR), Offset(SHORT, NEAR), Offset(-FAR, FAR * SLANTED))) {
                swipe(nothing)
                assertTrue("Wick." in shellText(), "$nothing")
            }
            swipe(Offset(-FAR, NEAR))
            assertTrue("Tarn." in shellText())
            swipe(Offset(FAR, NEAR))
            assertTrue("Wick." in shellText())
            assertEquals(NONE, resumed)
            swipe(Offset(NEAR, -FAR))
            assertEquals(ONE, resumed)
        }

    private fun ComposeView.swipe(way: Offset) = swipe(Offset(width / HALF, height / HALF), way)

    @Test
    fun backGoesOneCardBackAndNeverPastTheLock() =
        lock {
            repeat(TWO) { turn() }
            for (words in listOf("Wick.", LINE)) {
                (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
                settleShell()
                assertTrue(words in shellText(), "$words: ${shellText()}")
            }
            assertEquals(NONE, resumed)
        }

    @Test
    fun aNewReturnBeginsAtTheLockAgain() =
        lock {
            turn()
            back.value = false
            settleShell()
            back.value = true
            settleShell()
            assertTrue(LINE in shellText())
        }

    @Test
    fun whatHePutAwayComesBackWithoutHisWords() {
        road = persistentListOf(road.first().copy(about = CaseFile.About.SEALED))
        lock {
            turn()
            val spoken = shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            assertTrue(lexicon.text(P72Words.SEALED) in spoken, "$spoken")
            assertTrue("Wick." !in shellText())
        }
    }

    private val SemanticsNode.label get() =
        config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }

    private companion object {
        val lexicon = Words.of("en")
        val LINE = lexicon.text(P72Words.PREVIOUSLY)
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val HALF = 2f
        const val NOW = 9_000L
    }
}

/** The line opens the first card, and each card opens the next one. */
internal fun ComposeView.turn() {
    val open =
        shellNodes().single { node ->
            node.config.getOrNull(SemanticsActions.OnClick)?.let {
                it.label !=
                    UNLOCK
            } ==
                true
        }
    assertTrue(open.boundsInRoot.run { minOf(width, height) } >= FINGER, "${open.boundsInRoot}")
    assertTrue(open.config[SemanticsActions.OnClick].action?.invoke() == true)
    settleShell()
}

internal fun ComposeView.swipeUp(from: Offset): Unit = swipe(from, Offset(NEAR, -FAR))

private fun ComposeView.swipe(
    from: Offset,
    way: Offset,
) {
    val down = SystemClock.uptimeMillis()
    val moves =
        listOf(
            MotionEvent.ACTION_DOWN to NEAR,
            MotionEvent.ACTION_MOVE to FIRST_STEP,
            MotionEvent.ACTION_MOVE to WHOLE,
        )
    for ((action, part) in moves + (MotionEvent.ACTION_UP to WHOLE)) {
        val at = from + way * part
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, META)
        dispatchTouchEvent(event)
        event.recycle()
    }
    settleShell()
}

private const val UNLOCK = "Unlock"
private const val FINGER = 48f
private const val NEAR = 0f
private const val SHORT = 40f
private const val FIRST_STEP = 0.4f
private const val WHOLE = 1f
private const val SLANTED = 1.2f
private const val META = 0
private const val FAR = 90f
