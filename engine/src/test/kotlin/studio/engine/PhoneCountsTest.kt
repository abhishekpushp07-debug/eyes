package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.HALF
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.TwoPhones.Companion.FEW
import studio.engine.TwoPhones.Companion.MIDNIGHT
import studio.engine.TwoPhones.Companion.NIGHT_ASH
import studio.engine.TwoPhones.Companion.NIGHT_END
import studio.engine.TwoPhones.Companion.NIGHT_KIT
import studio.engine.TwoPhones.Companion.PHONES
import studio.engine.TwoPhones.Companion.ROUNDS
import studio.engine.director.Cue
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.Recap
import studio.engine.director.RevealedWorld
import studio.engine.director.silent
import studio.engine.phone.Phones
import studio.engine.phone.hasHeld
import studio.engine.phone.holds
import studio.engine.phone.inHand
import studio.engine.phone.rowsInHand
import studio.engine.query.DayBreaks
import studio.engine.query.Selectors
import studio.engine.query.incomingMessages
import studio.engine.query.unreadCount
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.advance
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.history
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Ten messages on each of two phones. The player sees, counts and hears only the one in his hand. */
internal class PhoneCountsTest {
    private val two = TwoPhones()
    private val hour = two.hour

    @Test
    fun afterEveryChangeOnlyThePhoneInHandCounts() {
        (two.title() to two.pack()).sessionClock().use { time ->
            val cues = mutableListOf<Pair<Long, Cue>>()
            time.observe(time.director.cues) { cues.add(time.nowMs to it) }
            val came = mutableMapOf(ASH to START, KIT to START)
            for (turn in START..ROUNDS * PHONES) {
                val from = if (turn % PHONES == START) ASH else KIT
                time.perform(Intent.Unlock())
                if (turn < ROUNDS * PHONES) came[from] = came.getValue(from) + FEW
                val state = time.director.state.value
                assertEquals(if (from == ASH) KIT else ASH, held(state))
                assertEquals(two.at(turn), Phones.clock(state))
                state.shows(came)
                for (phone in came.keys) assertEquals(came[phone], Phones.unread(state, phone), "$phone at $turn")
            }
            assertEquals(listOf(FEW * ROUNDS, FEW * ROUNDS), came.values.toList())
            time.perform(Intent.Unlock())
            assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
            val frames = time.timeline()
            for (frame in frames) assertTrue(frame.state.placesOfNotices().all { it == held(frame.state) })
            // One sound for each message and one for the end. A notice that is there again makes none.
            assertEquals(came.values.sum().inc(), cues.size)
            val changes = frames.zipWithNext().filter { (old, new) -> held(old.state) != held(new.state) }
            assertTrue(changes.none { (_, new) -> cues.any { it.first == new.atMs } })
        }
    }

    private fun SessionState.shows(came: Map<PhoneId, Int>) {
        val here = held(this)
        val rows = rows()
        assertTrue(rows.all { two.owner(it.row.id) == here })
        assertEquals(came[here], rows.sumOf { it.row.unread })
        assertEquals(
            came[here],
            view.raw.cast.threads
                .sumOf { unreadCount(it.id) },
        )
        assertEquals(came[here], view.incomingMessages().values.sumOf { it.size })
        assertEquals(List(came.getValue(here)) { here }, placesOfNotices())
        for (thread in view.raw.cast.threads) {
            assertEquals(two.owner(thread.id) == here, Phones.holds(this, OpContext.InThread(thread.id)))
        }
        assertTrue(Phones.holds(this, OpContext.InScene))
        // A row of an app belongs to the phone on which it came.
        for (seq in SINGLE..view.revealed) {
            val came = Phones.handAt(this, seq)?.phone
            assertEquals(came == here, Phones.holds(this, OpContext.InApp(AppId("notes")), seq))
        }
    }

    private fun SessionState.rows() = runBlocking { Selectors(MutableStateFlow(this@rows)).conversationRows.first() }

    private fun <T> List<T>.changes(): List<T> = filterIndexed { index, value -> value != getOrNull(index.dec()) }

    private fun SessionState.placesOfNotices() = director.notices.map { two.owner(it.context.chat) }

