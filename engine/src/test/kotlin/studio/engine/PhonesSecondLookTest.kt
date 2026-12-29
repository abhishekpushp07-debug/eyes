package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What stands on the screen decides which phone may be known: never the next one early, never the last one again. */
internal class PhonesSecondLookTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val ash = PhoneId("ash")
    private val kit = PhoneId("kit")

    @Test
    fun everyMomentOfPlayKnowsOnlyThePhoneOnTheScreen() {
        for (pace in Pace.entries) for (focus in listOf(chat, null)) play(pace, focus)
    }

    private fun play(
        pace: Pace,
        focus: OpContext?,
    ) = (fixture.first to episode()).sessionClock().use { time ->
        assertEquals(ash, held(time.director.state.value))
        time.perform(Intent.SetPace(pace))
        time.perform(Intent.Unlock())
        time.perform(Intent.Focus(focus))
        time.followNotices()
        time.timeline().forEach { it.state.check("$pace $focus ${it.atMs}") }
        assertEquals(kit, held(time.director.state.value))
    }

    /** The opening lock lets rows through, a lock in the middle does not. There the phone changes after it was opened. */
    @Test
    fun aHandOverBehindALockWaitsUntilItIsOpened() {
        val ops = listOf(Op.Enter(chat), say("Before"), Op.Lock("Night", false), handOver("kit"), say("After"))
        (fixture.first to pack(ops + Op.Lock("End", true))).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            assertTrue(time.director.state.value.director.locked)
            assertEquals(ash, held(time.director.state.value))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            time.timeline().forEach { it.state.check("${it.atMs}") }
            assertEquals(kit, held(time.director.state.value))
        }
    }

    @Test
    fun aRoadThatWasNotTakenNeverTouchesThePhone() {
        val roads =
            listOf("Stay" to emptyList(), "Give" to listOf(handOver("kit"), say("After"))).map { (label, outcome) ->
                OptionDef(label, say = "$label it", outcome = outcome)
            }
        val question = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Which?", null, roads)
        val ops = listOf(Op.Enter(chat), say("Before"), Op.Ask(NONE), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, ops, listOf(question)).phones()
        for ((road, phone) in listOf(ash, kit).withIndex()) {
            (fixture.first to pack).sessionClock().use { time ->
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(chat))
                time.perform(Intent.Play(Input.Choose(NONE, road)))
                time.timeline().forEach { it.state.check("road $road ${it.atMs}") }
                assertEquals(phone, held(time.director.state.value), "road $road")
            }
        }
    }

    @Test
    fun pausingAndHurryingNeverRunAhead() {
        (fixture.first to episode()).sessionClock().use { time ->
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(chat))
            repeat(STEPS) {
                time.advance(TICK)
                time.director.intent(Intent.Pause)
                time.advance(TICK)
                time.director.state.value
                    .check("paused $it")
                time.director.intent(Intent.Resume)
                time.advance(TICK)
                if (it % HURRY == NONE) time.director.intent(Intent.Hurry)
                time.advance(NOW)
                time.director.state.value
                    .check("resumed $it")
            }
            assertEquals(kit, held(time.director.state.value))
        }
    }

    @Test
    fun closingAtAnyMomentBringsTheSamePhoneBack() {
        val source = SamplePacks { _, _ -> fixture.first to episode().withHashes() }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            var session = rig.open()
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            repeat(RELOADS) {
                rig.time.advance(LONG_TICK * it)
                val before = session.state.value
                if (before.status == SessionStatus.EPISODE_ENDED) return@repeat
                before.check("before $it")
                rig.close(session)
                session = rig.open()
                val after = session.state.value
                after.check("after $it")
                assertEquals(before.view.revealed, after.view.revealed)
                assertEquals(held(before), held(after), "reload $it")
                session.intent(Intent.Resume)
                session.intent(Intent.Focus(chat))
            }
            assertEquals(kit, held(session.state.value))
            rig.close(session)
        }
    }

    @Test
    fun theNextEpisodeAndAReplayBeginWithTheirOwnPhone() =
        finished { rig, session ->
            val frames = mutableListOf<SessionState>()
            rig.time.observe(session.state) { frames.add(it) }
            session.intent(Intent.StartEpisode(SECOND))
            rig.time.advance(NOW)
            assertEquals(SECOND, session.state.value.episode.episode)
            session.intent(Intent.RestartEpisode)
            rig.time.advanceUntilIdle()
            for (frame in frames) {
                val phone = held(frame)
                if (frame.episode.episode == SECOND) assertEquals(ash, phone) else assertEquals(kit, phone)
            }
            assertTrue(frames.any { it.episode.episode == SECOND })
            rig.close(session)
        }

    private fun finished(look: (SaveRig, TitleSession) -> Unit) {
        val source =
            SamplePacks { id, number ->
                fixture.first to EpisodePack(sample(id, number).second.header, story).phones().withHashes()
            }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.advanceUntilIdle()
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            look(rig, session)
        }
    }

    private fun SessionState.check(hint: String) {
        val texts = view.items(chat).filterIsInstance<Item.Bubble>().map { (it.body as Body.Text).text }
        val phone = held(this)
        if ("Before" !in texts) assertEquals(ash, phone, hint)
        if ("After" in texts) assertEquals(kit, phone, hint)
        if (director.mode == DirectorMode.WAITING_FOCUS && texts.isEmpty()) assertEquals(ash, phone, hint)
        assertEquals(phone, Phones.handAt(this, Int.MAX_VALUE)?.phone, hint)
        assertEquals(ash, Phones.handAt(this, NONE)?.phone, hint)
    }

    private fun held(frame: SessionState): PhoneId = assertNotNull(Phones.inHand(frame)).phone

    private val story: List<Op>
        get() = listOf(Op.Enter(chat), say("First"), say("Before"), handOver("kit"), say("After"), Op.Lock("End", true))

    private fun say(text: String) = Op.Say(thread.members.last(), Body.Text(text))

    private fun handOver(to: String) = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to to, "holder" to to)))

    private fun episode() = pack(story)

    private fun pack(ops: List<Op>) = EpisodePack(fixture.second.header, ops).phones()

    private fun EpisodePack.phones() =
        withTables(mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(ash, ContactId("ash")))))

    private companion object {
        const val NONE = 0
        const val NOW = 0L
        const val SECOND = 2
        const val STEPS = 80
        const val HURRY = 9
        const val TICK = 97L
        const val LONG_TICK = 431L
        const val RELOADS = 40
    }
}
