package studio.ui.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.ui.hub.TitleHistory.Done
import studio.ui.hub.TitleHistory.Episode
import studio.ui.hub.TitleHistory.Finished
import studio.ui.hub.TitleHistory.Locked
import studio.ui.hub.TitleHistory.Reached
import studio.ui.hub.TitleHistory.Snapshot
import studio.ui.hub.TitleHistory.WhatYouDid

class TitleHistoryTest {
    private fun episode(number: Int) = Episode("name-$number", "day-$number")

    private fun page(done: Int, current: Int? = null, line: (Int) -> String? = { "line-$it" }): TitleHistory {
        val snapshot = Snapshot(done, current, 9723)
        return checkNotNull(TitleHistory.from(6, snapshot, ::episode) { Finished(snapshot, it, line(it)) })
    }

    @Test fun roadsSharingAnEndingShowTheSameFifthLine() {
        val fifth = "synthetic-281"
        val a = page(5) { if (it == 5) fifth else "road-A-$it" }
        val b = page(5) { if (it == 5) fifth else "road-B-$it" }
        assertEquals(Done(5, episode(5), fifth), a.rows[4])
        assertEquals(a.rows[4], b.rows[4])
    }

    @Test fun distinctEndingsAreCopiedFromTheSelectedResultVerbatim() {
        for (line in listOf("  synthetic-A  ", "synthetic-B\n…")) {
            val history = page(5) { if (it == 5) line else "other" }
            assertEquals(line, (history.rows[4] as Done).notificationLine)
        }
    }

    @Test fun threeDoneOneInProgressTwoLockedAndOneTotal() {
        val history = page(3, 4)
        assertEquals(
            listOf(
                Done(1, episode(1), "line-1"),
                Done(2, episode(2), "line-2"),
                Done(3, episode(3), "line-3"),
                Reached(4, episode(4), true),
                Locked(5),
                Locked(6),
            ),
            history.rows,
        )
        assertEquals(9723L, history.playSeconds)
    }

    @Test fun lockedRowsNeverFetchMetadataAndUnfinishedRowsNeverFetchEndings() {
        val snapshot = Snapshot(1, 2, 0)
        val history = TitleHistory.from(6, snapshot, {
            check(it <= 2)
            episode(it)
        }) {
            check(it == 1)
            Finished(snapshot, it, "end")
        }
        assertEquals((3..6).map(::Locked), checkNotNull(history).rows.drop(2))
    }

    @Test fun nextUnstartedEpisodeKeepsItsMetadataWithoutAnEnding() {
        for (done in 0..5) {
            val history = page(done)
            assertEquals(Reached(done + 1, episode(done + 1), false), history.rows[done])
            assertNull(history.open(history.rows[done]))
        }
    }

    @Test fun onlyCompletedRowsOpenTheirOwnDecisionSheet() {
        val history = page(3, 4)
        for (row in history.rows) {
            assertEquals(if (row.number <= 3) WhatYouDid(row.number) else null, history.open(row))
        }
        val finished = page(6)
        assertEquals(WhatYouDid(6), finished.open(finished.rows.last()))
    }

    @Test fun copiedOrStaleRowsCannotOpenEvenWhenVisibleDataMatches() {
        val history = page(3, 4)
        val shown = history.rows.first() as Done
        assertNull(history.open(shown.copy()))
        assertNull(page(3, 4).open(shown))
        assertNull(page(0).open(shown))
    }

    @Test fun rowsCannotBeSubstitutedAfterProjection() {
        val history = page(3, 4)
        assertThrows(UnsupportedOperationException::class.java) {
            (history.rows as MutableList)[5] = Done(6, episode(6), "other")
        }
    }

    @Test fun absentOrBlankEndingNeverSubstitutesAnotherLine() {
        for (missing in listOf(null, "   ")) {
            val history = page(2) { if (it == 2) missing else "previous" }
            assertNull((history.rows[1] as Done).notificationLine)
        }
    }

    @Test fun missingMismatchedAndForeignResultsProduceNoHistory() {
        val current = Snapshot(1, 2, 0)
        val prior = Snapshot(1, 2, 0)
        for (bad in listOf(null, Finished(current, 2, "wrong"), Finished(prior, 1, "stale"))) {
            assertNull(TitleHistory.from(6, current, ::episode) { bad })
        }
    }

    @Test fun invalidProgressNeverReadsStoryData() {
        for (bad in listOf(
            Snapshot(1, 2, 0, unreadable = true),
            Snapshot(0, 4, 0),
            Snapshot(2, 2, 0),
            Snapshot(6, 7, 0),
            Snapshot(7, null, 0),
            Snapshot(-1, null, 0),
            Snapshot(0, null, -1),
        )) {
            assertNull(TitleHistory.from(6, bad, { error("metadata read") }, { error("result read") }))
        }
    }
}
