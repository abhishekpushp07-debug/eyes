package studio.script.compiler

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback as Player
import studio.apps.recorder.play.RecordingView as View
import studio.apps.recorder.play.searchResult
import studio.engine.search.Query
import studio.engine.search.RecordingIndex
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.LengthPlaybackTest.Clip
import studio.script.compiler.bind.RecordingAudioBinding as Binding
import studio.script.compiler.resolve.RecordingResolver as R
import studio.script.model.SpeechProfile

class IndexedPlaybackTest {
    private val thread = ThreadId("room")
    private val line = R.Line("Echo", SpeechProfile())
    private val notice = R.Notice(ThreadId("elsewhere"))
    private val start = listOf(R.Line("outside"), R.On, R.Context(thread, "Room"), line, notice)
    private val end = listOf(R.Gap(1_000_000), R.Off(1), line, R.Scene, R.Line("next"))
    private val full = start + listOf(line, notice, R.Line("Tail", SpeechProfile())) + end
    private val short = start + end
    private val ticks = listOf(200L, 5000L, 7999L)
    private val audio = Player.Selection().apply { focus(true) }
    private val question = View.Question("q")
    private val sent = mutableListOf<View.Request>()

    private inner class History(branch: String) {
        val index = RecordingIndex()
        lateinit var written: Player.Track
        lateinit var voiced: Player.Track

        init {
            val routes = listOf("roomA" to full, "twin" to full, "short" to short)
            val timing = Binding.Timing.ByBranch(listOf(Binding.Group("short", ticks.take(1)),
                Binding.Group("twin", ticks), Binding.Group("roomA", ticks)))
            assertIs<Binding.Bound>(bindPaths("room", routes, Binding.VoiceAsset("voice", 8000, 64),
                timing, Binding.VoiceLimits(9000, 128), branch) { original, marked ->
                written = original
                voiced = marked
            })
            // Replay the stopped history by source position at a single synthetic story minute.
            val steps = routes.single { it.first == branch }.second
            val plan = assertIs<R.Plans>(R.resolve(steps))
            val take = plan.takes.single()
            val at = StoryInstant(31)
            val owner = index.start(thread, take.definition.place)
            val rows = assertNotNull(written.rows)
            assertEquals(take.marks.size, rows.size)
            for ((i, mark) in take.marks.withIndex()) {
                val entry = rows[i]
                assertTrue(index.reveal(owner, mark.position.toLong(), at, entry.row, entry.target?.messageId))
            }
            assertTrue(index.stop(owner, written.durationMs))
            val after = plan.scene.single { it.offRecord }.position
            assertTrue(index.narration(thread, after.toLong(), at, assertIs<R.Line>(steps[after]).text))
        }

        fun hit(position: Long) = assertNotNull(index.playback(
            index.query(Query("Echo")).single { it.hit.entry.location.seq == position }))
    }

    @Test fun duplicateSpeechAndOffRecordWordsStayOnTheirWrittenPaths() {
        for (branch in listOf("roomA", "short")) {
            val history = History(branch)
            val results = history.index.query(Query("Echo"))
            val spoken = results.filter { it.speech != null }.sortedBy { it.hit.entry.location.seq }
            val positions = if (branch == "roomA") listOf(3L, 5L) else listOf(3L)
            assertEquals(positions, spoken.map { it.hit.entry.location.seq })
            assertTrue(spoken.all { it.speech?.offsetMs == 0L })
            assertNull(history.index.playback(results.single { it.speech == null }))
            assertTrue(history.index.query(Query("notification")).isEmpty())
            assertTrue(history.index.query(Query("outside")).isEmpty())
            assertTrue(history.index.query(Query("next")).isEmpty())
            val hit = history.hit(3)
            assertEquals(1000L, hit.writtenLengthMs)
            assertEquals(if (branch == "roomA") 5 else 2, hit.rows.size)
            assertEquals(positions.size, history.voiced.lines.count { it.text == "Echo" })
        }
    }

