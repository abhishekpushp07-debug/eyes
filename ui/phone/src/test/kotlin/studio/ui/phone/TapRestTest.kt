package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PlaceId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FIRST = 0
private const val TAPS = 12
private const val TAP_FRAMES = 20
private const val REST_FRAMES = 40
private const val NO_KEYS = 0
private const val NONE = 0
private const val ONCE = 1

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class TapRestTest {
    private var answers = NONE

    private inner class Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            BasicText("Answer", Modifier.clickable { answers++ })
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    /** The reader taps every 320 ms. The question rises under the finger, and only a rested finger answers it. */
    @Test
    fun aFingerThatTapsOnThroughASceneDoesNotAnswerItsQuestion() {
        val story = NoticeProgram(listOf(Op.Scene(PlaceId("hall"), listOf("The door opens.")), Op.Ask(FIRST)), true)
        val question =
            InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Next?", null, listOf(OptionDef("Answer")))
        val episode = EpisodePack(story.episode.header, story.episode.ops, listOf(question))
        story.session(episode).use { time ->
            time.advanceUntilIdle()
            val plugins = Plugins(emptyList(), listOf(Card()))
            val phone = PhoneInstallation(time.director, story.title, plugins, time.clock) { Services }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                repeat(TAPS) {
                    view.touchAnswer()
                    view.settleShell(TAP_FRAMES)
                }
                assertEquals(NONE, answers)
                view.settleShell(REST_FRAMES)
                view.touchAnswer()
                assertEquals(ONCE, answers)
            }
        }
    }

    private fun ComposeView.touchAnswer() {
        val spot =
            shellNodes()
                .single { it.config.contains(SemanticsActions.OnClick) }
                .boundsInRoot.center
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            dispatchTouchEvent(MotionEvent.obtain(now, now, action, spot.x, spot.y, NO_KEYS))
        }
    }
}
