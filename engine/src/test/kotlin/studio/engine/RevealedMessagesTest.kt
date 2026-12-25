package studio.engine

import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.ThreadRowData
import studio.engine.query.incomingMessages
import studio.engine.query.threadRows
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Fixed sequence and time values identify reveal boundaries in this fixture.
@Suppress("MagicNumber")
class RevealedMessagesTest {
    private val mini = sample()
    private val cast = mini.first.cast
    private val archive = cast.threads.first { it.kind == ThreadKind.ARCHIVE }
    private val seed = checkNotNull(mini.first.seeds).entries.first { it.thread == archive.id }
    private val player = cast.contacts.first { it.kind == ContactKind.ME }.id
    private val sender = seed.sender
    private val target = ThreadId("visible")
    private val fresh = ThreadDef(target, "Active", ThreadKind.CHAT, "Active", archive.host, listOf(player, sender))
    private val title = mini.first.copy(cast = Cast(cast.contacts, cast.threads + fresh))
    private val episode =
        EpisodePack(
            mini.second.header,
            listOf(
                Op.Enter(OpContext.InThread(target)),
                Op.Say(sender, Body.Text("First"), StoryInstant(100L)),
                Op.Say(player, Body.Text("Reply"), StoryInstant(101L)),
                Op.Sys(SysEvent("reminder", mapOf("label" to "Alarm"))),
                Op.Say(sender, Body.Media("photo", caption = "Private"), StoryInstant(102L)),
                Op.Lock("End", true),
            ),
        )

    private val end =
        run {
            val first = CheckedVm.run(episode, World.start(title, episode))
            assertEquals(Block.NeedsSend, first.block)
            validStep(episode, first.world, Input.Send).world
        }

    @Test
    fun anonymousThreadOrContactWithholdsTheSenderAndAvatarEvenInAGroup() {
        val portrait = AssetId("portrait")

        fun row(
            kind: ThreadKind,
            speaker: ContactKind,
        ): ThreadRowData {
            val peer = Contact(sender, "Speaker", kind = speaker, avatar = portrait)
            val members = cast.contacts.map { if (it.id == sender) peer else it }
            val thread = ThreadDef(target, "Active", kind, "Active", archive.host, listOf(player, sender))
            val source = title.copy(cast = Cast(members, cast.threads + thread))
            val frame = CheckedVm.run(episode, World.start(source, episode))
            return RevealedWorld(frame.world, 1)
                .threadRows(source, DirectorState(revealed = 1), emptyMap())
                .single { it.id == target }
        }
        val visible = row(ThreadKind.CHAT, ContactKind.PERSON)
        assertEquals("Speaker", visible.activity.preview?.sender)
        assertEquals(portrait, visible.avatar)
        val anonymous =
            listOf(
                row(ThreadKind.CHAT, ContactKind.UNKNOWN_NUMBER),
                row(ThreadKind.GROUP, ContactKind.UNKNOWN_NUMBER),
                row(ThreadKind.UNKNOWN_NUMBER, ContactKind.PERSON),
            )
        anonymous.forEach {
            assertEquals("First", it.activity.preview?.text)
            assertEquals(null, it.activity.preview?.sender)
            assertEquals(null, it.avatar)
        }
    }

    @Test
    fun futureRowsAndIdentifiersAreAbsentEvenWhenTheVmHasFinished() {
        val hidden = RevealedWorld(end, 0)
        val visible = RevealedWorld(end, 1)
        assertTrue(hidden.items(OpContext.InThread(archive.id)).isNotEmpty())
        assertTrue(hidden.incomingMessages().getValue(archive.id).isEmpty())
        assertFalse(target in hidden.incomingMessages())
        assertTrue(hidden.threadRows(title, DirectorState(), emptyMap()).none { it.id == target })
        val incoming = visible.incomingMessages()
        assertSame(incoming, visible.incomingMessages())
        assertEquals(listOf(1), incoming.getValue(target))
        val row = visible.threadRows(title, DirectorState(revealed = 1), emptyMap()).single { it.id == target }
        assertEquals("First", row.activity.preview?.text)
        assertEquals(1, row.activity.unread)
        assertFalse(target in hidden.incomingMessages())
    }

    @Test
    fun playerOutputAndRemindersAreVisibleWithoutContributingUnreadMessages() {
        val marks = mapOf(target to 1L)
        for (through in 1..4) {
            val view = RevealedWorld(end, through)
            val row = view.threadRows(title, DirectorState(revealed = through), marks).single { it.id == target }
            val expected = if (through < 4) listOf(1) else listOf(1, 4)
            assertEquals(expected, view.incomingMessages().getValue(target))
            assertEquals(expected.count { it > 1 }, row.activity.unread)
            assertEquals(if (through == 3) 2L else through.toLong(), row.activity.seq)
            assertFalse(
                row.activity.preview
                    ?.text
                    .orEmpty()
                    .contains("Private"),
            )
        }
    }

    @Test
    fun onlyTheLatestVisibleAttachmentIsResolvedAndTheReadMarkCanFallInsideAGap() {
        val calls = mutableListOf<Int>()

        fun at(through: Int) =
            RevealedWorld(
                end,
                through,
            ).threadRows(title, DirectorState(revealed = through), mapOf(target to 3L)) { id, item ->
                if (id == target) calls.add(item.seq)
                null
            }.single { it.id == target }
        assertEquals(0, at(1).activity.unread)
        assertEquals(listOf(1), calls)
        assertEquals(1, at(4).activity.unread)
        assertEquals(listOf(1, 4), calls)
    }
}
