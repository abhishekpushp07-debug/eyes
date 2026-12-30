package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.director.snapshot
import studio.engine.phone.takingUp
import studio.engine.save.AtomicStore
import studio.engine.session.Checkpoint
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.engine.session.SessionSave
import studio.engine.session.SessionState
import studio.engine.session.SessionStorage
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.session.ViewState.PhoneView
import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A phone keeps the app, the conversation and the place in it where it was laid down. */
internal class PhonesLaidDownTest {
    private val two = TwoPhones()
    private val hour = two.hour
    private val fixture = two.title() to two.pack()

    @Test
    fun backOnThePhoneThePlayerStandsWhereHeLeftIt() = there(reopened = null)

    @Test
    fun aGameClosedInBetweenKnowsItToo() = there(reopened = fixture.first)

    /** An update brings a new phone and lists it first. Each place belongs to a name and not to a number. */
    @Test
    fun onePhoneMoreInFrontOfThemMovesNothing() =
        there(reopened = two.title(before = listOf(Device(PhoneId("lee"), ContactId("lee")))))

    private fun there(reopened: TitlePack?) {
        var title = fixture.first
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to fixture.second }).use { rig ->
            var session = rig.open()

            fun stop() {
                rig.time.advanceUntilIdle()
                title = reopened ?: return
                rig.close(session)
                session = rig.open()
                rig.time.advanceUntilIdle()
            }
            session.takeUp(hour.old, "app/chat")
            while (session.state.value
                    .texts(hour.old)
                    .isEmpty()
            ) {
                rig.time.advance(STEP_MS)
            }
            val anchor = ScrollAnchor(session.seq(hour.old), START)
            session.intent(Intent.Scroll(hour.old.id, anchor, session.state.value.playback, ROW))
            stop()
            session.stands(KIT, "home", null)
            assertEquals(PhoneView("app/chat", hour.old.id), session.state.value.viewState.player.phones[ASH])
            session.takeUp(hour.one, "direct/chat")
            stop()
            session.stands(ASH, "app/chat", hour.old)
            assertEquals(anchor, session.state.value.viewState.scroll[hour.old.id])
            session.intent(Intent.Unlock())
            session.intent(Intent.Route("home", null, session.state.value.playback))
            stop()
            session.stands(KIT, "direct/chat", hour.one)
            session.intent(Intent.Unlock())
            stop()
            session.stands(ASH, "home", null)
            rig.close(session)
        }
    }

    private fun TitleSession.takeUp(
        chat: OpContext.InThread,
        route: String,
    ) {
        intent(Intent.Unlock())
        intent(Intent.Focus(chat))
        intent(Intent.Route(route, chat.id, state.value.playback))
    }

    private fun TitleSession.stands(
        phone: PhoneId,
        route: String,
        chat: OpContext.InThread?,
    ) {
        val frame = state.value
        assertEquals(phone, held(frame))
        assertEquals(route to chat?.id, frame.viewState.route to frame.viewState.openThread)
    }

    private fun TitleSession.seq(chat: OpContext.InThread): Int =
        state.value.view
            .items(chat)
            .last()
            .seq

    /** The page of the old phone may still speak when the new one lies there already. */
    @Test
    fun aLateWordFromTheOldPhoneOpensNothingOnTheNewOne() =
        fixture.sessionClock().use { time ->
            time.perform(Intent.Unlock())
            val playback = time.director.state.value.playback
            time.perform(Intent.Route("app/chat", hour.one.id, playback))
            time.director.stands(KIT, "home", null)
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Route("app/chat", hour.old.id, playback))
            time.advance(START.toLong())
            time.director.stands(KIT, "home", null)
            time.director.intent(Intent.Route("app/chat", hour.one.id, playback))
            time.advance(START.toLong())
            time.director.stands(KIT, "app/chat", hour.one)
        }

    /** An update took the conversation away, or gave it to the other phone. */
    @Test
    fun aRouteThatNoLongerExistsOpensHome() {
        val (ash, kit) = change()
        for (chat in listOf(ThreadId("gone"), hour.old.id)) {
            val left = ViewState.Player(phones = persistentMapOf(KIT to PhoneView("app/chat", chat)))
            val view = ViewState(left).takingUp(ash.view, kit.view)
            assertEquals("home", view.route)
            assertNull(view.openThread)
        }
        val apart = ViewState(ViewState.Player(phones = persistentMapOf(KIT to PhoneView("app/mail"))))
        assertEquals("home", ViewState().takingUp(ash.view, kit.view).route)
        assertEquals("app/mail", apart.takingUp(ash.view, kit.view).route)
    }

    /** The missed calls and the reels he has looked at belong to the phone, also when the chat he stood in is gone. */
    @Test
    fun whatHeHasSeenOfItsCallsAndReelsStaysWithThePhone() {
        val (ash, kit) = change()
        for (chat in listOf(null, ThreadId("gone"))) {
            val there = PhoneView("app/calls", chat, callsThrough = FOUR, reelAt = SINGLE)
            val left = ViewState.Player(phones = persistentMapOf(KIT to there), callsThrough = SINGLE, reelAt = FOUR)
            val here = ViewState(left).copy(route = "app/reels").takingUp(ash.view, kit.view)
            assertEquals(FOUR to SINGLE, here.player.callsThrough to here.player.reelAt)
            val laid = PhoneView("app/reels", callsThrough = SINGLE, reelAt = FOUR)
            assertEquals(laid, here.player.phones[ASH])
        }
        assertTrue(
            ash.viewState.player.phones
                .isEmpty(),
            "nothing is laid down before the change",
        )
        val new = ViewState(ViewState.Player(callsThrough = SINGLE, reelAt = FOUR)).takingUp(ash.view, kit.view)
        assertEquals(null to null, new.player.callsThrough to new.player.reelAt)
    }

    /** What was opened on an earlier stay was closed again when that one ended. */
    @Test
    fun onlyALookOfThisStayIsLaidDownWithThePhone() {
        val (ash, kit) = change()
        val key = ash.episode
        val look = ViewState.Look(key.season.value, key.episode, ASH, Target.Pick(START))
        val others =
            listOf(look.copy(since = SINGLE), look.copy(episode = key.episode.inc()), look.copy(season = "other"))
        for ((made, kept) in listOf(look to look.target) + others.map { it to null }) {
            val player = ViewState.Player(looks = persistentListOf(made))
            val view = ViewState(player).takingUp(ash.view, kit.view)
            assertEquals(PhoneView("home", null, kept), view.player.phones[ASH])
        }
    }

    /** The director may already have changed the phone when a read mark makes the game save the last frame. */
    @Test
    fun aSaveNeverPutsTheRouteOfOnePhoneOnTheOther() {
        val (ash, kit) = change()
        val frame = ash.copy(viewState = ash.viewState.copy(route = "app/chat", openThread = hour.old.id))
        SaveRig(AtomicStore(MemoryFileSpace())).use { rig ->
            val files = AtomicStore(MemoryFileSpace())
            val dispatcher = assertIs<CoroutineDispatcher>(rig.time.scope.coroutineContext[ContinuationInterceptor])
            val save =
                SessionSave(
                    rig.time.scope,
                    SessionStorage(files, dispatcher),
                    fixture.first,
                    rig.time.clock,
                ) { _, _, _, _ -> }
            val point = kit.director.snapshot()
            save.capture(
                Checkpoint(fixture.second, kit.view.raw, Journal(), point, Carry(), START.toLong()),
                frame,
                SINGLE,
                false,
            )
            rig.time.advanceUntilIdle()
            val saved = assertNotNull(files.load().getOrNull()).view
            assertEquals("home" to null, saved.route to saved.openThread)
            assertEquals(PhoneView("app/chat", hour.old.id), saved.player.phones[ASH])
        }
    }

    /** The last frame with the first phone in hand and the first one with the other. */
    private fun change(): Pair<SessionState, SessionState> =
        fixture.sessionClock().use { time ->
            time.perform(Intent.Unlock())
            val frames = time.timeline().map { it.state }
            frames.last { held(it) == ASH } to frames.first { held(it) == KIT }
        }

    private companion object {
        const val STEP_MS = 50L
        const val ROW = 40
        const val FOUR = 4
    }
}
