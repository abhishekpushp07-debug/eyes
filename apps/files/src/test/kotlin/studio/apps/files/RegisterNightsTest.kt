package studio.apps.files

import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A printed register writes hours and no night. What he points at goes in as it stands on the page, from the top down. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RegisterNightsTest {
    private val frames = ViewFrames()

    @Test
    fun anHourOverMidnightIsHandedInAsItStandsThere() {
        assertEquals(time("23:00", "00:00"), handedIn(listOf("22:00", "23:00", "00:00", "01:00"), after = "23:00"))
    }

    /** Between the last line of a night and the first of the next lies a day, and never the hour before the last line. */
    @Test
    fun theDayBetweenTwoNightsIsNotAnHourOfTheFirst() {
        assertEquals(time("23:00", "22:00"), handedIn(listOf("22:10", "23:00", "22:00", "04:00"), after = "23:00"))
        assertEquals(time("22:00", "04:00"), handedIn(listOf("22:10", "23:00", "22:00", "04:00"), after = "22:00"))
    }

    private fun time(
        from: String,
        to: String,
    ): Target = Target.Time(clock(from), clock(to))

    private fun clock(hour: String): StoryClock = checkNotNull(StoryClock.parse(hour).getOrNull())

    /** The time after a line, by the words that a reader offers there, then "Use as answer". */
    private fun handedIn(
        hours: List<String>,
        after: String,
    ): Target {
        val rows = hours.map { LogEntry(clock(it), "Round at $it") }.toPersistentList()
        val taken = mutableListOf<Target>()
        frames.mount { view ->
            var use = ""
            var confirm = ""
            view.setContent {
                StudioTheme(dark = false) {
                    use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                    confirm = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                    val face = LogFace(persistentListOf("Time", "Event"))
                    logScreen(AssetId("desk"), rows, face, LogAnswers(gap = { taken += it }))
                }
            }
            val offered = view.named("Round at $after").config[SemanticsActions.CustomActions]
            assertTrue(offered.single().action())
            view.named(use).click()
            view.named(confirm)
            frames.advance(ViewConfiguration.getDoubleTapTimeout().toLong())
            view.named(confirm).click()
        }
        return taken.single()
    }

    private fun SemanticsNode.click() = assertTrue(config[SemanticsActions.OnClick].action?.invoke() == true)

    private fun ComposeView.named(words: String): SemanticsNode {
        repeat(FRAMES) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(TOP, TOP, WIDTH, HEIGHT)
            (getChildAt(TOP) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(TOP) as RootForTest).semanticsOwner.getAllSemanticsNodes(true).single { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == words || words in it.text }
        }
    }

    private companion object {
        const val TOP = 0
        const val WIDTH = 360
        const val HEIGHT = 568
        const val FRAMES = 4
        const val FRAME_MS = 16L
    }
}
