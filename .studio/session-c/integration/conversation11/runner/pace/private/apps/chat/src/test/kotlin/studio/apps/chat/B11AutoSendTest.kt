package studio.apps.chat.composer

import kotlin.coroutines.ContinuationInterceptor
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.ChatPlayback
import studio.engine.SessionDigest
import studio.engine.director.Pace
import studio.engine.forTitle
import studio.engine.referenceId
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector

/** Private P18.03 proof with a production pacing profile and a real session mailbox. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class B11AutoSendTest {
    private val fixture = EngineDriver.forTitle(referenceId).also { it.start(1) }.fixture
    private val title = fixture.first
    private val pack = fixture.second
    private val timeline = VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack, clock, dispatcher = dispatcher, autoSend = true)
        },
        { it.state },
    )
    private val session get() = timeline.director
    private val frame get() = session.state.value
    private val count get() = SessionDigest.accepted(session)

    @Test
    fun finishNeverSendsAndTheAutomaticDeadlineCommitsOnce() = checkDeadline(Pace.NORMAL)

    @Test
    fun earlierPressCancelsAutomaticDelivery() = checkDeadline(Pace.NORMAL, manual = true)

    @Test
    fun fastDelayExcludesPausedTime() = checkDeadline(Pace.FAST, pause = true)

    @Test
    fun queuedTapAtTheDeadlineCannotCommitASecondTime() = checkDeadline(Pace.NORMAL, race = true)

    private fun checkDeadline(pace: Pace, manual: Boolean = false, pause: Boolean = false, race: Boolean = false) {
        timeline.use {
            val typing = seekFirstLine(pace)
            val start = count
            val owner = typing.director.focus as OpContext.InThread
            val active = ChatPlayback(session, typing.playback)
            val controls = SessionControls(active, timeline.scope, { true }, { timeline.nowMs })
            check(!controls.bodyTap(typing, owner.id, onControl = true))
            check(controls.bodyTap(typing, owner.id, onControl = false))
            timeline.advance(0)
            val ready = frame
            check(ready.director.ready != null && ready.director.composing == null && count == start)
            check(!controls.bodyTap(typing, owner.id, onControl = false))
            check(!controls.bodyTap(ready, owner.id, onControl = false))
            val profile = title.manifest.pacing
            val delay = if (pace == Pace.FAST) (profile.maxReadMs * profile.fastMultiplier).roundToLong() else profile.maxReadMs
            check(delay > 1)
            timeline.advance(delay - 1)
            check(count == start)
            if (pause) {
                session.intent(Intent.Pause)
                timeline.advance(delay)
                check(count == start)
                session.intent(Intent.Resume)
                timeline.advance(0)
                check(count == start)
            }
            val results = mutableListOf<Boolean>()
            if (manual) {
                check(controls.send(ready, owner.id) { results.add(it) })
                timeline.advance(0)
                check(count == start + 1 && results == listOf(true))
            }
            if (race) timeline.after(1) { controls.send(ready, owner.id) { results.add(it) } }
            timeline.advance(1)
            check(count == start + 1 && frame.lastRejection == null)
            check(!controls.send(ready, owner.id) { error("Expired tap") })
            timeline.advance(1)
            check(count == start + 1 && frame.lastRejection == null && results.size <= 1)
            val hashes = Fixtures.read("engine/build/reports/chat11/first-right.tsv").trim().lines()
            check(SessionDigest.current(session) == hashes[start].split('\t')[1])
        }
    }

    private fun seekFirstLine(pace: Pace): SessionState {
        session.intent(Intent.Resume)
        session.intent(Intent.SetPace(pace))
        timeline.advance(0)
        repeat(30_000) {
            val current = frame
            val director = current.director
            if (director.composing != null) {
                check(director.pace == pace)
                return current
            }
            val latest = director.notices.lastOrNull()
            if (latest != null) {
                if (director.locked) session.intent(Intent.Unlock(latest))
                else if (director.focus != latest.context) session.intent(Intent.Focus(latest.context))
            }
            timeline.advance(10)
        }
        error("Missing composer")
    }
}