    @Test fun exactSecondHitSurvivesSeekPauseMuteAndReturnToVoice() {
        val history = History("roomA")
        val hit = history.hit(5)
        val owner = assertNotNull(audio.searchResult("take", hit, history.written, history.voiced,
            { history.hit(5) }, { question }, sent::add))
        assertSame(history.voiced, owner.track)
        val clip = Clip(owner.track.voicePath)
        val view = assertNotNull(owner.replace(audio.select(owner.track, clip)))
        val target = View.MessageTarget(thread, "fixture-5")
        assertEquals(listOf(0L, 0L, 0L, 1L, 1L), hit.rows.map { it.caption.offsetMs })
        assertEquals(listOf(200L, 200L, 5000L, 5000L, 7999L), view.rows.map { it.offsetMs })
        assertEquals(ticks, view.scrubber.ticksMs)
        view.tap(hit.selectedRow)
        assertEquals(5000L, clip.positionMs)
        assertSame(view.rows[2], view.selected)
        assertEquals(target, view.highlighted?.target)
        view.tap(3)
        assertNull(view.longPress(3))
        assertEquals(listOf(0L, 5000L), clip.seeks)
        view.scrubber.play()
        assertEquals(5000L to 8000L, clip.intervals.single())
        clip.sample(5200)
        view.scrubber.pause()
        assertEquals(5200L, view.scrubber.positionMs)
        assertEquals(target, view.highlighted?.target)
        view.tap(hit.selectedRow)
        val pending = assertNotNull(view.longPress(hit.selectedRow))
        val copy = assertNotNull(owner.save(view))
        audio.withdraw()
        assertEquals(1, clip.releases)
        assertNull(owner.replaceMuted(copy.copy(selected = view.rows.first().target)) { 0L })
        val muted = assertNotNull(owner.replaceMuted(copy) { 0L })
        assertFalse(muted.scrubber.hasSound)
        assertEquals(5000L, muted.scrubber.positionMs)
        assertSame(muted.rows[2], muted.selected)
        assertSame(muted.selected, muted.highlighted)
        pending.choose(View.Action.ANSWER)
        assertTrue(sent.isEmpty())
        assertNotNull(muted.longPress(hit.selectedRow)).choose(View.Action.ANSWER)
        val saved = assertNotNull(owner.save(muted))
        val next = Clip(owner.track.voicePath)
        val restored = assertNotNull(owner.replace(audio.select(owner.track, next), saved))
        assertEquals(5000L, next.positionMs)
        assertEquals(target, restored.selected?.target)
        assertEquals(listOf(View.Action.SAVE), assertNotNull(restored.longPress(hit.selectedRow)).actions)
        assertEquals<View.Request>(View.Request.Answer("q", target), sent.single())
        assertEquals(1000L, history.hit(5).writtenLengthMs)
        assertSame(hit.rows, history.hit(5).rows)
        owner.withdraw()
        audio.withdraw()
        assertEquals(1, next.releases)
    }

    @Test fun matchingSiblingCannotSupplyEitherTimelineOrSpendTheCurrentGrant() {
        val history = History("roomA")
        val sibling = History("twin")
        val hit = history.hit(5)
        assertEquals(history.voiced.lines, sibling.voiced.lines)
        assertEquals(hit.rows.map { it.messageId }, sibling.hit(5).rows.map { it.messageId })
        fun rejected(original: Player.Track, marked: Player.Track) {
            assertNull(audio.searchResult("take", hit, original, marked, { hit },
                { fail("Unrelated path opened a question") }, sent::add))
        }
        rejected(sibling.written, sibling.voiced)
        rejected(history.written, sibling.voiced)
        rejected(history.written, History("short").voiced)
        val owner = assertNotNull(audio.searchResult("take", hit, history.written, history.voiced,
            { hit }, { question }, sent::add))
        val other = Clip(sibling.voiced.voicePath)
        val foreign = audio.select(sibling.voiced, other)
        assertNull(owner.replace(foreign))
        assertTrue(foreign.availableFor(sibling.voiced))
        val current = Clip(history.voiced.voicePath)
        val view = assertNotNull(owner.replace(audio.select(history.voiced, current)))
        assertEquals(1, other.releases)
        view.tap(hit.selectedRow)
        view.scrubber.play()
        val wrong = Clip(sibling.voiced.voicePath)
        assertFailsWith<IllegalArgumentException> { audio.select(owner.track, wrong) }
        assertTrue(view.scrubber.playing)
        assertEquals(0, current.releases)
        assertEquals(0, wrong.releases)
        assertEquals(5000L, current.positionMs)
        audio.withdraw()
        assertEquals(1, current.releases)
    }

