package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.CallStory.Companion.asha
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.HALF
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.director.DirectorMode
import studio.engine.director.NoticeKind
import studio.engine.director.Recap
import studio.engine.query.CallLog.Way
import studio.engine.query.callLog
import studio.engine.query.callWords
import studio.engine.query.calls
import studio.engine.save.AtomicStore
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.engine.session.callLine
import studio.engine.session.callScript
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The same person rings on two phones. Each has a chat with him and a line of its own. */
internal class PhonesCallTest {
    private val hour = HandOverStory()
    private val chat = listOf(ASH, KIT).associateWith { thread(it, "ravi", ThreadKind.CHAT, asha, ravi) }
    private val line = listOf(ASH, KIT).associateWith { thread(it, "call-ravi", ThreadKind.CALL, ravi) }
    private val title =
        hour.title(AttentionMode.FREE).copy(
            cast = Cast(listOf(asha, ravi), chat.values + line.values),
            tables =
                mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(listOf(ASH, KIT).map(::phone)))),
        )
    private val rings = listOf(enter(chat, ASH), ravi.says("Pick up"), event("incoming"))
    private val elsewhere = listOf(hour.handOver(KIT, ELEVEN), enter(chat, KIT), ravi.says("Here"))
    private val back = hour.handOver(ASH, ELEVEN + HALF)
    private val spoken = listOf(enter(line, ASH), ravi.says("At last"), ended())

    private fun phone(id: PhoneId) = Device(id, ContactId(id.value), listOf(chat, line).map { it.getValue(id).id })

    private fun thread(
        phone: PhoneId,
        name: String,
        kind: ThreadKind,
        vararg members: Contact,
    ) = ThreadDef(ThreadId("$phone-$name"), "$phone/$name", kind, "Ravi", AppId("chat"), members.map { it.id })

    private fun enter(
        place: Map<PhoneId, ThreadDef>,
        phone: PhoneId,
    ) = Op.Enter(at(place, phone))

    private fun at(
        place: Map<PhoneId, ThreadDef>,
        phone: PhoneId,
    ) = OpContext.InThread(place.getValue(phone).id)

    private fun story(
        ops: List<Op>,
        away: List<PhoneTurns.Away> = emptyList(),
    ): EpisodePack = hour.phones(ops + Op.Lock("End", true), away)

    private fun SessionState.ways() = callLog().calls.map { it.way }

    /** Nothing of a call: not on the screen, not in the ear, not in the list and with no way to it. */
    private fun SessionState.isQuiet() {
        assertEquals(CallState.Idle, call)
        assertNull(callScript)
        assertNull(callLine)
        assertTrue(callWords().isEmpty())
        assertTrue(ways().isEmpty())
    }

    @Test
    fun aRingingCallIsLaidDownWithItsPhone() {
        (title to story(rings + elsewhere + back + spoken)).sessionClock().use { time ->
            val rung = mutableListOf<PhoneId>()
            time.observe(time.director.cues) { if (it.id == "call") rung += held(time.director.state.value) }
            time.perform(Intent.Unlock())
            val frames = time.timeline()
            val first = frames.first { it.state.call is CallState.Ringing }
            assertEquals(ASH, held(first.state))
            // Two whole rings are heard before the phone goes out of the hand.
            assertTrue(frames.first { held(it.state) == KIT }.atMs - first.atMs >= TWO_RINGS_MS)
            time.perform(Intent.Unlock())
            for (frame in time.timeline().filter { held(it.state) == KIT }) frame.state.isQuiet()
            val again = time.director.state.value
            assertEquals(ASH, held(again))
            assertEquals(CallState.Idle, again.call)
            assertEquals(listOf(Way.Missed), again.ways())
            assertEquals(SINGLE, again.callLog().unseen)
            // The story goes on with the same call, so it rings there once more and is one row in the list.
            time.perform(Intent.Unlock())
            assertIs<CallState.Ringing>(time.director.state.value.call)
            time.perform(Intent.Focus(time.director.state.value.callLine))
            assertEquals(
                listOf(Way.Answered),
                time.director.state.value
                    .ways(),
            )
            assertTrue(rung.all { it == ASH }, "$rung")
        }
    }

    /** The row of the change stands on the line itself. A restore must not take it for a voice. */
    @Test
    fun anOpenCallIsLaidDownWithItsPhoneAlsoAfterARestore() {
        val open = listOf(event("incoming"), enter(line, ASH), ravi.says("Listen"))
        val pack = story(rings.dropLast(SINGLE) + open + elsewhere + back + spoken)
        SaveRig(
            AtomicStore(MemoryFileSpace()),
            source =
                SamplePacks {
                    _,
                    _,
                    ->
                    title to pack.withHashes()
                },
        ).use { rig ->
            var session = rig.open()
            session.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            session.intent(Intent.Focus(session.state.value.callLine))
            rig.time.advance(SOON_MS)
            assertIs<CallState.Connected>(session.state.value.call)
            rig.time.advanceUntilIdle()
            repeat(PHONES) {
                assertEquals(KIT, held(session.state.value))
                session.state.value.isQuiet()
                rig.close(session)
                session = rig.open()
                rig.time.advanceUntilIdle()
            }
            session.intent(Intent.Unlock())
            // A line has come on the second phone when the game is closed. The call is no less gone.
            while ("Here" !in session.state.value.texts(at(chat, KIT))) rig.time.advance(STEP_MS)
            rig.close(session)
            session = rig.open()
            rig.time.advance(NOW)
            assertEquals(KIT, held(session.state.value))
            session.state.value.isQuiet()
            rig.time.advanceUntilIdle()
            session.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            assertEquals(ASH, held(session.state.value))
            assertEquals(at(line, ASH), session.state.value.callLine)
            session.intent(Intent.Focus(at(line, ASH)))
            rig.time.advanceUntilIdle()
            assertEquals(listOf(Way.Answered), session.state.value.ways())
            rig.close(session)
        }
    }

    @Test
    fun hisCallIsTakenOnTheLineOfThePhoneItRingsOn() {
        val here = listOf(event("incoming"), enter(line, KIT), ravi.says("Kit?"), ended())
        val turn = listOf(hour.handOver(KIT, ELEVEN), enter(chat, KIT))
        (title to story(rings + spoken + turn + here)).sessionClock().use { time ->
            for (phone in listOf(ASH, KIT)) {
                time.perform(Intent.Unlock())
                val frame = time.director.state.value
                assertEquals(phone, held(frame))
                assertIs<CallState.Ringing>(frame.call)
                assertEquals(at(line, phone), frame.callLine)
                assertEquals(
                    NoticeKind.CALL,
                    frame.director.notices
                        .last()
                        .kind,
                )
                time.perform(Intent.Focus(frame.callLine))
            }
            val last = time.director.state.value
            assertEquals(listOf(Way.Answered), last.ways())
            assertEquals(PHONES, last.view.calls().size)
            val said =
                time.timeline().map { it.state }.filter { it.call is CallState.Connected }.flatMapTo(mutableSetOf()) {
                    it.callWords().map { row -> held(it) to row.text() }
                }
            assertEquals(setOf(ASH to "At last", KIT to "Kit?"), said)
            // Once it is closed he stands where he was before, not on a dead line.
            val after = time.timeline().map { it.state }.filter { it.call == CallState.Idle }
            assertTrue(after.none { it.director.focus in listOf(ASH, KIT).map { phone -> at(line, phone) } })
        }
    }

    /** He missed him on one phone and spoke with him on the other. That is no call that was taken after all. */
    @Test
    fun aRingOnOnePhoneIsNotAnsweredOnAnother() {
        val here = listOf(hour.handOver(KIT, ELEVEN), enter(line, KIT), ravi.says("Kit?"), ended())
        (title to story(rings + here)).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(at(line, KIT)))
            val view = time.director.state.value.view
            assertEquals(listOf(Way.Missed, Way.Answered), view.calls().map { it.way })
            assertEquals(listOf(Way.Missed), view.calls().filter { it.phone == ASH }.map { it.way })
            assertEquals(listOf(Way.Answered), view.calls().filter { it.phone == KIT }.map { it.way })
        }
    }

    /** What rang while the phone lay away does not ring when it is taken up. It stands in its own list. */
    @Test
    fun aCallThatCameMeanwhileIsOnlyInItsOwnList() {
        val before = listOf(enter(chat, ASH), ravi.says("Before"), hour.handOver(KIT, ELEVEN))
        val block = listOf(enter(chat, KIT), event("incoming"), event("missed"))
        val away = PhoneTurns.Away(KIT, before.size, before.size + block.lastIndex)
        (title to story(before + block + ravi.says("Here"), listOf(away))).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.Unlock())
            val frames = time.timeline().map { it.state }
            assertTrue(frames.all { it.call == CallState.Idle })
            assertTrue(frames.filter { held(it) == ASH }.all { it.ways().isEmpty() })
            assertTrue(frames.filter { held(it) == KIT }.all { it.ways() == listOf(Way.Missed) })
        }
    }

    /** Two chats have the same name at their heads. A banner on this phone means the one that lies here, also when it is read again. */
    @Test
    fun aBannerMeansTheChatOnThePhoneInHand() = listOf(false, true).forEach(::banner)

    private fun banner(reopened: Boolean) {
        val banners = Op.Sys(SysEvent("banners", mapOf("list" to "\"Ravi: Look\"")))
        val before = listOf(enter(chat, ASH), ravi.says("Before"), hour.handOver(KIT, ELEVEN), enter(chat, KIT))
        val pack =
            story(
                before + Op.Lock("Rest", false) + banners + Op.Lock("Pause", false) + ravi.says("Here"),
            ).withHashes()
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
            var session = rig.open()
            repeat(PHONES) {
                session.intent(Intent.Unlock())
                rig.time.advanceUntilIdle()
            }
            if (reopened) {
                rig.close(session)
                session = rig.open()
            }
            session.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            repeat(PHONES) {
                val shown =
                    session.state.value.director.notices
                        .map { it.context to it.preview }
                assertEquals(listOf(at(chat, KIT) to "Ravi: Look"), shown)
                rig.close(session)
                rig.time.advance(Recap.RETURN_AFTER_MS + STEP_MS)
                session = rig.open()
                rig.time.advanceUntilIdle()
                val missed = assertNotNull(session.state.value.restoredRecap).lastNotices
                assertEquals(setOf<Any>(at(chat, KIT)), missed.map { it.context }.toSet())
            }
            rig.close(session)
        }
    }

    /** Somebody else takes the same phone while it rings. When the game is opened again it is silent. */
    @Test
    fun aRingEndsWhenAnotherPersonTakesThePhone() {
        val guest = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "$ASH", "holder" to ravi.id.value)), ELEVEN)
        val pack = story(rings + guest + ravi.says("Here")).withHashes()
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
            var session = rig.open()
            session.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            repeat(PHONES) {
                assertTrue(session.state.value.director.locked)
                assertEquals(CallState.Idle, session.state.value.call)
                rig.close(session)
                session = rig.open()
                rig.time.advanceUntilIdle()
            }
            rig.close(session)
        }
    }

    /** Only its length is told. It rings until he takes it, on the line of this phone. */
    @Test
    fun aCallWithoutWordsAsksHimOnTheLineOfThisPhone() {
        val here = listOf(hour.handOver(KIT, ELEVEN), enter(chat, KIT), event("incoming"), ended())
        (title to story(listOf(enter(chat, ASH), ravi.says("Before")) + here)).sessionClock().use { time ->
            repeat(PHONES) { time.perform(Intent.Unlock()) }
            val frame = time.director.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, frame.director.mode)
            assertEquals(
                at(line, KIT),
                frame.director.notices
                    .last()
                    .context,
            )
        }
    }

    /** He dials by his own hand on the second phone, so the story waits on the line of that one. */
    @Test
    fun heDialsFromThePhoneInHisHand() {
        val before = listOf(enter(chat, ASH), ravi.says("Before"), hour.handOver(KIT, ELEVEN), enter(chat, KIT))
        val plain = story(before + event("dialing") + enter(line, KIT) + ravi.says("Yes?") + ended())
        val byHand = mapOf("stage.${before.size}" to buildJsonObject { put("hand", "call") })
        val pack = EpisodePack(plain.header, plain.ops, direction = byHand).withTables(plain.tables)
        (title to pack).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.Unlock())
            val frame = time.director.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, frame.director.mode)
            assertEquals(at(line, KIT), frame.callLine)
            time.perform(Intent.Focus(at(line, KIT)))
            assertEquals(
                listOf(Way.Placed),
                time.director.state.value
                    .ways(),
            )
        }
    }

    private companion object {
        const val PHONES = 2
        const val TWO_RINGS_MS = 6_000L
        const val SOON_MS = 1_000L
        const val STEP_MS = 100L
        const val NOW = 0L
    }
}
