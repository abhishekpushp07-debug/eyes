package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.ComposerWords
import studio.apps.chat.composer.field
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.ThreadRowData
import studio.apps.chat.live.BoundReceipts
import studio.apps.chat.skin.Delivery
import studio.apps.chat.skin.corners
import studio.apps.chat.skin.delivery
import studio.apps.chat.skin.initial
import studio.apps.chat.skin.subtitle
import studio.apps.chat.skin.words
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.timeline.BubbleSpec
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.NumberId
import studio.script.model.ThreadKind

internal class MessagesSkinTest {
    private val chat = Skin.forKind(ChatKind.CHAT)
    private val messages = Skin.forKind(ChatKind.MESSAGES)
    private val label = ThreadLabel(ThreadId("thread"), ThreadKind.CHAT, "A\u0301 sample", AssetId("art"))
    private val words = HeaderWords("available", { "seen $it" }, { it.joinToString() }, { a, b -> "$a $b" })
    private val number = NumberId("+0 •• 01")
    private val composer = ComposerWords("chat hint", "send", "finish") { "say $it" }
    private val base = Lexicon(emptyMap())

    @Test fun identicalThreadUsesHostCapabilitiesAndKeepsTheSharedPreview() {
        val row = ThreadRowData(label, "preview", "09", 4, Receipt.READ)
        val header = HeaderState(label, typing = true, online = true, lastSeen = "08")
        assertSame(row, chat.row(row))
        assertEquals(row.copy(receipt = null), messages.row(row))
        assertFalse(messages.ticks || messages.typing || messages.online)
        assertTrue(chat.ticks && chat.typing && chat.online)
        assertEquals(number.masked, messages.subtitle(header, words, "typing", number))
        assertEquals("typing", chat.subtitle(header, words, "typing", number))
        assertEquals("available", chat.subtitle(header.copy(typing = false), words, "typing", number))
        assertEquals("", messages.subtitle(header, words, "typing", null))
        assertNull(chat.initial(label))
        assertEquals("A\u0301", messages.initial(label))
        assertEquals("👩🏽‍🚀", messages.initial(label.copy(title = "  👩🏽‍🚀 sample")))
    }

    @Test fun directMaskNeverDuplicatesAnUnknownHeadingOrLeaksIntoAGroupOrArchive() {
        for (kind in ThreadKind.entries) {
            val header = HeaderState(label.copy(kind = kind), typing = true)
            val direct = kind in setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)
            assertEquals(if (direct) number.masked else "", messages.subtitle(header, words, "typing", number))
            val hidden = header.copy(label = header.label.copy(title = number.masked))
            assertEquals("", messages.subtitle(hidden, words, "typing", number))
        }
    }

    @Test fun titleOverridesChangeIdleHintAndCaptionOnly() {
        val lexicon = Lexicon(mapOf("messages.composer.placeholder" to "hint", "messages.receipt.delivered" to "ok"))
        val sms = messages.words(composer, lexicon)
        assertSame(composer, chat.words(composer, lexicon).composer)
        assertEquals("hint", ComposerState.Idle.field(sms.composer).visible)
        assertEquals("hint", ComposerState.Idle.field(sms.composer).spoken)
        assertEquals("ok", sms.delivered)
        assertEquals("Text message", messages.words(composer, base).composer.placeholder)
        for (state in listOf(ComposerState.Composing("word", 2), ComposerState.Ready("word"), ComposerState.Ghost("", null))) {
            assertEquals(state.field(composer), state.field(sms.composer))
        }
    }

    @Test fun onlyNewestOutgoingAcknowledgementCanOwnACaption() {
        val sms = messages.words(composer, base)
        val statuses = listOf(Receipt.READ, null, Receipt.DELIVERED, null)
        val sender: (Int) -> Boolean = { it % 2 == 0 }
        assertEquals(Delivery(2, "Delivered"), sms.delivery(4, sender, statuses::get))
        assertEquals(Delivery(0, "Delivered"), sms.delivery(2, sender, statuses::get))
        assertNull(sms.delivery(0, sender, statuses::get))
        assertNull(sms.delivery(4, { false }) { error("incoming") })
        assertNull(sms.delivery(4, sender) { if (it == 2) null else error("older") })
        assertNull(sms.delivery(4, sender) { if (it == 2) Receipt.SENT else error("older") })
        assertNull(chat.words(composer, base).delivery(4, { error("chat") }, statuses::get))
    }

    @Test fun boundDeliveryDoesNotShowBeforeCommitOrEmitAReadCue() {
        val at = StoryInstant(10)
        val binding = BoundReceipts.Binding("thread/1/0", at, Receipt.DELIVERED, 100)
        val bound = assertNotNull(BoundReceipts.open(binding, 0))
        val sms = messages.words(composer, base)
        fun current() = sms.delivery(1, { true }) { bound.status }
        assertNull(current())
        assertNull(bound.advance(100, at, true, messages.ticks, false) { false })
        assertNull(current())
        assertNull(bound.advance(100, at, true, messages.ticks, false) { true })
        assertEquals(Delivery(0, "Delivered"), current())
        bound.draw(messages.ticks, { _, _ -> error("tick") }, { _, _ -> error("read dot") })
    }

    @Test fun radiusChangesWithoutMovingTheTailOrRunGap() {
        for (outgoing in listOf(true, false)) for (last in listOf(true, false)) {
            val shared = BubbleSpec.corners(outgoing, last, 1.5f)
            val corners = messages.corners(outgoing, last, 1.5f)
            assertEquals(15, corners.standard)
            assertEquals(if (!outgoing && last) shared.bottomLeft else 15, corners.bottomLeft)
            assertEquals(if (outgoing && last) shared.bottomRight else 15, corners.bottomRight)
            assertEquals(shared.gapAfter, corners.gapAfter)
        }
    }
}
