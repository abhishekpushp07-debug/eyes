package studio.ui.phone.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.session.Intent
import studio.kernel.ThreadId
import studio.ui.phone.notify.DirectorNotices

internal class CardRevealsTest {
    @Test
    fun onlyTheOpenNewlyEarnedRowCanPlayItsPairOfCues() {
        withPlayback(pair = true) { clock ->
            val actor = clock.director
            clock.advance(START_MS)
            val cues = mutableListOf<String>()
            val binding = CardReveals(actor, listOf(chat), cues::add)
            val first = EarnedCard(series, AWARD, "A")
            val second = EarnedCard(series, AWARD.inc(), "B")
            assertFalse(binding.claim(chat.id, first, CUE))
            actor.intent(
                Intent.Unlock(
                    actor.state.value.director.notices
                        .first(),
                ),
            )
            clock.advanceUntilIdle()
            assertFalse(binding.claim(ThreadId("other"), first, CUE))
            assertFalse(binding.claim(chat.id, first.copy(text = "B"), CUE))
            assertTrue(binding.claim(chat.id, first, CUE))
            assertFalse(binding.claim(chat.id, first, CUE))
            val restored = CardReveals(actor, listOf(chat), cues::add)
            assertFalse(restored.claim(chat.id, second, CUE))
            assertTrue(binding.claim(chat.id, second, CUE))
            assertEquals(listOf(CUE, CONFIRM, CUE, CONFIRM), cues)
        }
    }

    @Test
    fun replacementAndRemoteRevealsCannotActivateAnOldRow() {
        withPlayback { clock ->
            val actor = clock.director
            clock.advance(START_MS)
            val binding = CardReveals(actor, listOf(chat)) { error("Replayed cue") }
            val card = EarnedCard(series, AWARD, "A")
            actor.intent(Intent.Unlock())
            clock.advanceUntilIdle()
            assertFalse(binding.claim(chat.id, card, CUE))
            actor.intent(Intent.Focus(chat))
            clock.advanceUntilIdle()
            assertFalse(binding.claim(chat.id, card, CUE))
            actor.intent(Intent.StartEpisode(EPISODE))
            clock.advance(START_MS)
            actor.intent(
                Intent.Unlock(
                    actor.state.value.director.notices
                        .first(),
                ),
            )
            clock.advanceUntilIdle()
            assertFalse(binding.claim(chat.id, card, CUE))
        }
    }

    @Test
    fun onlyTheRevealedRemoteNoticeContainsTheCardNumberAndWords() {
        withPlayback { clock ->
            val source = DirectorNotices(sampleTitle())
            val session = clock.director
            clock.advance(START_MS)
            val earlier = session.state.value
            val waiting = source.select(earlier.director, source.prefix(earlier.view))
            assertTrue(waiting.notices.none { "Reward" in it.preview })
            session.intent(Intent.Unlock())
            clock.advanceUntilIdle()
            val visible = session.state.value
            val shown = source.select(visible.director, source.prefix(visible.view))
            assertEquals(listOf("Reward · 1 “A”"), shown.notices.map { it.preview }.filter { "Reward" in it })
        }
    }

    private companion object {
        const val CUE = "ui.card"
        const val CONFIRM = "confirm"
    }
}