    @Test fun aNoticeOnlyProjectionAndUntargetedSpeechCannotAuthorizeSound() {
        val history = History("roomA")
        val hit = history.hit(3)
        val rows = assertNotNull(history.written.rows)
        assertFailsWith<IllegalArgumentException> { View.Entry(rows.first().row, null) }
        val empty = Player.Track.finished(rows.filter { !it.selectable }, 8000, history.voiced.voicePath)
        assertFalse(empty.hasVoiceMarks)
        assertNull(audio.searchResult("take", hit, history.written, empty, { hit }, { fail() }, sent::add))
        val collapsed = Player.Track.finished(rows, 8000, history.voiced.voicePath)
        assertFalse(collapsed.hasVoiceMarks)
        assertNull(audio.searchResult("take", hit, history.written, collapsed, { hit }, { fail() }, sent::add))
    }

    @Test fun originalRowsCannotAuthorizeASiblingPathOrACopyOfTheWrittenTake() {
        val history = History("roomA")
        val hit = history.hit(5)
        val rows = assertNotNull(history.voiced.rows)
        val written = history.written
        val sibling = History("twin")
        val rebuilt = Player.Track.finished(rows, 8000, sibling.voiced.voicePath)
        assertNull(audio.searchResult("take", hit, written, rebuilt, { hit }, { fail() }, sent::add))
        val clone = Player.Track.finished(assertNotNull(written.rows), written.durationMs)
        assertNull(audio.searchResult("take", hit, clone, history.voiced, { hit }, { fail() }, sent::add))
        assertNotNull(audio.searchResult("take", hit, written, history.voiced, { hit }, { null }, sent::add))
    }

    @Test fun changingOnlyTheDuplicateDuringConfirmationRetiresTheOldScreen() {
        val history = History("roomA")
        var hit = history.hit(5)
        var switch = false
        val owner = assertNotNull(audio.searchResult("take", hit, history.written, history.voiced, { hit }, {
            if (switch) hit = history.hit(3)
            question
        }, sent::add))
        val clip = Clip(history.voiced.voicePath)
        val view = assertNotNull(owner.replace(audio.select(owner.track, clip)))
        view.tap(hit.selectedRow)
        view.scrubber.play()
        val action = assertNotNull(view.longPress(hit.selectedRow))
        switch = true
        action.choose(View.Action.ANSWER)
        assertTrue(view.scrubber.isClosed)
        assertFalse(question.answered)
        assertTrue(sent.isEmpty())
        audio.withdraw()
        assertEquals(1, clip.releases)
        hit = history.hit(5)
        assertNull(owner.replaceMuted { 0L })
    }

    @Test fun switchingTwinsDuringTapRetiresThePlayingScreenBeforeSeekReturns() =
        switchTwin(seek = true)

    @Test fun switchingTwinsAtTheFinalSampleCannotBeHiddenByRelease() =
        switchTwin(seek = false)

    @Test fun queuedAnswerAndRestoreDuringFinalSampleCannotSpendTheTwinGrant() =
        switchTwin(seek = false, reenter = true)

