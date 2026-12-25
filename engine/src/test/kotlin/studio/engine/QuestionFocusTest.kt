package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.query.threadRows
import studio.engine.query.unreadCount
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class QuestionFocusTest {
    @Test
    fun everyBlockingQuestionFollowsItsChatAcrossTheWholeSeason() {
        val route = mutableListOf<Input>()
        val driver = EngineDriver.forTitle(referenceId) { _, input -> input?.let(route::add) }
        var carry = Carry()
        for (episode in FIRST..LAST) {
            route.clear()
            driver.start(episode)
            driver.runPolicy(FirstRight)
            driver.fixture.sessionClock(carry).use { time ->
                time.perform(Intent.SetPace(Pace.INSTANT))
                if (episode == OPENING_QUESTION) {
                    val screen = time.director.state.value.director
                    assertTrue(screen.locked && screen.notices.isNotEmpty())
                }
                for (input in route) {
                    time.followAndCheck()
                    time.perform(Intent.Play(input))
                }
                time.followAndCheck()
                assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status, "Episode $episode")
                carry = assertNotNull(time.director.world.result).carry
            }
        }
    }

    private fun SessionClock.followAndCheck() {
        val world = director.world
        val me =
            world.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        while (director.state.value.director.mode == DirectorMode.WAITING_FOCUS) {
            val screen = director.state.value.director
            val notice = screen.notices.last()
            assertTrue(screen.notices.none { it.sender == me })
            checkNotice(director.state.value, notice)
            perform(if (screen.locked) Intent.Unlock(notice) else Intent.Focus(notice.context))
        }
        if (world.pending.interaction == null && world.pending.page == null) return
        val state = director.state.value
        val context = world.context
        if (world.pending.interaction != null) assertEquals(context, assertNotNull(state.interaction).context)
        if (context != OpContext.InScene) {
            assertTrue(!state.director.locked)
            assertEquals(context, state.director.focus)
        }
    }

    private fun SessionClock.checkNotice(
        frame: SessionState,
        notice: Notice,
    ) {
        val context = notice.context as? OpContext.InThread ?: return
        val screen = frame.director
        val thread = director.world.threads[context.id]
        val item = thread?.items?.find { it.seq == notice.seq }
        val kind = (item as? Item.Pill)?.event?.kind
        if (item is Item.Narration || item is Item.PlayerAction || kind in controlEvents) {
            assertEquals("", notice.preview)
        } else {
            assertTrue(notice.preview.isNotBlank(), "Empty notice at item ${screen.revealed}")
        }
        val marks = frame.readThrough.mapValues { it.value.toLong() }
        val first = frame.view.threadRows(null, screen, marks).first()
        assertEquals(context.id, first.id)
        assertEquals(frame.unreadCount(context.id), first.activity.unread)
        assertTrue(first.activity.unread >= FIRST)
    }

    private companion object {
        val controlEvents = setOf("presence.online", "presence.seen", "typing.start", "typing.stop")
        const val FIRST = 1
        const val OPENING_QUESTION = 3
        const val LAST = 6
    }
}
