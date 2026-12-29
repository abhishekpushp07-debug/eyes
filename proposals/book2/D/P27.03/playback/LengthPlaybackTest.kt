package studio.script.compiler

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback as Player
import studio.apps.recorder.play.RecordingView as View
import studio.kernel.ThreadId
import studio.script.compiler.bind.RecordingAudioBinding as Binding
import studio.script.compiler.resolve.RecordingResolver as R
import studio.script.model.SpeechProfile

class LengthPlaybackTest {
    private val notice = R.Notice(ThreadId("elsewhere"))
    private val profile = SpeechProfile()
    private val start = listOf(R.On, R.Context(ThreadId("room"), "Room"), notice,
        R.Line("A", profile), notice, R.Line("B", profile), notice, R.Line("C", profile), notice)
    private val short = listOf(100L, 2500L, 2999L)
    private val long = listOf(200L, 5000L, 7999L)

    private fun bind(
        seconds: Int,
        duration: Long,
        marks: List<Long>,
        publish: (Player.Track, Player.Track) -> Unit,
    ) = bindPaths("room", listOf("one" to (start + listOf(R.Off(seconds), notice, R.Line("outside")))),
        Binding.VoiceAsset("voice", duration, 64), Binding.Timing.Shared(marks),
        Binding.VoiceLimits(9000, 128), "one", publish)

    private fun tracks(seconds: Int, duration: Long, marks: List<Long>): Pair<Player.Track, Player.Track> {
        var published: Pair<Player.Track, Player.Track>? = null
        assertIs<Binding.Bound>(bind(seconds, duration, marks) { written, voiced ->
            assertNull(published)
            published = written to voiced
        })
        return assertNotNull(published)
    }

    @Test fun lastMarkMustBeInsideTheAssetEvenWhenTheWriterGivesMoreTime() {
        for (end in listOf(3000L, 3001L, 10999L)) {
            val result = bind(11, 3000, short.dropLast(1) + end) { _, _ -> fail("Invalid voice published") }
            assertEquals<Binding.Result>(Binding.Rejected("BIND_RECORDING_MARKS_RANGE", "one"), result)
        }
        assertEquals(2999L, tracks(11, 3000, short).second.lines.last().markMs)
        assertEquals(7999L, tracks(1, 8000, long).second.lines.last().markMs)
    }

    @Test fun invalidSiblingCannotPublishAnAlreadyResolvedSelection() {
        val route = start + R.Off(11)
        val timing = Binding.Timing.ByBranch(listOf(Binding.Group("one", short),
            Binding.Group("two", short.dropLast(1) + 3000L)))
        val result = bindPaths("room", listOf("one" to route, "two" to route),
            Binding.VoiceAsset("voice", 3000, 64), timing, Binding.VoiceLimits(9000, 128), "one") { _, _ ->
            fail("Partial binding published")
        }
        assertEquals<Binding.Result>(Binding.Rejected("BIND_RECORDING_MARKS_RANGE", "two"), result)
    }

    @Test fun noticesRemainNeutralAndInOrderOnBothTimelines() {
        fun checkRows(seconds: Int, marks: List<Long>, original: List<Long>, projected: List<Long>) {
            val (written, voiced) = tracks(seconds, marks.last() + 1, marks)
            val rows = assertNotNull(written.rows)
            val markedRows = assertNotNull(voiced.rows)
            assertEquals(seconds * 1000L, written.durationMs)
            assertEquals(marks.last() + 1, voiced.durationMs)
            assertEquals(original, rows.map { it.offsetMs })
            assertEquals(projected, markedRows.map { it.offsetMs })
            val silent = View(rows, written.durationMs, { null }, { fail() })
            assertEquals(original.filterIndexed { i, _ -> i % 2 == 1 }, silent.scrubber.ticksMs)
            assertEquals(listOf("A", "B", "C"), voiced.lines.map { it.text })
            assertEquals(marks, voiced.lines.map { it.markMs })
            for (i in rows.indices) {
                assertSame(rows[i].target, markedRows[i].target)
                if (i % 2 == 0) {
                    assertNull(markedRows[i].target)
                    assertTrue(markedRows[i].row.isNotification)
                    assertEquals("a notification arrived", markedRows[i].text)
                    assertNull(silent.longPress(i))
                }
            }
            silent.tap(5)
            assertEquals(original[5], silent.scrubber.positionMs)
            silent.close()
        }
        checkRows(11, short, listOf(0, 0, 2000, 4500, 6500, 9000, 11000), listOf(0, 100, 2000, 2500, 2999, 2999, 3000))
        checkRows(1, long, listOf(0, 0, 181, 409, 590, 818, 1000), listOf(0, 200, 200, 5000, 5000, 7999, 7999))
    }