    private fun switchTwin(seek: Boolean, reenter: Boolean = false) {
        val original = History("roomA")
        val twin = History("twin")
        val hit = original.hit(5)
        val other = twin.hit(5)
        assertEquals(hit.rows.map { it.caption to it.messageId }, other.rows.map { it.caption to it.messageId })
        assertEquals(original.voiced.lines, twin.voiced.lines)
        assertNotSame(hit.rows, other.rows)
        assertNotSame(original.voiced.voicePath, twin.voiced.voicePath)
        var current = hit
        val retry = View.Question(question.id)
        var reads = 0
        val owner = assertNotNull(audio.searchResult("take", hit, original.written, original.voiced,
            { current }, {
                reads++
                question
            }, sent::add))
        val initial = assertNotNull(owner.replaceMuted { 0L })
        initial.tap(hit.selectedRow)
        val copy = assertNotNull(owner.save(initial))
        assertEquals(5000L, copy.positionMs)
        val clip = Clip(owner.track.voicePath)
        var switch: (() -> Unit)? = null
        val handle = object : Player.VoiceClip by clip {
            override fun seek(toMs: Long) {
                clip.seek(toMs)
                if (seek && toMs == 5000L) switch?.invoke()
            }
            override val positionMs: Long
                get() = clip.positionMs.also { if (!seek) switch?.invoke() }
            override fun release() {
                clip.release()
                // A late callback can put the old result back before save returns.
                if (!reenter) current = hit
            }
        }
        val view = assertNotNull(owner.replace(audio.select(owner.track, handle), copy))
        if (seek) view.tap(0)
        view.scrubber.play()
        val menu = assertNotNull(view.longPress(hit.selectedRow))
        val before = reads
        val next = Clip(twin.voiced.voicePath)
        var reserved: Player.Selection.Occurrence? = null
        switch = {
            switch = null
            current = other
            if (reenter) {
                menu.choose(View.Action.ANSWER)
                assertNull(owner.save(view))
                val grant = audio.select(twin.voiced, next)
                reserved = grant
                assertNull(owner.replace(grant, copy.copy()))
                assertTrue(grant.availableFor(twin.voiced))
            }
        }
        if (seek) view.tap(hit.selectedRow) else assertNull(owner.save(view))
        assertNull(switch)
        assertTrue(view.scrubber.isClosed)
        assertEquals(1, clip.releases)
        assertEquals(5000L, clip.seeks.last())
        if (!reenter) {
            audio.withdraw()
            assertSame(hit, current)
            assertNull(owner.replaceMuted(copy.copy()) { 0L })
            current = other
        }
        val grant = reserved ?: audio.select(twin.voiced, next)
        assertNull(audio.searchResult("take", hit, original.written, original.voiced,
            { current }, { fail("Stale hit opened the twin question") }, sent::add))
        assertNull(owner.replace(grant, copy))
        assertNull(owner.save(view))
        menu.choose(View.Action.ANSWER)
        assertNull(view.longPress(hit.selectedRow))
        assertEquals(before, reads)
        assertTrue(grant.availableFor(twin.voiced))
        assertTrue(next.seeks.isEmpty() && next.intervals.isEmpty())
        assertEquals(0, next.releases)
        assertTrue(sent.isEmpty())
        assertFalse(question.answered || retry.answered)
        val fresh = assertNotNull(audio.searchResult("take", other, twin.written, twin.voiced,
            { current }, { retry }, sent::add))
        assertNull(fresh.replace(grant, copy.copy()))
        val replacement = assertNotNull(fresh.replace(grant))
        replacement.tap(other.selectedRow)
        assertEquals(listOf(0L, 5000L), next.seeks)
        assertSame(assertNotNull(twin.written.rows)[other.selectedRow].target, replacement.selected?.target)
        assertNotNull(replacement.longPress(other.selectedRow)).choose(View.Action.ANSWER)
        assertTrue(retry.answered)
        assertFalse(question.answered)
        assertEquals<View.Request>(View.Request.Answer("q", View.MessageTarget(thread, "fixture-5")), sent.single())
        audio.withdraw()
        assertEquals(1, next.releases)
        assertEquals(1, clip.releases)
    }

    @Test fun throwingAfterSwitchRetiresBothCopiesBeforeStopReentry() =
        interruptedSample(loseSilence = false)

    @Test fun losingSilenceAfterSwitchKeepsTheReadFailureAndBlocksBothCopies() =
        interruptedSample(loseSilence = true)

