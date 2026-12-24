package studio.ui.phone

import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.DirectorNotices
import studio.ui.phone.notify.NoticePrefix
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.PreviewSource
import studio.ui.phone.notify.PreviewSurface
import studio.ui.phone.notify.Previews
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class PreviewsTest {
    @Test
    fun groupPrefixMediaAndBreaks() {
        val row = PreviewSource("one\r\ntwo\u2028three", groupSender = "First Last")
        assertEquals("First: one two three", Previews.text(row, PreviewSurface.SHADE))
        assertEquals("First: Photo", Previews.text(row.copy(mediaPhrase = "Photo"), PreviewSurface.BANNER))
    }

    @Test
    fun retainedDeletionIsStrictlyLockOnly() {
        val row = PreviewSource("Prior", deletedPhrase = "Deleted", lockKeeps = true)
        assertEquals("Prior", Previews.text(row, PreviewSurface.LOCK))
        for (surface in listOf(PreviewSurface.THREAD, PreviewSurface.SHADE, PreviewSurface.BANNER)) {
            assertEquals("Deleted", Previews.text(row, surface))
        }
        assertEquals("Deleted", Previews.text(row.copy(lockKeeps = false), PreviewSurface.LOCK))
    }

    @Test
    fun aRevealedDeletionChangesTheBannerAndShadeEvenWhenTheLockKeepsItsPreview() {
        val ops = listOf(Op.Enter(group), Op.Say(sender, Body.Text("Prior")))
        val title = NoticeProgram(ops, follow = false).title
        val source = DirectorNotices(title.copy(lexicon = mapOf(LexKeys.CHAT_DELETED to "Removed")))
        NoticePlayback(ops).use { live ->
            for (keep in listOf(false, true)) {
                val marker = Item.Deleted(1, null, sender, lockKeeps = keep)
                val prefix =
                    NoticePrefix(live.view, emptyList(), emptyList(), emptySet()) {
                        assertEquals(group, it)
                        listOf(marker)
                    }
                val selected = source.select(live.state, prefix)
                val center = NotificationCenter<NoticeTarget>().advance(selected, 0L)
                val lock = center.lockStack.single().newest
                assertEquals(if (keep) "Jo: Prior" else "Jo: Removed", lock.preview)
                assertEquals("Jo: Removed", center.banner?.preview)
                assertEquals("Jo: Removed", selected.notices.single().preview)
            }
        }
    }

    @Test
    fun aDeletionRequiresARevealedMatchingSenderAndSequence() {
        val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Prior")))
        NoticePlayback(ops, follow = true, locked = true).use { live ->
            val hidden = NoticePrefix(live.view, emptyList(), emptyList(), emptySet()) { error("Read ahead") }
            assertNull(hidden.item(live.state.notices.single()))
        }
        NoticePlayback(ops).use { live ->
            val notice = live.state.notices.single()
            val wrongSender = Item.Deleted(1, null, player, lockKeeps = true)
            val wrongSequence = Item.Deleted(2, null, sender, lockKeeps = true)
            for (marker in listOf(wrongSender, wrongSequence)) {
                val prefix = NoticePrefix(live.view, emptyList(), emptyList(), emptySet()) { listOf(marker) }
                assertNull(prefix.item(notice))
            }
        }
    }

    @Test
    fun totalTwoLineCapacityTruncatesOnlyAtWholeClusters() {
        val text = "A👨‍👩‍👧‍👦BC"
        assertEquals(2, Previews.MAX_LINES)
        assertEquals("A👨‍👩‍👧‍👦…", Previews.fit(text, 3))
        assertEquals(text, Previews.fit(text, 4))
        assertEquals("", Previews.fit(text, 0))
        assertEquals("…", Previews.fit(text, 1))
    }
}