    internal class Clip(override val voicePath: Player.VoicePath?) : Player.VoiceClip {
        override var positionMs = 0L
        val intervals = mutableListOf<Pair<Long, Long>>()
        val seeks = mutableListOf<Long>()
        var releases = 0
        private var audible = false

        override fun play(fromMs: Long, untilMs: Long) {
            check(!audible && releases == 0 && fromMs < untilMs)
            intervals += fromMs to untilMs
            positionMs = fromMs
            audible = true
        }
        fun sample(ms: Long) {
            check(audible)
            positionMs = ms
            if (ms >= intervals.last().second) audible = false
        }
        override fun seek(toMs: Long) {
            seeks += toMs
            positionMs = toMs
        }
        override fun pause() { audible = false }
        override fun fadeOut(durationMs: Long) = error("No hurry requested")
        override fun confirmSilence() = !audible
        override fun release() {
            check(!audible)
            releases++
        }
    }

    @Test fun finishedViewSeeksPastWrittenEndAndRestoresTheLastMarkOnMute() {
        val (_, track) = tracks(1, 8000, long)
        val audio = Player.Selection().apply { focus(true) }
        val clip = Clip(track.voicePath)
        val owner = audio.Finished("one", track, { null }) { fail() }
        val view = assertNotNull(owner.replace(audio.select(track, clip)))
        val cursor = view.scrubber
        assertEquals(long, cursor.ticksMs)
        assertNull(view.highlighted)
        cursor.play()
        clip.sample(5200)
        cursor.frame()
        assertSame(view.rows[3], view.highlighted)
        for (i in listOf(0, 2, 4, 6)) {
            view.tap(i)
            assertNull(view.longPress(i))
        }
        assertEquals(5200L, cursor.positionMs)
        assertEquals(listOf(0L), clip.seeks)
        cursor.seek(7998)
        assertSame(view.rows[3], view.highlighted)
        cursor.seek(Long.MAX_VALUE)
        assertEquals(8000L, clip.positionMs)
        assertFalse(cursor.playing)
        cursor.seek(Long.MIN_VALUE)
        assertNull(view.highlighted)
        view.tap(5)
        assertSame(view.rows[5], view.highlighted)
        assertEquals(listOf(0L, 7998, 8000, 0, 7999), clip.seeks)
        cursor.play()
        assertEquals(7999L to 8000L, clip.intervals.last())
        val copy = assertNotNull(owner.save(view))
        audio.withdraw()
        assertEquals(1, clip.releases)
        val muted = assertNotNull(owner.replaceMuted(copy) { 0L })
        assertFalse(muted.scrubber.hasSound)
        assertEquals(7999L, muted.scrubber.positionMs)
        assertSame(muted.rows[5], muted.selected)
        owner.withdraw()
    }

    @Test fun shorterFileEndsWithoutPlayingTheRemainderOfTheWrittenTimeline() {
        val (_, track) = tracks(11, 3000, short)
        val audio = Player.Selection().apply { focus(true) }
        val clip = Clip(track.voicePath)
        val owner = audio.Finished("one", track, { null }) { fail() }
        val view = assertNotNull(owner.replace(audio.select(track, clip)))
        val cursor = view.scrubber
        view.tap(5)
        assertEquals(2999L, clip.positionMs)
        cursor.play()
        clip.sample(3000)
        cursor.frame()
        assertEquals(3000L, cursor.positionMs)
        assertFalse(cursor.playing)
        assertSame(view.rows[5], view.highlighted)
        cursor.seek(11000)
        assertEquals(3000L, clip.seeks.last())
        cursor.play()
        assertEquals(listOf(2999L to 3000L, 0L to 3000L), clip.intervals)
        audio.withdraw()
        assertTrue(cursor.isClosed)
        assertEquals(1, clip.releases)
    }

    @Test fun liveStopsAtTheNextMarkAndThenAtTheShorterClipEndBeforeDirectorReveal() {
        val (_, track) = tracks(11, 3000, short)
        val audio = Player.Selection().apply { focus(true) }
        val clip = Clip(track.voicePath)
        val shown = mutableListOf<Player.Caption>()
        val live = Player(track, audio.select(track, clip)) { shown += it }
        for ((index, end) in listOf(2500L, 2999L, 3000L).withIndex()) {
            live.beginLine(index)
            assertEquals(short[index] to end, clip.intervals.last())
            assertFailsWith<IllegalStateException> { live.seek(0) }
            clip.sample(end - 1)
            live.frame()
            assertTrue(live.playing)
            clip.sample(end + 1)
            live.frame()
            assertEquals(end, live.positionMs)
            assertFalse(live.playing)
            assertEquals(index, shown.size)
            live.finishLine(index)
            live.finishLine(index)
            assertEquals(track.lines.take(index + 1), shown)
        }
        assertTrue(clip.seeks.isEmpty())
        audio.withdraw()
        assertEquals(1, clip.releases)
    }
}
