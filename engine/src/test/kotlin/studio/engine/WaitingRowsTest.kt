package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.RevealedWorld
import studio.engine.director.Typing
import studio.engine.director.notice
import studio.engine.query.Selectors
import studio.engine.query.ThreadRow
import studio.engine.query.badge
import studio.engine.query.incomingMessages
import studio.engine.query.threadRows
import studio.engine.query.unreadCount
import studio.engine.query.visibleTyping
import studio.engine.query.waitsIn
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Sequence numbers and story minutes identify the boundaries exercised below.
@Suppress("MagicNumber")
internal class WaitingRowsTest {
    private val sample = sample()
    private val title = sample.first
    private val chat = OpContext.InThread(ThreadId("nell"))
    private val other = OpContext.InThread(ThreadId("sms-kit"))
    private val peer = ContactId("nell")
    private val first = Item.Bubble(1, StoryInstant(60L), peer, Body.Text("Earlier"))
    private val next = Item.Bubble(2, StoryInstant(74L), peer, Body.Text("Not disclosed"))
    private val notice = Notice(chat, peer, "Safe preview", NoticeKind.MESSAGE, 2)
    private val world =
        World.start(title, sample.second).copy(
            threads =
                persistentMapOf(
                    other.id to ThreadState(persistentListOf(first)),
                    chat.id to ThreadState(persistentListOf(next)),
                ),
            seq = 2,
        )
    private val view = RevealedWorld(world, 1)
    private val screen = DirectorState(DirectorMode.WAITING_FOCUS, revealed = 1, locked = false)
    private val before = SessionState(view, screen, SessionStatus.PLAYING)
    private val pending = before.copy(director = screen.copy(notices = persistentListOf(notice)))

    @Test
    fun noticeAlonePublishesTheFirstRowWithoutDisclosingItsMessage() {
        VirtualDirector({ _, _ -> MutableStateFlow(before) }, { it }).use { v ->
            val rows = mutableListOf<List<ThreadRow>>()
            v.observe(Selectors(v.director).threadRows) { rows.add(it) }
            assertEquals(listOf(other.id), rows.single().map { it.id })
            v.director.value = pending
            val row = rows.last().first()
            assertEquals(chat.id, row.id)
            assertEquals("Safe preview", row.preview)
            assertEquals(next.at, row.at)
            assertEquals(
                "01:14",
                view
                    .threadRows(title, pending.director, emptyMap())
                    .first()
                    .activity.time,
            )
            assertEquals(1, row.unread)
            assertEquals(row.unread, pending.unreadCount(chat.id))
            assertFalse(pending.waitsIn(chat.id), "A message that comes is a number, not a call")
            assertFalse(before.waitsIn(chat.id))
            assertTrue(view.items(chat).isEmpty())
            assertFalse(chat.id in view.incomingMessages())
            v.director.value = before
            assertEquals(listOf(other.id), rows.last().map { it.id })
        }
    }

    /** The dot itself. It comes with the call, gives way to a message, and nothing is left of it afterwards. */
    @Test
    fun theRowCarriesTheDotAsLongAsHeIsWaitedFor() {
        val call = persistentListOf(notice.copy(sender = null, seq = null, preview = ""))
        VirtualDirector({ _, _ -> MutableStateFlow(before) }, { it }).use { v ->
            val dots = mutableListOf<List<ThreadId>>()
            v.observe(Selectors(v.director).conversationRows) { rows ->
                dots.add(rows.filter { it.waits }.map { it.row.id })
            }
            val states = listOf(before.copy(director = screen.copy(notices = call)), pending, before)
            for (state in states) v.director.value = state
            assertEquals(listOf(emptyList(), listOf(chat.id), emptyList(), emptyList()), dots)
        }
    }

    @Test
    fun countAddsOnlyThePendingOccurrenceAndDropsItWhenDelivered() {
        val both = world.copy(threads = persistentMapOf(chat.id to ThreadState(persistentListOf(first, next))))
        val waiting = pending.copy(view = RevealedWorld(both, 1))
        val delivered = waiting.copy(view = RevealedWorld(both, 2), director = waiting.director.copy(revealed = 2))
        val read = delivered.copy(readThrough = persistentMapOf(chat.id to 2))
        for ((state, expected) in listOf(waiting to 2, delivered to 2, read to 0)) {
            val row =
                state.view
                    .threadRows(
                        title,
                        state.director,
                        state.readThrough.mapValues { it.value.toLong() },
                    ).single()
            assertEquals(expected, row.activity.unread)
            assertEquals(expected, state.unreadCount(chat.id))
            assertEquals(if (state === waiting) notice.preview else "Not disclosed", row.activity.preview?.text)
        }
    }

