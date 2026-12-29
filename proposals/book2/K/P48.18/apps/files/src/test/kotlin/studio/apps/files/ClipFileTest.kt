package studio.apps.files

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.files.clip.ClipFile
import studio.apps.files.doc.ClipRow
import studio.apps.files.doc.DetailAttempt
import studio.apps.files.doc.DetailTarget
import studio.apps.files.scan.LineTarget
import studio.kernel.AssetId

class ClipFileTest {
    private val clip = AssetId("sample")
    private val poster = AssetId("cover")
    private val opened = mutableListOf<Pair<AssetId, Int>>()
    private val route: (AssetId, Int) -> Unit = { asset, frame -> opened.add(asset to frame) }
    private fun file(fps: Int = 24, frames: Int = 60) =
        ClipFile("entry", "X", poster, clip, frames, fps, "11:01", null, "")

    @Test fun rowAndPanelShareFactsAndOnlyTheTapRequestsAViewer() {
        val item = file()
        assertEquals(poster, item.poster)
        assertEquals("11:01", item.made)
        assertNull(item.sent)
        assertEquals("", item.device)
        assertEquals(2500L, item.durationMs)
        assertEquals(24, item.fps)
        assertTrue(opened.isEmpty())
        item.open(route)
        assertEquals(clip to 0, opened.single())
    }

    @Test fun panelTargetsDirectoryEntryAndClosesAfterOneAcceptedAnswer() {
        val attempts = mutableListOf<DetailTarget>()
        val current = DetailAttempt { attempts.add(it) }
        val panel = DetailTarget("entry")
        val item = file()
        assertNull(item.answer { if (it == DetailTarget(clip.value)) current else null })
        val first = assertNotNull(item.answer { if (it == panel) current else null })
        val duplicate = assertNotNull(item.answer { current })
        assertTrue(first())
        assertFalse(first())
        assertFalse(duplicate())
        assertNull(item.answer { current })
        assertEquals(listOf(panel), attempts)
        assertTrue(opened.isEmpty())
    }

    @Test fun replacedAttemptOrClosedPanelRejectsSavedAction() {
        val item = file()
        var current: DetailAttempt? = DetailAttempt { error("stale") }
        val old = assertNotNull(item.answer { current })
        current = DetailAttempt { error("closed") }
        assertFalse(old())
        val stale = assertNotNull(item.answer { current })
        current = null
        assertFalse(stale())
    }

    @Test fun readingThreeRowsKeepsTheirCitationsAndRequestsNothing() {
        val lines = List(3) { LineTarget("log", it + 3) }
        val rows = lines.mapIndexed { index, line -> ClipRow(line, file(), 1000L * index) }
        assertEquals(lines, rows.map { it.source })
        assertTrue(opened.isEmpty())
        assertTrue(rows.last().open(route))
        assertEquals(clip to 48, opened.single())
        assertSame(lines.last(), rows.last().source)
    }

    @Test fun fractionalLastFrameAndInvalidTimes() {
        val item = file(frames = 25)
        assertEquals(1042L, item.durationMs)
        for (ms in listOf(Long.MIN_VALUE, -1L, 1042L, Long.MAX_VALUE)) {
            assertFalse(ClipRow(LineTarget("log", 2), item, ms).open(route))
        }
        assertTrue(opened.isEmpty())
        for (ms in listOf(0L, 41L, 42L, 999L, 1000L, 1041L)) assertTrue(item.openAt(ms, route))
        assertEquals(listOf(0, 0, 1, 23, 24, 24), opened.map { it.second })
    }

    @Test fun everyFrameOfNinetySecondsOpensAtItsFirstWholeMillisecond() {
        for (rate in listOf(24, 25, 30)) {
            val item = file(rate, 90 * rate)
            for (frame in 0 until item.frames) {
                val ms = (frame * 1000L + rate - 1) / rate
                assertTrue(item.openAt(ms, route))
                assertEquals(clip to frame, opened.last())
            }
        }
    }
}
