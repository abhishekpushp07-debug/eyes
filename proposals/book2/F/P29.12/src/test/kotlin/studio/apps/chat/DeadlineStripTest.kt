package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.chat.live.DeadlineStrip
import studio.apps.chat.live.DeadlineSlot
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.query.OptionView
import studio.kernel.StoryInstant

internal class DeadlineStripTest {
    @Test fun identicalRouteAndWaitCannotReviveEitherRetiredSurface() {
        for (site in listOf(Site.HEADER, Site.QUESTION_BAR)) {
            val slot = DeadlineSlot()
            val source = slot.replace(1, 0, 100, 100, null)
            val old = assertNotNull(slot.route(source)?.present(1, 0, site))
            assertTrue(old.isMounted(source))
            val newer = assertNotNull(slot.route(source)?.present(1, 0, site))
            assertFalse(old.isMounted(source))
            assertTrue(newer.isMounted(source))
            assertEquals(site == Site.HEADER, newer.isCurrent(source))
            val replacement = slot.replace(1, 0, 100, 100, null)
            val current = assertNotNull(slot.route(replacement)?.present(1, 0, site))
            assertFalse(newer.isMounted(source))
            assertFalse(current.isMounted(source))
            newer.dispose()
            assertTrue(current.isMounted(replacement))
            current.dispose()
            assertFalse(current.isMounted(replacement))
        }
    }

    @Test fun presentationTracksBothSitesAndWithdrawsBeforeTheNextPublication() {
        val slot = DeadlineSlot()
        val source = slot.replace(1, 0, 100, 100, null)
        assertFalse(slot.isPresented(source))
        val header = assertNotNull(slot.route(source)?.present(1, 0, Site.HEADER))
        assertTrue(slot.isPresented(source))
        val pending = assertNotNull(slot.route(source))
        assertFalse(slot.isPresented(source))
        val bar = assertNotNull(pending.present(1, 0, Site.QUESTION_BAR))
        header.dispose()
        assertTrue(slot.isPresented(source))
        assertFalse(bar.isCurrent(source))
        bar.dispose()
        assertFalse(slot.isPresented(source))
        val next = slot.replace(1, 0, 100, 99, null)
        assertNotNull(slot.route(next)?.present(1, 0, Site.HEADER))
        assertFalse(slot.isPresented(source))
        assertTrue(slot.isPresented(next))
        next.retire()
        assertFalse(slot.isPresented(next))
    }

    @Test fun onlyAnEnabledCurrentHeaderReplyMayReachTheWriter() {
        val slot = DeadlineSlot()
        val source = slot.replace(1, 0, 100, 100, null)
        val header = assertNotNull(slot.route(source)?.present(1, 0, Site.HEADER))
        val option = OptionView(0, "A", false)
        val run = Any()
        fun blocked(token: Any?, row: OptionView = option) {
            assertFalse(header.reply(source, token, row) { _, _ -> error("invalid reply") })
        }
        blocked(null)
        blocked(run)
        source.anchor(0, 100, run)
        blocked(Any())
        blocked(run, option.copy(tried = true))
        blocked(run, option.copy(index = -1))
        assertTrue(header.reply(source, run, option) { token, index -> token === run && index == 0 })
        source.checkpoint(run, 0)
        blocked(run)
    }

    @Test fun onlyACommittedCloseCanRetireTheCapturedStrip() {
        val slot = DeadlineSlot()
        val initial = slot.replace(1, 0, 100, 100, null)
        val old = assertNotNull(slot.route(initial)?.present(1, 0, Site.HEADER))
        assertFalse(old.acknowledge(initial, false, false) { error("uncommitted") })
        assertTrue(old.isCurrent(initial))
        val restored = slot.replace(1, 0, 100, 0, null)
        val header = assertNotNull(slot.route(restored)?.present(1, 0, Site.HEADER))
        assertFalse(old.acknowledge(initial, true, true) { error("stale") })
        assertFalse(old.acknowledge(restored, false, true) { error("wrong source") })
        assertTrue(header.isCurrent(restored))
        var exits = 0
        assertFalse(header.acknowledge(restored, false, true) {
            assertNull(slot.visible(1, 0))
            assertFalse(header.isCurrent(restored))
            exits++
        })
        assertFalse(header.acknowledge(restored, false, true) { error("duplicate") })
        assertEquals(1, exits)
    }

    @Test fun committedProgressCapsAQueuedFrameAtTheAlertBoundary() {
        val strip = DeadlineStrip(1000, 1000, null)
        val run = Any()
        strip.anchor(0, 1000, run)
        assertEquals("tick", strip.checkpoint(run, 200))
        assertEquals(listOf(0.2f), buildList {
            strip.draw(false, true, { 750 }) { _, line, alert ->
                assertEquals(true, alert)
                add(line)
            }
        })
    }