    @Test
    fun aPromptOrSilentActionKeepsTheLastDeliveredPreview() {
        val history = world.copy(threads = persistentMapOf(chat.id to ThreadState(persistentListOf(first, next))))
        val action = Item.PlayerAction(next.seq, next.at, "Chosen action")
        val quiet = world.copy(threads = persistentMapOf(chat.id to ThreadState(persistentListOf(first, action))))
        val delivered = RevealedWorld(history, 1)
        val prompt = notice.copy(sender = null, seq = null, preview = "Destination only")
        val silent = notice.copy(sender = null, preview = "", kind = NoticeKind.SYSTEM)
        for ((attention, past) in listOf(prompt to delivered, silent to RevealedWorld(quiet, 1))) {
            val state = screen.copy(notices = persistentListOf(attention))
            val row = past.threadRows(title, state, emptyMap()).single()
            assertEquals("Earlier", row.activity.preview?.text)
            assertEquals(1, row.activity.unread, "His own turn is no message")
            val frame = before.copy(view = past, director = state)
            assertTrue(frame.waitsIn(chat.id))
            assertEquals(2, frame.badge(listOf(chat.id, other.id)), "One to read, one that waits for him")
            assertEquals(2L, row.activity.seq)
            assertEquals(if (attention.seq == null) past.storyClock else next.at, row.at)
        }
        val opening = screen.copy(notices = persistentListOf(prompt))
        assertNull(
            view
                .threadRows(title, opening, emptyMap())
                .first()
                .activity.preview,
        )
    }

    /** Taken back or not, it is a message on its way. And nobody waits for him in an old chat or in a call that is over. */
    @Test
    fun aDeletedMessageIsANumberAndASilentConversationNeverCalls() {
        val gone = world.copy(threads = persistentMapOf(chat.id to ThreadState(persistentListOf(Item.Deleted(next)))))
        val frame = pending.copy(view = RevealedWorld(gone, 1))
        assertEquals(1, frame.unreadCount(chat.id))
        assertFalse(frame.waitsIn(chat.id))
        val call = screen.copy(notices = persistentListOf(notice.copy(sender = null, seq = null, preview = "")))
        for (kind in ThreadKind.entries) {
            val threads = world.cast.threads.map { if (it.id == chat.id) it.like(kind) else it }
            val told = world.copy(cast = Cast(world.cast.contacts, threads))
            val loud = kind !in setOf(ThreadKind.ARCHIVE, ThreadKind.CALL, ThreadKind.APP)
            val state = before.copy(view = RevealedWorld(told, 1), director = call)
            assertEquals(loud, state.waitsIn(chat.id), "$kind")
            assertEquals(if (loud) 1 else 0, state.badge(listOf(chat.id)), "$kind")
        }
    }

    private fun ThreadDef.like(kind: ThreadKind) = ThreadDef(id, written, kind, this.title, host, members, preexisting)

    @Test
    fun aWaitingDirectorRetainsTypingOnlyForTheOpenThread() {
        val state =
            screen.copy(
                focus = other,
                typing =
                    persistentMapOf(
                        chat to Typing(chat, peer),
                        other to Typing(other, peer),
                    ),
            )
        assertEquals(setOf(other), state.visibleTyping.keys)
        assertTrue(state.copy(focus = null).visibleTyping.isEmpty())
        assertTrue(state.copy(locked = true).visibleTyping.isEmpty())
    }

    @Test
    fun aReminderOrAnAppAlertCannotReorderTheShelfOrBecomeChatText() {
        for ((wire, kind) in listOf("reminder" to NoticeKind.REMINDER, "app.notice" to NoticeKind.APP)) {
            val alert = Item.Pill(2, next.at, SysEvent(wire, mapOf("text" to "Off thread")))
            val thread = ThreadState(persistentListOf(first, alert))
            val past = RevealedWorld(world.copy(threads = persistentMapOf(chat.id to thread)), 2)
            val state = screen.copy(notices = persistentListOf(notice.copy(kind = kind)))
            assertEquals(0, before.copy(director = state).unreadCount(chat.id))
            val row = past.threadRows(title, state.copy(revealed = 2), emptyMap()).single()
            assertEquals("Earlier", row.activity.preview?.text)
            assertEquals(first.at, row.at)
        }
    }