    /** Nothing is cleared at a change. What was not opened waits there, as it was. */
    @Test
    fun aNoticeLeftOpenIsThereAgain() {
        (two.title() to two.pack()).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            val left = time.timeline().last { held(it.state) == ASH }.state
            assertEquals(FEW, left.director.notices.size)
            assertEquals(
                START,
                time.director.state.value.director.notices.size,
            )
            time.perform(Intent.Unlock())
            assertEquals(left.director.notices, time.director.state.value.director.notices)
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(hour.old))
            time.advance(START.toLong())
            assertEquals(
                START,
                time.director.state.value.director.notices.size,
            )
        }
    }

    /** No script does this. If a pack does, nobody waits for a line on a phone that he cannot open. */
    @Test
    fun aLineOnThePhoneThatLiesElsewhereIsPassedInSilence() {
        val ops =
            listOf(
                Op.Enter(hour.old),
                hour.line(hour.old, "Before", ELEVEN),
                hour.handOver(KIT, ELEVEN + SINGLE.toLong()),
                Op.Enter(hour.old),
                hour.line(hour.old, "Lost", ELEVEN + HALF),
                Op.Say(hour.me, Body.Text("Sent")),
                Op.Enter(hour.one),
                hour.line(hour.one, "Here", ELEVEN + PHONES.toLong()),
                hour.handOver(ASH, null),
                Op.Lock("End", true),
            )
        for (mode in AttentionMode.entries) {
            (two.title(mode) to hour.phones(ops)).sessionClock().use { time ->
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(hour.old))
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(hour.one))
                val frames = time.timeline().map { it.state }
                val there = frames.last { held(it) == KIT }
                assertEquals(listOf("Here"), there.texts(hour.one), "$mode")
                assertEquals(SINGLE, Phones.unread(there, ASH))
                assertTrue(frames.none { it.view.storyClock == ELEVEN + HALF })
                assertTrue(frames.filter { held(it) == KIT }.none { state -> ASH in state.placesOfNotices() })
                val back = time.director.state.value
                assertEquals(ASH, held(back))
                assertEquals(listOf("Before", "Lost", "Sent"), back.texts(hour.old))
                assertEquals(PHONES, Phones.unread(back, ASH))
                assertEquals(ELEVEN + PHONES.toLong(), Phones.clock(back))
            }
        }
    }

    /** A finished evening is read in larger steps than it was played. What came to the phone that lay away is no different. */
    @Test
    fun aJournalPassesTheSameLinesInSilence() {
        val before = listOf(Op.Enter(hour.old), hour.line(hour.old, "Before", ELEVEN), hour.handOver(KIT, ELEVEN))
        val lost = listOf("Lost", "Lost too").map { hour.line(hour.old, it, ELEVEN + HALF) }
        val here = listOf(Op.Enter(hour.one), hour.line(hour.one, "Here", ELEVEN + PHONES.toLong()), Op.Ask(START))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("Go")))
        val ops = before + Op.Enter(hour.old) + lost + here + Op.Lock("End", true)
        val pack = hour.phones(ops, questions = listOf(ask))
        val start = World.start(two.title(), pack)
        val journal = Journal(persistentListOf(Input.Choose(START, START)))
        val played = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step.world
        assertEquals(ELEVEN + PHONES.toLong(), played.clock)
        assertEquals(played, Replayer.history(pack, start, journal))
    }

    /** The clock goes back over midnight with the phone, and the date with it. */
    @Test
    fun oneNightIsToldOnTwoPhones() {
        (two.title() to two.night()).sessionClock().use { time ->
            repeat(PHONES + SINGLE) { time.perform(Intent.Unlock()) }
            val frames = time.timeline().map { it.state }.filter { it.view.storyClock != null }
            val clocks = NIGHT_ASH.map { ASH to it } + NIGHT_KIT.map { KIT to it } + (ASH to NIGHT_END)
            assertEquals(clocks, frames.map { held(it) to checkNotNull(Phones.clock(it)) - MIDNIGHT }.changes())
            val before = (MIDNIGHT + NIGHT_KIT.first()).date
            val names =
                frames.map {
                    DayBreaks
                        .Labels(
                            checkNotNull(it.view.storyDate),
                            Lexicon(emptyMap()),
                        ).label(before)
                }
            assertEquals(listOf("Today", "Yesterday", "Today", "Yesterday"), names.changes())
            val stamps =
                frames
                    .flatMap { frame -> frame.rows().filter { it.row.id in listOf(hour.old.id, hour.one.id) } }
                    .filter { it.row.preview in listOf("ash", "kit") }
                    .map { it.row.id to it.time }
            assertEquals(
                listOf(hour.old.id to listOf("23:50", "00:20", "00:30"), hour.one.id to listOf("23:55", "00:05")),
                stamps.distinct().groupBy({ it.first }, { it.second }).toList(),
            )
            for (frame in frames) {
                assertTrue(frame.rows().all { two.owner(it.row.id) == held(frame) })
                assertTrue(frame.placesOfNotices().all { it == held(frame) })
            }
            for (chat in listOf(hour.old, hour.one)) {
                val rows = frames.last().view.items(chat)
                val days = rows.indices.filter { rows[it].seq > START }.mapNotNull(rows::dayBreak)
                assertEquals(listOf(before, MIDNIGHT.date), days)
            }
        }
    }

    /** Nor does anything call him to a question there. */
    @Test
    fun aQuestionOnThePhoneThatLiesElsewhereIsNotAnnounced() {
        val show = listOf(OptionDef("Show", pins = listOf(PinId("P01"))))
        val question = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, show)
        for ((chat, place) in listOf(hour.old to null, hour.one to hour.one)) {
            val before = listOf(Op.Enter(hour.old), hour.line(hour.old, "Before", ELEVEN), hour.handOver(KIT, ELEVEN))
            val ops = before + listOf(Op.Enter(chat), hour.line(chat, "Here"), Op.Ask(START), Op.Lock("End", true))
            (two.title() to hour.phones(ops, questions = listOf(question))).sessionClock().use { time ->
                repeat(PHONES) { time.perform(Intent.Unlock()) }
                time.perform(Intent.Focus(chat))
                val state = time.director.state.value
                assertEquals(KIT, held(state))
                assertEquals(place, state.decisionContext)
            }
        }
    }

    /** A row of an app lies on the phone it came to, and so does its notice. A scene is nobody's, so every phone knows it. */
    @Test
    fun aRowOfAnAppHasItsPhoneAndASceneHasNone() {
        val notes = OpContext.InApp(AppId("notes"))

        fun note(label: String) = Op.Sys(SysEvent("reminder", mapOf("label" to label)), ELEVEN)
        val before = listOf(Op.Enter(OpContext.InScene), Op.Narrate(listOf("A door.")), Op.Enter(notes), note("Tea"))
        val ops = before + listOf(hour.handOver(KIT, ELEVEN), Op.Enter(notes), note("Rice"), Op.Lock("End", true))
        val pack = hour.phones(ops)
        val world = CheckedVm.run(pack, World.start(two.title(), pack)).world
        val seqs =
            world.timelines
                .getValue(notes)
                .filterNot { it.silent }
                .map { it.seq }
        for ((index, row) in seqs.withIndex()) {
            val notices =
                seqs
                    .take(
                        index.inc(),
                    ).map { Notice(notes, null, "", NoticeKind.SYSTEM, it) }
                    .toPersistentList()
            val played = DirectorState(notices = notices, recap = Recap(notices, START.toLong()))
            val view = RevealedWorld(world, row, pack)
            assertEquals(listOf(row), view.rowsInHand(notes).map { it.seq })
            assertEquals(SINGLE, view.rowsInHand(OpContext.InScene).size)
            val broken =
                SessionState(
                    view,
                    DirectorState(),
                    SessionStatus.FAULTED,
                ).advance(played, view, restart = false, accepted = false)
            for (screen in listOf(view.inHand(played), broken.director)) {
                assertEquals<List<Notice>>(listOf(notices[index]), screen.notices)
                assertEquals<List<Notice>?>(listOf(notices[index]), screen.recap?.lastNotices)
            }
            // The machine knows the change before the player does.
            assertEquals(index == SINGLE, view.hasHeld(hour.one.id))
            // Nobody has listed a line that was never used. Its name says whose it is.
            assertEquals(
                listOf(index == START, index == SINGLE),
                listOf(ASH, KIT).map {
                    view.holds(OpContext.InThread(ThreadId("$it-call-lee")))
                },
            )
        }
    }

    /** The question is not even asked, so the lists cost what they cost before. */
    @Test
    fun aTitleThatIsOnePhoneIsNotAsked() {
        (hour.title(AttentionMode.FREE) to sample().second).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            val frame = time.director.state.value
            assertNull(Phones.inHand(frame))
            assertTrue(
                frame.view.raw.phones
                    .isEmpty(),
            )
            assertSame(frame.director, frame.view.inHand(frame.director))
            assertSame(frame.view.incoming, frame.view.incomingMessages())
            assertTrue(
                frame.view.raw.cast.threads
                    .all { Phones.holds(frame, OpContext.InThread(it.id)) },
            )
            assertEquals(START, Phones.unread(frame, ASH))
            assertEquals(frame.view.storyClock, Phones.clock(frame))
        }
    }
}
