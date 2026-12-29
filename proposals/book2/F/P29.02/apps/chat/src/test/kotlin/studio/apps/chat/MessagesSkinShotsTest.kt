package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.apps.chat.composer.ComposerWords
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.ThreadRowData
import studio.apps.chat.skin.corners
import studio.apps.chat.skin.delivery
import studio.apps.chat.skin.initial
import studio.apps.chat.skin.subtitle
import studio.apps.chat.skin.words
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.NumberId
import studio.script.model.ThreadKind

/** Paired inputs for the pending list, conversation and header goldens. No pixels are compared here. */
internal class MessagesSkinShotsTest {
    @Test fun listConversationAndHeaderPairs() {
        val skins = listOf(Skin.forKind(ChatKind.CHAT), Skin.forKind(ChatKind.MESSAGES))
        val row = ThreadRowData(ThreadLabel(ThreadId("thread"), ThreadKind.SMS, "Q"), "sample", "08", 1, Receipt.READ)
        val words = HeaderWords("available", { it }, { it.joinToString() }, { a, b -> "$a $b" })
        val composer = ComposerWords("hint", "send", "finish") { it }
        assertEquals(listOf(null, "Q"), skins.map { it.initial(row.label) })
        assertEquals(listOf(Receipt.READ, null), skins.map { it.row(row).receipt })
        assertEquals(listOf(AccentRole.CHAT, AccentRole.MESSAGES), skins.map { it.accent })
        assertEquals(listOf(16, 10), skins.map { it.corners(true, true, 1f).standard })
        assertEquals(listOf(null, "Delivered"), skins.map {
            it.words(composer, Lexicon(emptyMap())).delivery(1, { true }) { Receipt.READ }?.label
        })
        assertEquals(listOf("available", "•• 01"), skins.map {
            it.subtitle(HeaderState(row.label, online = true), words, "typing", NumberId("•• 01"))
        })
    }
}