    @Test fun replacementInsideTheDrawClockOrExitLeavesOnlyTheNewSurface() {
        val slot = DeadlineSlot()
        slot.replace(1, 0, 1000, 1000, null)
        val first = checkNotNull(slot.visible(1, 0))
        first.anchor(0, 1000, Any())
        first.draw(true, false, {
            slot.replace(1, 0, 1000, 500, null)
            500L
        }) { _, _, _ -> error("retired draw") }
        val second = checkNotNull(slot.visible(1, 0))
        slot.close(second) {
            assertNull(slot.visible(1, 0))
            slot.replace(2, 0, 1000, 1000, StoryInstant(0))
        }
        assertEquals("00:00", slot.visible(2, 0)?.titleLabel)
    }

    @Test fun fullWaitReadsOnlyTheDrawClockAndSharesOneLineAcrossApps() {
        val strip = DeadlineStrip(1000, 1000, StoryInstant(405))
        var reads = 0
        var draws = 0
        val title = strip.titleLabel
        assertEquals("06:45", title)
        strip.anchor(10, 1000, Any())
        for (ms in 0L..1000L) {
            val here = ms !in 200L..799L
            assertSame(title, strip.titleLabel)
            assertEquals(draws, reads)
            strip.draw(here, false, {
                reads++
                ms + 10
            }) { site, fraction, alert ->
                draws++
                assertEquals(if (here) Site.HEADER else Site.QUESTION_BAR, site)
                assertEquals((1000 - ms) / 1000f, fraction)
                assertEquals(ms >= 800, alert)
            }
        }
        assertEquals(1001, reads)
        assertEquals(reads, draws)
    }

    @Test fun pauseFreezesWithoutAClockReadAndRejectsOldRuns() {
        val strip = DeadlineStrip(1000, 1000, null)
        val old = Any()
        val next = Any()
        assertNull(strip.titleLabel)
        strip.anchor(0, 1000, old)
        strip.anchor(750, 250, null)
        strip.draw(false, true, { error("paused") }) { _, line, _ -> assertEquals(0.3f, line) }
        strip.anchor(4_000_000, 250, next)
        assertNull(strip.checkpoint(old, 190))
        assertEquals("tick", strip.checkpoint(next, 200))
        assertNull(strip.checkpoint(next, 200))
        assertNull(strip.checkpoint(next, 250))
        assertEquals("tick", strip.checkpoint(next, 100))
        assertNull(strip.checkpoint(next, 0))
    }

    @Test fun zeroBudgetAndRetiredCallbacksCannotProduceAnExtraExit() {
        val strip = DeadlineStrip(0, 0, StoryInstant(10))
        strip.draw(true, false, { error("zero") }) { _, line, _ -> assertEquals(0f, line) }
        var exits = 0
        strip.retire {
            exits++
            strip.retire { error("nested exit") }
        }
        val stale = Any()
        strip.anchor(10, 0, stale)
        assertNull(strip.titleLabel)
        assertNull(strip.checkpoint(stale, 0))
        strip.draw(true, false, { error("retired") }) { _, _, _ -> error("retired") }
        strip.retire { error("duplicate exit") }
        assertEquals(1, exits)
    }

    @Test fun reducedMotionKeepsAPositiveWaitVisibleAcrossLongBoundaries() {
        val total = Long.MAX_VALUE
        val strip = DeadlineStrip(total, total, null)
        strip.anchor(0, total, Any())
        for (left in listOf(total, total / 5 + 1, total / 5, 1L, 0L)) {
            val expected = when (left) {
                total -> 1f
                total / 5 + 1 -> 0.3f
                total / 5 -> 0.2f
                1L -> 0.1f
                else -> 0f
            }
            strip.draw(true, true, { total - left }) { _, line, alert ->
                assertEquals(expected, line)
                assertEquals(left <= total / 5, alert)
            }
        }
    }

    @Test fun navigationInsideAFrameRevokesOnlyTheOldSurface() {
        val slot = DeadlineSlot()
        val wait = slot.replace(1, 0, 1000, 1000, StoryInstant(405))
        val run = Any()
        wait.anchor(0, 1000, run)
        val header = assertNotNull(slot.route(wait)?.present(1, 0, Site.HEADER))
        assertEquals("06:45", header.titleLabel)
        lateinit var bar: DeadlineSlot.Surface
        header.draw(false, {
            bar = assertNotNull(slot.route(wait)?.present(1, 0, Site.QUESTION_BAR))
            250L
        }) { _, _, _ -> error("queued header") }
        assertNull(header.titleLabel)
        assertNull(bar.titleLabel)
        header.dispose()
        assertEquals(listOf(Site.QUESTION_BAR to 0.5f), buildList {
            bar.draw(false, { 500 }) { site, line, _ -> add(site to line) }
        })
        bar.dispose()
        bar.draw(false, { error("disposed") }) { _, _, _ -> error("disposed") }
        assertEquals("tick", wait.checkpoint(run, 200))
        assertSame(wait, slot.visible(1, 0))
    }