    @Test
    fun aPlayerActionAdvancesTimeWithoutReplacingTheLastMessage() {
        val action = Item.PlayerAction(2, next.at, "Chosen action")
        val thread = ThreadState(persistentListOf(first, action))
        val past = RevealedWorld(world.copy(threads = persistentMapOf(chat.id to thread)), 2)
        val row = past.threadRows(title, screen.copy(revealed = 2), emptyMap()).single()
        assertEquals("", title.notice(chat, action).preview)
        assertEquals("Earlier", row.activity.preview?.text)
        assertEquals(next.at, row.at)
    }

    @Test
    fun aDeletedDraftKeepsThePreviousMessageBeforeAndAfterReveal() {
        val event = SysEvent("draft.deleted", mapOf("text" to "Unsent", "at" to "01.12"))
        val draft = Item.Pill(next.seq, next.at, event)
        val timeline = ThreadState(persistentListOf(first, draft))
        val past = world.copy(threads = persistentMapOf(chat.id to timeline))
        val announced = title.notice(chat, draft)
        assertEquals("", announced.preview)
        for (through in listOf(first.seq, draft.seq)) {
            val state = screen.copy(revealed = through, notices = persistentListOf(announced))
            val row = RevealedWorld(past, through).threadRows(title, state, emptyMap()).single()
            assertEquals("Earlier", row.activity.preview?.text)
        }
    }

    @Test
    fun membershipAlreadyNamesTheActorSoTheWaitingLineNeedsNoPrefix() {
        val person =
            title.cast.contacts
                .first { it.id == peer }
                .name
        val left = Item.Pill(2, next.at, SysEvent("group.left", mapOf("who" to person)))
        val announced = title.notice(chat, left)
        val waiting = screen.copy(notices = persistentListOf(announced))
        val preview =
            view
                .threadRows(title, waiting, emptyMap())
                .first()
                .activity.preview
        assertNull(announced.sender)
        assertNull(preview?.sender)
        assertEquals("$person left", preview?.text)
    }

    @Test
    fun missedCallsSpeakTheWordsOfTheTitleInTheListAndInTheNotice() {
        val words = title.lexicon + (LexKeys.CALL_MISSED_COUNT to "{count} calls you missed")
        val own = title.copy(lexicon = words)
        val calls = Item.Pill(2, next.at, SysEvent("call.missed", mapOf("n" to "3")))
        val thread = ThreadState(persistentListOf(first, calls))
        val past = world.copy(threads = persistentMapOf(chat.id to thread), lexicon = words.toPersistentMap())
        val row = RevealedWorld(past, 2).threadRows(own, screen.copy(revealed = 2), emptyMap()).single()
        assertEquals("3 calls you missed · 01:14", own.notice(chat, calls).preview)
        assertEquals("3 calls you missed · 01:14", row.activity.preview?.text)
    }

    @Test
    fun eventWordsAreTheSameBeforeAndAfterOpeningTheConversation() {
        val group = SysEvent("group.added", mapOf("who" to "nell", "member" to "you"))
        val missed = SysEvent("call.missed", mapOf("n" to "3"))
        val delayed = SysEvent("msg.delayed", mapOf("typed" to "01:10", "n" to "2"))
        val person =
            title.cast.contacts
                .first { it.id == peer }
                .name
        val events =
            listOf(
                group to "$person added you",
                SysEvent("msg.private", mapOf("who" to person)) to "Private message",
                SysEvent("recorder.on", emptyMap()) to "Recording started",
                SysEvent("recorder.off", emptyMap()) to "Recording stopped",
                missed to "3 missed voice calls · 01:14",
                delayed to "This message was typed at 01:10 and sent at 01:14.",
            )
        for ((event, expected) in events) {
            val item = Item.Pill(2, next.at, event)
            val past = world.copy(threads = persistentMapOf(chat.id to ThreadState(persistentListOf(first, item))))
            val row = RevealedWorld(past, 2).threadRows(title, screen.copy(revealed = 2), emptyMap()).single()
            assertEquals(expected, title.notice(chat, item).preview)
            assertEquals(expected, row.activity.preview?.text)
        }
        val told = Item.Narration(2, next.at, listOf("Off the phone"))
        assertEquals("", title.notice(chat, told).preview)
    }
}
