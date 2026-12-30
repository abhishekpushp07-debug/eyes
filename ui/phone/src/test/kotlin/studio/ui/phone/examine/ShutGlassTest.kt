package studio.ui.phone.examine

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.Dispatchers
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.PhonesTable
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.settleShell
import studio.ui.phone.shellNodes
import studio.ui.phone.stepShell
import studio.ui.phone.withShellActivity
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The glass alone, frame by frame: what the engine tells reaches it one by one, as on the main thread of a phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ShutGlassTest {
    /** A notice that drops in one frame later looks like a new message. */
    @Test
    fun `the first frame of the glass shows what has been lying there`() =
        glass {
            shown = true
            val seen = steps().filter { hour(it) != null }
            assertTrue(NOTICE in seen.first(), "$seen")
        }

    /** The story has gone on, and the glass is drawn again before it hears of that. */
    @Test
    fun `an overtaken frame turns no hour back`() =
        glass {
            shown = true
            time.director.intent(Intent.Look(time.director.state.value.playback, Target.Text("0000")))
            time.advanceUntilIdle()
            assertEquals("09:04", hour(steps().last()))
            Handler(Looper.getMainLooper()).post { drawn++ }
            thread {
                time.director.intent(Intent.Look(time.director.state.value.playback, Target.Text("1111")))
                time.advanceUntilIdle()
            }.join()
            assertEquals(listOf("09:04", "09:08"), steps().map(::hour).distinct())
        }

    /** Every other question has its own way to the player. The touch waits for the one that this glass asks. */
    @Test
    fun `a touch brings the pad and no other tool`() =
        glass(early = true) {
            shown = true
            steps()
            val state = time.director.state.value
            assertEquals("search", state.interaction?.tool)
            view.touchGlass()
            steps()
            assertEquals(emptyList(), brought)
            time.director.intent(
                Intent.Play(Input.Submit(checkNotNull(state.interaction).index, Target.Text(ShutSample.CODE))),
            )
            time.advanceUntilIdle()
            steps()
            assertEquals(listOf(UNLOCK), brought.toList())
        }

    private class Glass(
        val time: VirtualDirector<TitleSession, SessionState>,
    ) {
        lateinit var view: ComposeView
        val brought = mutableListOf<String?>()
        var shown by mutableStateOf(false)

        /** Counts up when somebody else has the glass drawn anew. */
        var drawn by mutableIntStateOf(NEVER)
        var woken = NEVER

        fun spoken() = view.shellNodes().flatMap { it.spoken() }

        /** What is there in each frame, one task of the main thread after the other. */
        fun steps() = buildList { view.stepShell { add(spoken()) } }

        fun hour(said: List<String>) = said.firstOrNull { it.matches(Regex("""\d\d:\d\d""")) }
    }

    private fun glass(
        early: Boolean = false,
        run: Glass.() -> Unit,
    ) {
        val sample = ShutSample(early = early)
        sample.session().use { time ->
            time.advanceUntilIdle()
            val steps = listOf(Intent.Unlock(), Intent.Focus(group), Intent.Focus(null))
            for (step in steps + listOf(Intent.Unlock(), Intent.Focus(chat), Intent.Focus(null))) {
                time.director.intent(step)
                time.advanceUntilIdle()
            }
            val owner = checkNotNull(PhonesTable.TABLE.of(sample.title)).devices.last()
            val shut = ShutPhone(time.director, sample.title, owner)
            val glass = Glass(time)
            withShellActivity({
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        if (glass.shown) {
                            val count = glass.drawn
                            shut.glass { glass.woken = count }
                            shut.bringPad { glass.brought += it.tool }
                        }
                    }
                }
            }, effects = Dispatchers.Main) { _, view ->
                view.settleShell()
                glass.view = view
                glass.run()
            }
        }
    }

    private companion object {
        const val NOTICE = "Jo. New message"
        const val NEVER = 0
    }
}