    @Test fun stalePublicationAndDisposalCannotClearAReclaimedVisit() {
        val slot = DeadlineSlot()
        val old = slot.replace(1, 0, 1000, 1000, StoryInstant(405))
        val stale = assertNotNull(slot.route(old)?.present(1, 0, Site.HEADER))
        val delayed = assertNotNull(slot.route(old))
        val wait = slot.replace(1, 0, 1000, 500, StoryInstant(405))
        val first = assertNotNull(slot.route(wait)?.present(1, 0, Site.HEADER))
        val current = assertNotNull(slot.route(wait)?.present(1, 0, Site.HEADER))
        assertNull(slot.route(old))
        assertNull(delayed.present(1, null, Site.HEADER))
        assertNull(delayed.present(1, 0, Site.QUESTION_BAR))
        stale.dispose()
        first.dispose()
        assertNull(stale.titleLabel)
        assertNull(first.titleLabel)
        assertEquals("06:45", current.titleLabel)
        assertFalse(current.isCurrent(old))
        assertTrue(current.isCurrent(wait))
        assertNull(slot.route(wait)?.present(2, 0, Site.HEADER))
        assertNull(current.titleLabel)
        assertNull(slot.route(wait)?.present(1, 1, Site.HEADER))
        assertSame(wait, slot.visible(1, 0))
    }

    @Test fun delayedSameWaitRoutesCannotReplaceOrClearANewerHeader() {
        val slot = DeadlineSlot()
        val wait = slot.replace(1, 0, 1000, 1000, StoryInstant(405))
        val bar = assertNotNull(slot.route(wait))
        val hidden = assertNotNull(slot.route(wait))
        val route = assertNotNull(slot.route(wait))
        val header = assertNotNull(route.present(1, 0, Site.HEADER))
        assertNull(bar.present(1, 0, Site.QUESTION_BAR))
        assertNull(hidden.present(1, null, Site.HEADER))
        assertNull(route.present(1, 0, Site.QUESTION_BAR))
        bar.dispose()
        assertTrue(header.isCurrent(wait))
        assertEquals("06:45", header.titleLabel)
        header.dispose()
        assertFalse(header.isCurrent(wait))
        assertNull(route.present(1, 0, Site.HEADER))
    }

    @Test fun aHiddenOrCancelledRouteCannotReopenThePreviousMount() {
        val slot = DeadlineSlot()
        val wait = slot.replace(1, 0, 1000, 1000, StoryInstant(405))
        val header = assertNotNull(slot.route(wait)?.present(1, 0, Site.HEADER))
        val hidden = assertNotNull(slot.route(wait))
        assertFalse(header.isCurrent(wait))
        assertNull(header.titleLabel)
        header.draw(false, { error("navigating") }) { _, _, _ -> error("navigating") }
        assertNull(hidden.present(1, null, Site.HEADER))
        assertNull(hidden.present(1, 0, Site.HEADER))
        val cancelled = assertNotNull(slot.route(wait))
        cancelled.dispose()
        assertNull(cancelled.present(1, 0, Site.HEADER))
        val bar = assertNotNull(slot.route(wait)?.present(1, 0, Site.QUESTION_BAR))
        assertFalse(bar.isCurrent(wait))
        assertSame(wait, slot.visible(1, 0))
    }

    @Test fun directRetirementDetachesBeforeExitAndAllowsReentrantReplacement() {
        val slot = DeadlineSlot()
        val wait = slot.replace(1, 0, 1000, 1000, StoryInstant(405))
        val header = assertNotNull(slot.route(wait)?.present(1, 0, Site.HEADER))
        wait.anchor(0, 1000, Any())
        header.draw(false, {
            wait.retire {
                assertFalse(wait.live)
                assertFalse(header.isCurrent(wait))
                assertNull(slot.visible(1, 0))
                assertNull(slot.route(wait))
                slot.replace(1, 0, 1000, 500, StoryInstant(405))
            }
            500L
        }) { _, _, _ -> error("retired") }
        val next = assertNotNull(slot.visible(1, 0))
        val pending = assertNotNull(slot.route(next))
        slot.close(wait) { error("double exit") }
        next.retire()
        assertNull(pending.present(1, 0, Site.HEADER))
        assertNull(slot.visible(1, 0))
    }
}
