package studio.app.book3

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.StudioActivity
import studio.app.TestPacks
import studio.app.nodes
import studio.app.shows
import studio.app.tap
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.panel.PanelReply
import studio.panel.lineAt
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57Words
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val HIGH = 568
private const val TARGET = 48f
private const val LETTERS = 2f

/** He was lost, and the writer answers him at length, on the smallest phone and in the largest letters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = PanelReplyTest.Answered::class, qualifiers = "w360dp-h568dp-mdpi")
internal class PanelReplyTest : PanelScreens() {
    class Answered : SealedApp() {
        override fun replies(): List<PanelReply> {
            val key = EpisodeKey(MINI_ID, SeasonId("s1"), FIRST)
            val start = assertNotNull(runBlocking { TestPacks().episode(key) }.getOrNull()).lineAt(FIRST)
            return listOf(PanelReply(start, until = LAST_LINE, clock = "21:14", text = LONG))
        }
    }

    private fun wasLost() =
        start { activity ->
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            checkNotNull(activity.host).open(MINI_ID)
            saysItLostHim(activity)
        }

    private fun nobodyIsToldTwice() =
        start { activity ->
            await { activity.inLibrary }
            assertFalse(activity.shows(LONG))
        }

    /** The app goes away while he is reading. He has not put the answer away, so it is there again. */
    @Test
    fun aLongAnswerStaysUntilHePutsItAwayAndTheWayOutIsAlwaysThere() {
        RuntimeEnvironment.setFontScale(LETTERS)
        wasLost()
        repeat(TIMES) {
            start { activity ->
                await { activity.shows(LONG) }
                val out = activity.wayOut()
                assertTrue(out.height >= TARGET && out.top >= 0f && out.bottom <= HIGH, "$out")
            }
        }
        start { activity ->
            await { activity.shows(LONG) }
            activity.tap(inTitle.text(P57AfterWords.REPLY_READ))
            await { activity.inLibrary }
        }
        nobodyIsToldTwice()
    }

    @Test
    fun backPutsItAwayToo() {
        wasLost()
        start { activity ->
            await { activity.shows(LONG) }
            activity.onBackPressedDispatcher.onBackPressed()
            await { activity.inLibrary }
            assertFalse(activity.isFinishing, "Back leads into the library and not out of the app")
            assertFalse(activity.shows(LONG))
        }
        nobodyIsToldTwice()
    }

    private fun StudioActivity.wayOut(): Rect =
        nodes()
            .single { node ->
                val said = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                said.any { it.text == inTitle.text(P57AfterWords.REPLY_READ) }
            }.boundsInRoot

    private companion object {
        const val FIRST = 1
        const val TIMES = 2
        const val LAST_LINE = 10_000
        const val SENTENCES = 12
        val LONG = List(SENTENCES) { "This is sentence $it of what the writer has to say about it." }.joinToString(" ")
    }
}
