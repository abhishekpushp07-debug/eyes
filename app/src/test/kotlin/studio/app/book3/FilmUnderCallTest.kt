package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.engine.director.DirectorMode
import studio.engine.session.CallState
import studio.engine.session.call
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import kotlin.test.assertTrue

/**
 * Brae is on the line and asks what he sees on the tapes. A wall has no sound that a call could take away. Still nothing
 * may run on while the call stands in front of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // The questions of the practice title by their numbers.
internal class FilmUnderCallTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    @Config(application = Cameras::class)
    fun aWallStandsStillBehindTheCall() = onTheLine("Which minutes did nobody film?") { goesAndComes() }

    @Test
    @Config(application = OneFilm::class)
    fun aFilmStandsStillBehindTheCall() = onTheLine("When has the man with the hat left?") { goesAndComes() }

    @Test
    @Config(application = TwoTakes::class)
    fun twoTakesStandStillBehindTheCall() = onTheLine("What has moved?") { goesAndComes() }

    /** He lets it run, looks at the call and comes back. Only his own touch lets it go on. */
    private fun SlicePlayer.goesAndComes() {
        press("run", named(PLAY))
        settle(SOME)
        assertTrue(shows(PAUSE), "it does not run")
        press("the call", named(CALL))
        settle(A_WHILE)
        assertTrue(!shows(CALL), "the call is not in front")
        activity.onBackPressedDispatcher.onBackPressed()
        wait("the tool again") { shows(CALL) }
        assertTrue(shows(PLAY) && !shows(PAUSE), "it ran on behind the call")
        settle(SOME)
        assertTrue(shows(PLAY), "it goes on by itself")
        press("run", named(PLAY))
        settle(SOME)
        assertTrue(shows(PAUSE), "it does not go on")
    }

    private fun onTheLine(
        question: String,
        play: SlicePlayer.() -> Unit,
    ) = frames.filmEvening {
        progress = { takesTheCall() }
        reachDecision()
        assertTrue(state.call is CallState.Connected, "${state.call}")
        assertTrue(shows(question), "she asks something else")
        press("the question of the call", named("Take a look"))
        wait("the page of the question") { shows(CALL) && shows(PLAY) }
        settle(SOME)
        play()
    }

    /** He answers, and when he still looks at the conversation, he goes to her. */
    private fun SlicePlayer.takesTheCall() {
        if (state.call is CallState.Ringing) {
            advanceUntil("her voice") {
                nodes().firstOrNull { "Answer" in it.labels() && it.action() != null }?.let { press("answer", it) }
                state.call is CallState.Connected
            }
        }
        if (state.director.mode == DirectorMode.WAITING_FOCUS && shows(CALL)) press("the call", named(CALL))
    }

    internal class OneFilm : Called(question = 0)

    internal class TwoTakes : Called(question = 3)

    internal class Cameras : Called(question = 4)

    /** One of the questions of `p54`, asked by Brae on the phone. */
    internal abstract class Called(
        question: Int,
    ) : OneFilmQuestion(question) {
        override fun title(title: TitlePack): TitlePack {
            val call = ThreadDef(LINE.id, "CALL", ThreadKind.CALL, "Brae", AppId("chat"), listOf(BRAE))
            return title.copy(cast = Cast(title.cast.contacts, title.cast.threads + call))
        }

        override fun around(ask: Op): List<Op> =
            listOf(
                Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to "Brae"))),
                Op.Enter(LINE),
                Op.Say(BRAE, Body.Text("Look at it for me. I stay on the phone.")),
                ask,
                Op.Sys(SysEvent("call.ended", mapOf("who" to "Brae", "dur" to "0 min 20 sec"))),
                Op.Enter(OpContext.InThread(ThreadId("brae"))),
            )
    }

    private companion object {
        val LINE = OpContext.InThread(ThreadId("call-brae"))
        const val PLAY = "Play"
        const val PAUSE = "Pause"
        const val CALL = "Back to the call with Brae"

        /** Turns of the screen: that he watches, and that he looks at the call. */
        const val SOME = 30
        const val A_WHILE = 60
    }
}
