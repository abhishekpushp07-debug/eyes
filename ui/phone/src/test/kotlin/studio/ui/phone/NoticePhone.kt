package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.notify.sessionLock
import kotlin.coroutines.ContinuationInterceptor

/** The notices and the lock of one session, without the rest of the phone. */
@Suppress("MagicNumber") // The style and the motion of a sample.
internal class NoticePhone(
    script: List<Op>,
) : AutoCloseable {
    private val program = NoticeProgram(script, follow = true)
    val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, program.title, program.episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    val session = time.director
    val notices = SessionNotices(session, program.title, time.clock, time.scope)
    val routes = mutableListOf<Ctx?>()
    var draws = 0
    val gap = with(program.title.manifest.pacing) { bubbleGapMs + minTypingMs }
    private val sample = lockStyle(false)
    private val card = NoticeStyle<NoticeTarget>(sample.card.palette, {}, { it.preview })
    private val style = LockStyle(card, sample.heading, sample.insertionMs, sample.wallpaper)

    private fun open(context: Ctx) {
        routes.add(context)
        session.intent(Intent.Focus(context))
    }

    @Composable
    fun content(minute: State<StoryInstant?>? = null) {
        SideEffect { draws++ }
        Box {
            sessionAlerts(notices, card, BannerMotion(0, true), "New", ::open)
            notices.sessionLock(style, "Earlier", ::open, minute) { routes.add(null) }
        }
    }

    override fun close() = time.close()
}
