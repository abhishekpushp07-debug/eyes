package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The evening ends when its last words can have been read. After that nobody can scroll back to them. */
internal class LastReadingTest {
    private val fixture = sample()
    private val title = fixture.first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val friend = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
    private val me = title.cast.contacts.first { it.kind == ContactKind.ME }

    private fun evening(vararg last: Op): EpisodePack =
        EpisodePack(fixture.second.header, listOf(Op.Enter(chat), *last, Op.Lock("End", true))).withHashes()

    private fun said(letters: Int): Op = Op.Say(friend.id, Body.Text("x".repeat(letters)))

    private val SessionState.last: Item?
        get() = view.items(chat).lastOrNull()

    /** Time passes in small steps until it is [done]. An evening that never gets there says so after a minute. */
    private fun VirtualDirector<*, *>.passes(
        done: () -> Boolean,
        each: () -> Unit = {},
    ) {
        repeat(MINUTE) {
            if (done()) return
            each()
            advance(TICK)
        }
        error("The evening stands still")
    }

    /** He goes on with his own line as soon as he can. */
    private fun VirtualDirector<*, *>.untilTheLastRow(session: TitleSession) =
        passes({ session.state.value.view.ended }) {
            if (session.state.value.director.ready != null) session.intent(Intent.Play(Input.Send))
        }

    /** From the last row on the glass until the lock lies over it. */
    private fun VirtualDirector<*, *>.untilTheLock(
        session: TitleSession,
        each: () -> Unit = {},
    ): Long {
        untilTheLastRow(session)
        val from = nowMs
        passes({ session.state.value.director.ending != null }) {
            assertEquals(DirectorMode.HOLDING, session.state.value.director.mode)
            each()
        }
        return nowMs - from
    }

    /** Unlike `perform` no time passes by it. */
    private fun SessionClock.at(intent: Intent) {
        director.intent(intent)
        advance(NOW)
    }

    private fun stays(
        pack: EpisodePack,
        pace: Pace = Pace.NORMAL,
    ): Long =
        (title to pack).sessionClock().use { time ->
            time.at(Intent.Unlock())
            time.at(Intent.SetPace(pace))
            time.at(Intent.Focus(chat))
            time.untilTheLock(time.director)
        }

    @Test
    fun aShortLastMessageStaysAsLongAsBefore() = assertEquals(HOLD_MS, stays(evening(said(SHORT))))

    @Test
    fun aLongOneStaysUntilItIsRead() = assertEquals(slowly(LONG), stays(evening(said(LONG))))

    @Test
    fun whatIsSaidBeforeItHasHadItsTime() = assertEquals(slowly(LONG), stays(evening(said(LONG), said(LONG))))

    /** Whoever has sent his own line had read what stood above it. Only what comes then needs its time. */
    @Test
    fun afterHisOwnLineOnlyWhatFollowsCounts() {
        val mine = Op.Say(me.id, Body.Text("y".repeat(SHORT)))
        val then = Op.Narrate(listOf("z".repeat(SHORT)))
        assertEquals(slowly(SHORT + SHORT), stays(evening(said(LONG), mine, then)))
    }

    /** The phone rests in the middle of an evening. He comes back to the same chat and reads on there, so nothing waits for him. */
    @Test
    fun aLockInTheMiddleWaitsForNoReading() =
        (title to evening(said(LONG), Op.Lock("Later", false), said(SHORT))).sessionClock().use { time ->
            time.at(Intent.Unlock())
            time.at(Intent.Focus(chat))
            val words = "x".repeat(LONG)
            val state = { time.director.state.value }
            time.passes({ ((state().last as? Item.Bubble)?.body as? Body.Text)?.text == words })
            val from = time.nowMs
            time.passes({ state().director.locked })
            assertEquals(HOLD_MS, time.nowMs - from)
        }

    /** Something happens in the house. It stands under the message that he still reads. */
    @Test
    fun whatHappensAfterItCountsToo() {
        val then = Op.Narrate(listOf("z".repeat(SHORT)))
        assertEquals(slowly(LONG + SHORT), stays(evening(said(LONG), then)))
    }

    /** What came last stands in this chat. The long message in the other one he has read there, and it holds nobody here. */
    @Test
    fun aMessageInAnotherChatDoesNotCount() {
        val other =
            title.cast.threads
                .map { OpContext.InThread(it.id) }
                .first { it != chat }
        val here = Op.Narrate(listOf("z".repeat(SHORT)))
        (title to evening(Op.Enter(other), said(LONG), Op.Enter(chat), here)).sessionClock().use { time ->
            val state = { time.director.state.value }
            time.at(Intent.Unlock())
            time.passes({ state().view.ended }) {
                val called = state().director.nudge?.context
                if (called != null) time.at(Intent.Focus(called))
            }
            assertTrue(time.untilTheLock(time.director) <= HOLD_MS)
        }
    }

