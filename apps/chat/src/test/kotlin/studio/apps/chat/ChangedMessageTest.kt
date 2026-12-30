package studio.apps.chat

import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ANNOUNCEMENT_WINDOW_MS
import studio.apps.chat.composer.IncomingAnnouncements
import studio.apps.chat.composer.SpeakerWords
import studio.apps.chat.composer.quotedProof
import studio.apps.chat.list.GroupMentions
import studio.apps.chat.media.mediaLines
import studio.apps.chat.proof.ProofAttachment
import studio.apps.chat.timeline.MessageAnswer
import studio.apps.chat.timeline.SpokenRows
import studio.engine.director.Pace
import studio.engine.edit.worded
import studio.engine.query.Pins
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One message with new words, and everybody in the chat who has to know the row again by them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Counts of lines and moments of one clock.
internal class ChangedMessageTest {
    private val base = MediaSessionFixture()
    private val context = base.context
    private val peer = base.cast.contacts.first { it.kind != ContactKind.ME }
    private val player = base.cast.contacts.first { it.kind == ContactKind.ME }
    private val chat = base.cast.threads.single()

    @Test
    fun itTakesAProofAndIsQuotedWithTheNewWords() =
        asked(Presentation.PROOF, OptionDef("Show")) { time, chat ->
            val row = time.shown().single()
            val none = Pins(persistentSetOf(), persistentSetOf(), persistentSetOf())
            val proof = assertNotNull(ProofAttachment.Owner(time.director) { none }.open())
            assertTrue(proof.permits(context.id, row))
            val frame = time.director.state.value
            assertEquals(NEW, quotedProof(chat.host, frame, context.id, row.seq, Color.Blue)?.preview)
            assertNotNull(frame.mediaLines(context.id, row, base.cast, base.words))
        }

    @Test
    fun itIsGivenAsAnAnswer() {
        val done = OptionDef("Done", targets = listOf(Target.Message(context.id, OLD)))
        asked(Presentation.TOOL, done) { time, chat ->
            val row = time.shown().single()
            val answer = MessageAnswer(chat.host, time.director.state.value, context.id, row)
            assertTrue(answer.available())
            assertEquals(NEW, answer.preview())
        }
    }

    @Test
    fun itIsReadAloudOnceWithTheWordsOnTheScreen() =
        play(chat, listOf(say("Earlier"), say(OLD), edit(NEW))) { time, chat ->
            val spoken = mutableListOf<String>()
            val queue = IncomingAnnouncements(base.words, spoken::add)
            val playback = assertNotNull(chat.host.chatPlayback())
            val feed = SpokenRows(playback, context.id, SpeakerWords(base.cast, base.words), player.id)
            time.until(1)
            assertFalse(feed.display(time.shown(), queue, 0))
            time.until(2)
            assertTrue(feed.display(time.shown(), queue, 0))
            time.until(3)
            assertFalse(feed.display(time.shown(), queue, 1))
            queue.advance(ANNOUNCEMENT_WINDOW_MS, true)
            assertEquals(listOf("${peer.name} · $NEW"), spoken)
            assertFalse(feed.display(time.shown(), queue, ANNOUNCEMENT_WINDOW_MS))
            queue.advance(ANNOUNCEMENT_WINDOW_MS * 2, true)
            assertEquals(1, spoken.size)
        }

    @Test
    fun theListCallsThePlayerByTheLastWords() {
        val group = ThreadDef(chat.id, chat.written, ThreadKind.GROUP, chat.title, chat.host, chat.members)
        play(group, listOf(say(OLD), edit("$NEW @${player.name}"))) { time, chat ->
            time.until(1)
            assertNull(GroupMentions(chat.host).player(context.id))
            time.until(2)
            assertEquals(player.name, GroupMentions(chat.host).player(context.id))
        }
    }

    private fun asked(
        present: Presentation,
        option: OptionDef,
        test: (MediaSession, InstalledChat) -> Unit,
    ) {
        val ask = InteractionDef(present, "search", Resolution.COMMIT, "Find", null, listOf(option))
        play(chat, listOf(say(OLD), edit(NEW), Op.Ask(0)), ask) { time, chat ->
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            test(time, chat)
        }
    }

    private fun play(
        thread: ThreadDef,
        ops: List<Op>,
        ask: InteractionDef? = null,
        test: (MediaSession, InstalledChat) -> Unit,
    ) {
        val title = base.title.copy(cast = Cast(base.cast.contacts, listOf(thread)))
        val script = listOf(Op.Enter(context)) + ops + Op.Lock("", true)
        val pack = EpisodePack(base.pack.header, script, listOfNotNull(ask))
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time: MediaSession ->
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(context))
            time.advance(0)
            val chat = InstalledChat(time.director, title, pack)
            test(time, chat)
            chat.host.close()
        }
    }

    /** The clock runs until so many lines have come, and no further. */
    private fun MediaSession.until(lines: Int) {
        repeat(STEPS) {
            if (director.state.value.view
                    .items(context)
                    .size < lines
            ) {
                advance(STEP_MS)
            }
        }
        assertEquals(
            lines,
            director.state.value.view
                .items(context)
                .size,
        )
    }

    private fun MediaSession.shown(): List<Item.Bubble> =
        director.state.value.view
            .worded(context)
            .map { it as Item.Bubble }

    private fun say(words: String) = Op.Say(peer.id, Body.Text(words))

    private fun edit(words: String) = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to peer.name, Edit.WORDS to words)))

    private companion object {
        const val OLD = "The blue gate"
        const val NEW = "The red gate"
        const val STEP_MS = 50L
        const val STEPS = 2_000
    }
}
