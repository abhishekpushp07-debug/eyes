package studio.apps.chat

import studio.apps.chat.composer.AutoSend
import studio.apps.chat.composer.BodyAction
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.bodyAction
import studio.apps.chat.composer.conversationTap
import studio.apps.chat.composer.pacedDuration
import studio.engine.director.Composing
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.DraftGhost
import studio.engine.director.DraftPhase
import studio.engine.director.Gate
import studio.engine.director.Pace
import studio.engine.director.ReadyToSend
import studio.engine.session.Intent
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

// Explicit active-clock deadlines, including same-frame manual send and cancellation.
@Suppress("MagicNumber")
class AutoSendTest {
    @Test
    fun progressFollowsTheActiveScheduleWhenSettingsChangeWhileReady() {
        val episode = MediaSessionFixture(voice = true)
        episode.playing().use { time ->
            episode.unlock(time)
            val session = time.director
            val line = assertNotNull(session.state.value.director.ready)
            assertEquals(null, line.autoSendRemainingMs)
            session.intent(Intent.SetPace(Pace.NORMAL))
            session.setAutoSend(true)
            time.advance(1)
            val delay = episode.title.manifest.pacing.maxReadMs
            assertEquals(line.copy(autoSendRemainingMs = delay), session.state.value.director.ready)
            session.setAutoSend(false)
            time.advanceUntilIdle()
            assertEquals(line, session.state.value.director.ready)
            assertEquals(
                "Continue",
                session.state.value.director.ready
                    ?.text,
            )
            session.setAutoSend(true)
            time.advance(delay - 1)
            assertEquals(
                "Continue",
                session.state.value.director.ready
                    ?.text,
            )
            time.advance(1)
            verifySentOnce(time, episode)
        }
    }

    @Test
    fun pauseAndPaceChangesKeepOnlyTheUnspentAutoSendTime() {
        val episode = MediaSessionFixture(voice = true)
        val profile = episode.title.manifest.pacing
        val delay = profile.maxReadMs
        episode.playing().use { time ->
            episode.unlock(time)
            val session = time.director
            session.intent(Intent.SetPace(Pace.NORMAL))
            session.setAutoSend(true)
            time.advance(delay / 2)
            session.intent(Intent.Pause)
            time.advance(delay)
            val left = delay - delay / 2
            assertEquals(
                left,
                session.state.value.director.ready
                    ?.autoSendRemainingMs,
            )
            session.intent(Intent.SetPace(Pace.FAST))
            time.advance(0)
            val faster = (left * profile.fastMultiplier).roundToLong()
            assertEquals(
                faster,
                session.state.value.director.ready
                    ?.autoSendRemainingMs,
            )
            session.intent(Intent.Resume)
            time.advance(faster - 1)
            assertEquals(
                "Continue",
                session.state.value.director.ready
                    ?.text,
            )
            time.advance(1)
            verifySentOnce(time, episode)
        }
    }

    private fun verifySentOnce(
        time: MediaSession,
        episode: MediaSessionFixture,
    ) {
        val session = time.director
        assertEquals(null, session.state.value.director.ready)
        session.setAutoSend(false)
        time.advanceUntilIdle()
        val after = session.state.value
        assertEquals(null, after.lastRejection)
        assertEquals("Next", after.director.ready?.text)
        assertEquals(3, after.view.items(episode.context).size)
    }

    @Test
    fun manualAndAutomaticDeliveryConsumeExactlyOneSchedule() {
        var sends = 0
        val timer = AutoSend { sends++ }
        timer.ready(20, 500, true)
        timer.advance(519)
        assertEquals(0, sends)
        assertEquals(0.5f, timer.progress(270))
        timer.advance(520)
        assertEquals(1, sends)
        timer.sendEarly()
        assertEquals(1, sends)
        timer.ready(700, 500, true)
        timer.sendEarly()
        timer.advance(1200)
        assertEquals(2, sends)
        timer.ready(1300, 0, false)
        timer.advance(2000)
        assertEquals(2, sends)
    }

    @Test
    fun bodyTapFinishesOnlyTheActiveComposerAndNeverSendsReadyText() {
        val owner = OpContext.InThread(ThreadId("here"))
        val other = OpContext.InThread(ThreadId("other"))
        val live = DirectorState(mode = DirectorMode.REVEALING, locked = false, focus = owner)
        val typing = live.copy(composing = Composing(owner, "Sample", 1))
        assertEquals(BodyAction.HURRY, live.bodyAction(owner, false))
        assertEquals(BodyAction.HURRY, live.copy(mode = DirectorMode.HOLDING).bodyAction(owner, false))
        assertEquals(BodyAction.FINISH, typing.bodyAction(owner, false))
        assertEquals(null, typing.bodyAction(owner, true))
        val excluded =
            listOf(
                typing.copy(focus = other),
                typing.copy(composing = Composing(other, "Sample", 1)),
                typing.copy(locked = true),
                typing.copy(gate = Gate(10, "Wait")),
                typing.copy(mode = DirectorMode.PAUSED),
                live.copy(mode = DirectorMode.IDLE),
                live.copy(ready = ReadyToSend(owner, "Sample")),
                live.copy(draft = DraftGhost(owner, "Sample", DraftPhase.TYPE, 1)),
            )
        for (state in excluded) assertEquals(null, state.bodyAction(owner, false))
    }

    @Test
    fun hurrySkipsControlsAndDraftsAndOnlyTheDirectorChangesText() {
        var state: ComposerState = ComposerState.Composing("Sample", 1)
        var presses = 0
        val hurry = {
            presses++
            state = ComposerState.Ready("Sample")
        }
        conversationTap(state, true, hurry)
        conversationTap(ComposerState.Ghost("x", null), false, hurry)
        assertEquals(0, presses)
        conversationTap(state, false, hurry)
        assertEquals(1, presses)
        assertEquals(ComposerState.Ready("Sample"), state)
        assertEquals(110L, pacedDuration(220, 2f))
        assertEquals(220L, pacedDuration(220, Float.NaN))
    }
}
