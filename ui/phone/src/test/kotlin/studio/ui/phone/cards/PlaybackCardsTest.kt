package studio.ui.phone.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.session.Intent

internal class PlaybackCardsTest {
    @Test
    fun pauseInsideTheFirstDeliveryDefersTheTailUntilResume() {
        withPlayback(pair = true) { clock ->
            val actor = clock.director
            val cards = PlaybackCards(actor, listOf(chat))
            clock.advance(START_MS)
            actor.intent(
                Intent.Unlock(
                    actor.state.value.director.notices
                        .first(),
                ),
            )
            clock.advanceUntilIdle()
            val delivered = mutableListOf<Int>()
            cards.refresh { card, _ ->
                delivered.add(card.number)
                actor.intent(Intent.Pause)
                clock.advanceUntilIdle()
            }
            assertEquals(listOf(AWARD), delivered)
            cards.refresh { _, _ -> error("Delivered while paused") }
            actor.intent(Intent.Resume)
            clock.advanceUntilIdle()
            cards.refresh { card, _ -> delivered.add(card.number) }
            assertEquals(listOf(AWARD, AWARD.inc()), delivered)
            cards.refresh { _, _ -> error("Duplicate on resume") }
        }
    }

    @Test
    fun aRemountPreservesTheShelfAndAnEpisodeRestartEarnsTheRewardAgain() {
        withPlayback { clock ->
            val actor = clock.director
            val cards = PlaybackCards(actor, listOf(chat))
            val moments = mutableListOf<CardMoment>()
            clock.observe(actor.state) {
                cards.refresh { _, moment ->
                    moments.add(moment)
                    cards.refresh { _, _ -> error("Recursive award") }
                }
            }
            clock.advance(START_MS)
            val start = actor.state.value
            assertTrue(cards.shelf(series).isEmpty())
            actor.intent(Intent.Unlock(start.director.notices.first()))
            clock.advanceUntilIdle()
            assertEquals(listOf(CardMoment.FLIP), moments)
            val restored = PlaybackCards(actor, listOf(chat))
            restored.refresh { _, _ -> error("Replayed award") }
            assertEquals(listOf(AWARD), restored.shelf(series).map { it.number })

            actor.intent(Intent.StartEpisode(EPISODE))
            clock.advance(START_MS)
            assertTrue(actor.state.value.playback > start.playback)
            assertTrue(cards.shelf(series).isEmpty())
            assertTrue(restored.shelf(series).isEmpty())
            actor.intent(Intent.Unlock())
            clock.advanceUntilIdle()
            assertEquals(listOf(CardMoment.FLIP, CardMoment.NOTICE), moments)
            assertEquals(listOf(AWARD), cards.shelf(series).map { it.number })
            actor.intent(Intent.Close)
            clock.advanceUntilIdle()
            assertTrue(cards.shelf(series).isEmpty())
        }
    }
}
