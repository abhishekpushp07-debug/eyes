package studio.apps.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.chat.timeline.precedesEarnedCard
import studio.engine.world.Item
import studio.kernel.CardId
import studio.kernel.StoryInstant
import studio.script.model.ir.SysEvent

internal class CardAnnouncementTest {
    private val series = CardId("notes")
    private val fields = mapOf("series" to series.value, "n" to NUMBER.toString(), "text" to WORDS)
    private val marker = Item.Pill(FIRST, null, SysEvent("card", fields))
    private val award = Item.CardEarned(FIRST.inc(), null, series, NUMBER, WORDS)

    @Test
    fun onlyTheTypedAwardCanReplaceItsOwnMarker() {
        assertFalse(marker.precedesEarnedCard(null))
        assertTrue(marker.precedesEarnedCard(award))
        assertFalse(marker.precedesEarnedCard(award.copy(seq = award.seq.inc())))
        assertFalse(marker.precedesEarnedCard(award.copy(at = StoryInstant(MINUTE))))
        assertFalse(marker.precedesEarnedCard(award.copy(series = CardId("other"))))
        assertFalse(marker.precedesEarnedCard(award.copy(n = NUMBER.inc())))
    }

    @Test
    fun anUnrelatedPillWithTheSameWordsStillAppearsBesideTheCard() {
        val event = Item.Pill(FIRST, null, SysEvent("app.notice", fields))
        assertFalse(event.precedesEarnedCard(award))
        assertFalse(marker.precedesEarnedCard(event))
    }

    private companion object {
        const val FIRST = 1
        const val NUMBER = 2
        const val MINUTE = 0L
        const val WORDS = "Check the clock."
    }
}
