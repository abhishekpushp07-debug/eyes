package studio.apps.chat

import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.persistentSetOf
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
import studio.apps.chat.timeline.visibleHere
import studio.engine.director.Pace
import studio.engine.edit.editedAt
import studio.engine.query.Pins
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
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
internal class ChangedMessageTest : ChangedThread() {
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
    fun aLaterChangeIsReadAloudOnceAndOnlyWhereTheConversationIsOpen() =
        play(chat, listOf(say(OLD), edit("The green gate"), edit(NEW), edit("No gate"))) { time, chat ->
            val spoken = mutableListOf<String>()
            val queue = IncomingAnnouncements(chat.host.lex, spoken::add)
            val playback = assertNotNull(chat.host.chatPlayback())

            fun MediaSession.hear(feed: SpokenRows): List<String> {
                val edited =
                    director.state.value.view
                        .editedAt(context)
                feed.display(shown(), queue, 0, edited.keys)
                queue.advance(ANNOUNCEMENT_WINDOW_MS, playback.visibleHere(context.id))
                return spoken.toList().also { spoken.clear() }
            }

            fun reader() = SpokenRows(playback, context.id, SpeakerWords(base.cast, chat.host.lex), player.id)
            val feed = reader()
            time.until(1)
            assertEquals(emptyList(), time.hear(feed))
            time.until(2)
            assertEquals(listOf("${peer.name} changed a message. Now: The green gate"), time.hear(feed))
            assertEquals(emptyList(), time.hear(feed))
            assertEquals(emptyList(), time.hear(reader()))
            val covered = reader()
            time.until(3)
            time.director.intent(Intent.Focus(null))
            time.advance(0)
            assertEquals(emptyList(), time.hear(feed) + time.hear(covered))
            time.director.intent(Intent.Focus(context))
            time.advance(0)
            assertEquals(emptyList(), time.hear(feed) + time.hear(covered))
            time.until(4)
            assertEquals(listOf("${peer.name} changed a message. Now: No gate"), time.hear(feed))
        }

    /** Both wait to be read out. It is one message, and one sentence. */
    @Test
    fun aMessageThatChangesBeforeItWasReadOutIsReadOutOnce() =
        play(chat, listOf(say("Earlier"), say(OLD), edit(NEW))) { time, chat ->
            val spoken = mutableListOf<String>()
            val queue = IncomingAnnouncements(chat.host.lex, spoken::add)
            val playback = assertNotNull(chat.host.chatPlayback())
            val feed = SpokenRows(playback, context.id, SpeakerWords(base.cast, chat.host.lex), player.id)
            for (lines in 1..3) {
                time.until(lines)
                val view = time.director.state.value.view
                assertEquals(lines > 1, feed.display(time.shown(), queue, 0, view.editedAt(context).keys))
            }
            queue.advance(ANNOUNCEMENT_WINDOW_MS, true)
            assertEquals(listOf("${peer.name} · $NEW"), spoken)
        }

    /** What he sends himself is not read to him, so nobody can tell him that it reads differently. */
    @Test
    fun hisOwnMessageThatComesWithItsLastWordsIsNoNews() =
        play(chat, listOf(say("Earlier"), mine(OLD), edit(NEW, player), mine("Unsent"))) { time, chat ->
            val spoken = mutableListOf<String>()
            val queue = IncomingAnnouncements(chat.host.lex, spoken::add)
            val playback = assertNotNull(chat.host.chatPlayback())
            val feed = SpokenRows(playback, context.id, SpeakerWords(base.cast, chat.host.lex), player.id)
            time.until(1)
            feed.display(time.shown(), queue, 0)
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            time.director.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            val view = time.director.state.value.view
            assertEquals(listOf("Earlier", NEW), time.shown().map { (it.body as Body.Text).text })
            assertFalse(feed.display(time.shown(), queue, 0, view.editedAt(context).keys))
            queue.advance(ANNOUNCEMENT_WINDOW_MS, true)
            assertEquals(emptyList(), spoken)
        }

    private fun mine(words: String) = Op.Say(player.id, Body.Text(words))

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
}
