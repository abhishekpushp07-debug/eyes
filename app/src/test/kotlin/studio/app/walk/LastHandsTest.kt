package studio.app.walk

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsNode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import studio.app.FrameApp
import studio.app.labels
import studio.app.swipeAway
import studio.engine.session.SessionStatus
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import java.io.File
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The last seconds of an evening in the real app, and what a life does with them: a hand that slips, an app that is gone. */
@Suppress("MagicNumber") // Letters, frames and heights, written where they are read.
@Config(application = LastLinesTest.App::class, qualifiers = "w360dp-h568dp-mdpi")
internal class LastHandsTest : WalkCase() {
    private fun atTheEnd(
        held: HeldPhone,
        look: (WalkStage) -> Unit,
    ) = stage(held) { stage ->
        stage.enter()
        val best = stage.title.evening(1)
        val plan = WalkPlan.of(stage.title.pack, best.pack, Road.Best, best.before)
        var frames = 0

        fun lastSeconds() = stage.player.state.run { view.ended && director.ending == null }
        val eyes =
            object : Glass by stage.glass {
                override fun pause(ms: Long) {
                    if (stage.player.state.committedInputs < plan.beats.size) return stage.glass.pause(ms)
                    repeat((ms / FRAME).toInt()) {
                        stage.glass.pause(FRAME)
                        if (lastSeconds() && ++frames == 32) look(stage)
                    }
                }
            }
        Walk(eyes, stage.words) { stage.player.session }.play(plan)
        assertTrue(frames >= 32, "Nobody has seen the last seconds")
        assertEquals(SessionStatus.EPISODE_ENDED, stage.player.state.status)
    }

    private fun WalkStage.row(words: String): SemanticsNode? =
        player.nodes().lastOrNull { node -> node.labels().any { words in it } }

    private fun SemanticsNode?.whole(): Boolean = this != null && boundsInWindow.height > size.height - 1

    @Test fun `a stroke that begins on the pill does not lead away from the last words`() =
        atTheEnd(HeldPhone("over the pill")) { stage ->
            stage.finger.stroke(stage.player.root.height - 24f, 200f)
            assertTrue(stage.row(LAST).whole(), "He has left the chat and nothing leads back")
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun backAfter(hours: Long) =
        atTheEnd(HeldPhone("back after $hours")) { stage ->
            stage.player.swipeAway()
            ShadowSystemClock.advanceBy(Duration.ofHours(hours))
            (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler.advanceTimeBy(
                Duration.ofHours(hours).toMillis(),
            )
            stage.enter()
            repeat(30) { stage.glass.pause(FRAME) }
            if (hours > 6) {
                assertNotNull(stage.player.state.restoredRecap, "No page tells him what has happened")
                stage.shot("page")
                stage.glass.swipeUp()
                repeat(30) { stage.glass.pause(FRAME) }
            }
            stage.shot("back")
            assertTrue(stage.row(LAST).whole(), "The last words are not there. ${stage.player.state.director}")
        }

    @Test fun `after an app that was ended the last words stand there`() = backAfter(0)

    @Test fun `after a night a page comes first and then the last words`() = backAfter(9)

    private fun WalkStage.shot(name: String) {
        val file = File("build/walk/LastHands/$name.png").also { it.parentFile?.mkdirs() }
        file.outputStream().use { player.root.photo().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val LAST = "It never left this room."
    }
}