    private fun interruptedSample(loseSilence: Boolean) {
        val original = History("roomA")
        val twin = History("twin")
        val hit = original.hit(5)
        val other = twin.hit(5)
        assertEquals(original.voiced.lines, twin.voiced.lines)
        assertNotSame(hit.rows, other.rows)
        var current = hit
        var reads = 0
        val owner = assertNotNull(audio.searchResult("take", hit, original.written, original.voiced,
            { current }, {
                reads++
                question
            }, sent::add))
        val first = assertNotNull(owner.replaceMuted { 0L })
        first.tap(hit.selectedRow)
        val saved = assertNotNull(owner.save(first))
        val copies = List(2) { saved.copy() }
        val clip = Clip(owner.track.voicePath)
        val failure = IllegalStateException("position lost")
        val lost = IllegalStateException("silence lost")
        val events = mutableListOf<String>()
        lateinit var stale: () -> Unit
        val handle = object : Player.VoiceClip by clip {
            override val positionMs: Long
                get() {
                    events += "sample"
                    current = other
                    throw failure
                }

            override fun pause() {
                events += "pause"
                current = hit
                stale()
                clip.pause()
            }

            override fun confirmSilence(): Boolean {
                events += "confirm"
                stale()
                if (loseSilence) throw lost
                return clip.confirmSilence()
            }

            override fun release() {
                events += "release"
                stale()
                clip.release()
            }
        }
        val old = audio.select(owner.track, handle)
        val view = assertNotNull(owner.replace(old, saved))
        view.scrubber.play()
        clip.sample(5200)
        val menu = assertNotNull(view.longPress(hit.selectedRow))
        val before = reads
        stale = {
            assertTrue(view.scrubber.isClosed)
            menu.choose(View.Action.ANSWER)
            view.tap(0)
            view.scrubber.play()
            assertNull(owner.save(view))
            for (copy in copies) {
                assertNull(owner.replace(old, copy))
                assertNull(owner.replaceMuted(copy) { 0L })
            }
        }
        assertSame(failure, assertFailsWith<IllegalStateException> { owner.save(view) })
        assertEquals(if (loseSilence) listOf(lost) else emptyList(), failure.suppressed.toList())
        val stops = listOf("sample", "pause", "confirm")
        assertEquals(if (loseSilence) stops else stops + "release", events)
        assertSame(hit, current)
        audio.withdraw()
        stale()
        assertEquals(before, reads)
        assertFalse(question.answered)
        assertTrue(sent.isEmpty())
        assertEquals(listOf(5000L), clip.seeks)
        assertEquals(listOf(5000L to 8000L), clip.intervals)
        assertEquals(if (loseSilence) 0 else 1, clip.releases)
        assertEquals(1000L, original.hit(5).writtenLengthMs)
        val next = Clip(twin.voiced.voicePath)
        if (loseSilence) {
            assertFailsWith<IllegalStateException> { audio.select(twin.voiced, next) }
            return
        }
        val samePath = Clip(owner.track.voicePath)
        val sameGrant = audio.select(owner.track, samePath)
        for (copy in copies) assertNull(owner.replace(sameGrant, copy))
        assertTrue(sameGrant.availableFor(owner.track))
        current = other
        val grant = audio.select(twin.voiced, next)
        assertEquals(1, samePath.releases)
        val fresh = assertNotNull(audio.searchResult("take", other, twin.written, twin.voiced,
            { current }, { null }, sent::add))
        for (copy in copies) {
            assertNull(owner.replace(grant, copy))
            assertNull(fresh.replace(old, copy))
            assertNull(fresh.replace(grant, copy))
        }
        assertTrue(grant.availableFor(twin.voiced))
        val replacement = assertNotNull(fresh.replace(grant))
        assertEquals(0L, replacement.scrubber.positionMs)
        assertEquals(listOf(0L), next.seeks)
        assertNull(replacement.selected)
        audio.withdraw()
        assertEquals(1, next.releases)
    }
}