    /** The story notes something for itself, and it lies in another chat. Nobody sees it, and the message still needs its time. */
    @Test
    fun aFactThatNobodySeesHidesNoMessage() {
        val other =
            title.cast.threads
                .map { OpContext.InThread(it.id) }
                .first { it != chat }
        val fact = Op.Sys(SysEvent(StoryEvents.silent.first(), mapOf("text" to "z".repeat(LONG))))
        assertEquals(slowly(LONG), stays(evening(said(LONG), fact)))
        assertEquals(slowly(LONG), stays(evening(said(LONG), Op.Enter(other), fact)))
    }

    @Test
    fun whoPlaysFastWaitsLessAndAnInstantOneNotAtAll() {
        val fast = (slowly(LONG) * title.manifest.pacing.fastMultiplier).toLong()
        assertEquals(fast, stays(evening(said(LONG)), Pace.FAST))
        assertEquals(NOW, stays(evening(said(LONG)), Pace.INSTANT))
    }

    /** Wherever in the last seconds his finger comes or goes: from then on there is the whole time again. */
    @Test
    fun whileHeStillReadsTheEveningDoesNotEnd() {
        for (moment in listOf(TICK, HOLD_MS - TICK, HOLD_MS + TICK, slowly(LONG) - TICK)) {
            assertEquals(moment + slowly(LONG), readsOnAt(moment, evening(said(LONG)), slowly = false))
            assertEquals(moment + QUICK * slowly(LONG), readsOnAt(moment, evening(said(LONG)), slowly = true))
        }
        assertEquals(TICK + HOLD_MS, readsOnAt(TICK, evening(said(SHORT)), slowly = false))
        val fast = (slowly(LONG) * title.manifest.pacing.fastMultiplier).toLong()
        assertEquals(TICK + fast, readsOnAt(TICK, evening(said(LONG)), slowly = false, pace = Pace.FAST))
    }

    @Test
    fun beforeTheLastWordsThereIsNothingToReadOn() =
        (title to evening(said(LONG), said(LONG))).sessionClock().use { time ->
            time.at(Intent.Unlock())
            time.at(Intent.Focus(chat))
            val from = time.nowMs
            time.at(Intent.ReadOn(slowly = true))
            time.untilTheLock(time.director)
            val with = time.nowMs - from
            (title to evening(said(LONG), said(LONG))).sessionClock().use { plain ->
                plain.at(Intent.Unlock())
                plain.at(Intent.Focus(chat))
                val began = plain.nowMs
                plain.untilTheLock(plain.director)
                assertEquals(plain.nowMs - began, with)
            }
        }

    private fun readsOnAt(
        moment: Long,
        pack: EpisodePack,
        slowly: Boolean,
        pace: Pace = Pace.NORMAL,
    ): Long =
        (title to pack).sessionClock().use { time ->
            time.at(Intent.Unlock())
            time.at(Intent.SetPace(pace))
            time.at(Intent.Focus(chat))
            var passed = NOW
            time.untilTheLock(time.director) {
                if (passed == moment) time.at(Intent.ReadOn(slowly))
                passed += TICK
            }
        }

    /** The app is gone in the middle of it. When he is back he reads it from the beginning. */
    @Test
    fun afterAKilledAppItHasItsTimeAgain() {
        val pack = evening(said(LONG))
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.untilTheLastRow(session)
            rig.time.advance(slowly(LONG) - HOLD_MS)
            assertNull(session.state.value.director.ending)
            session.intent(Intent.Pause)
            rig.time.advance(NOW)
            rig.close(session)
            val again = rig.open()
            assertEquals("x".repeat(LONG), ((again.state.value.last as Item.Bubble).body as Body.Text).text)
            assertEquals(slowly(LONG), rig.time.untilTheLock(again))
        }
    }

    /** Twenty-four letters in a second are quick. The last ones he may read more slowly. */
    private fun slowly(letters: Int): Long = letters * SECOND_MS / CPS * SLOW / QUICK

    private companion object {
        const val SHORT = 24
        const val LONG = 240
        const val HOLD_MS = 2_000L
        const val SECOND_MS = 1_000L
        const val CPS = 24
        const val SLOW = 3
        const val QUICK = 2
        const val NOW = 0L
        const val TICK = 10L
        const val MINUTE = 6_000
    }
}
