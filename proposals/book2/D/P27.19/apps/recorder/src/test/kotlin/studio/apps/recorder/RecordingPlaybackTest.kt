package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Entry
import studio.apps.recorder.play.RecordingView.MessageTarget
import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Selection
import studio.apps.recorder.play.RecordingPlayback.Track

class RecordingPlaybackTest {
    private val lines = listOf(Caption(200, "A"), Caption(5000, "B"), Caption(7000, "C"))
    private val events = mutableListOf<String>()
    private val clip = Clip()
    private inner class Clip(override val voicePath: RecordingPlayback.VoicePath? = null) :
        RecordingPlayback.VoiceClip {
        override var positionMs = 0L
        override fun play(fromMs: Long, untilMs: Long) {
            events += "play $fromMs..<$untilMs"
            positionMs = fromMs
        }
        override fun pause() { events += "pause" }
        override fun seek(toMs: Long) {
            events += "seek $toMs"
            positionMs = toMs
        }
        override fun confirmSilence() = true
        override fun release() { events += "release" }
        override fun fadeOut(durationMs: Long) { events += "fade $durationMs" }
    }
    private val track = Track(lines, 8000)
    private val audio = Selection().apply { focus(true) }
    private val finished by lazy { RecordingPlayback(track, audio.select(track, clip)) }
    private fun live(soundOn: Boolean = true) = RecordingPlayback(track, audio.select(track, clip), soundOn) {
        events += "reveal ${it.text}"
    }

    @Test fun equalLabelsAndMissingPathCannotDisplaceThePlayingTake() {
        val selected = RecordingPlayback.VoicePath("room", "full", "voice")
        val restored = RecordingPlayback.VoicePath("room", "full", "voice")
        val bound = Track(lines, 8000, selected)
        val other = Clip(restored)
        finished.play()
        assertFailsWith<IllegalArgumentException> { audio.select(bound, other) }
        assertFailsWith<IllegalArgumentException> { audio.select(track, other) }
        val plain = Clip()
        assertFailsWith<IllegalArgumentException> { audio.select(bound, plain) }
        assertTrue(finished.playing)
        assertEquals(listOf("play 0..<8000"), events)
        audio.withdraw()
        assertEquals(listOf("play 0..<8000", "pause", "release"), events)
    }

    @Test fun playerClockAndExactMarkDriveCaption() {
        finished.play()
        finished.advanceBy(6000)
        assertNull(finished.highlighted)
        clip.positionMs = 4999
        finished.advanceBy(0)
        assertEquals(lines[0], finished.highlighted)
        clip.positionMs = 5200
        finished.advanceBy(0)
        assertEquals(5200L, finished.positionMs)
        assertEquals(lines[1], finished.highlighted)
        finished.seekLine(2)
        assertEquals(7000L, clip.positionMs)
        finished.seek(5000)
        assertEquals(lines[1], finished.highlighted)
        assertEquals(listOf("play 0..<8000", "seek 7000", "seek 5000"), events)
    }

    @Test fun pausedSeekStartsAtMarkAndResumeRequiresBothFocusAndScreen() {
        finished.seekLine(1)
        finished.play()
        clip.positionMs = 5345
        audio.focus(false)
        finished.visible(false)
        clip.positionMs = 0
        audio.focus(true)
        finished.play()
        assertFalse(finished.playing)
        finished.visible(true)
        assertFalse(finished.playing)
        finished.play()
        clip.positionMs = 5666
        finished.visible(false)
        finished.visible(true)
        audio.focus(false)
        finished.play()
        assertFalse(finished.playing)
        audio.focus(true)
        finished.play()
        assertEquals(listOf("seek 5000", "play 5000..<8000", "pause",
            "play 5345..<8000", "pause", "play 5666..<8000"), events)
    }

    @Test fun endPausesAndReplayRestarts() {
        finished.play()
        clip.positionMs = 8000
        finished.advanceBy(1)
        assertFalse(finished.playing)
        finished.play()
        assertEquals(0L, clip.positionMs)
        finished.seek(Long.MAX_VALUE)
        assertFalse(finished.playing)
        assertEquals(8000L, finished.positionMs)
    }

    @Test fun liveHurryCutsBeforeOneRevealAndStaleCompletionCannotRevealNext() {
        val recording = live()
        recording.beginLine(0)
        recording.hurry()
        recording.hurry()
        recording.beginLine(1)
        recording.finishLine(0)
        clip.positionMs = 7000
        recording.advanceBy(1)
        assertFalse(recording.playing)
        recording.finishLine(1)
        recording.beginLine(2)
        assertEquals(listOf("play 200..<5000", "fade 40", "reveal A",
            "play 5000..<7000", "reveal B", "play 7000..<8000"), events)
    }

    @Test fun liveResumeRetainsBoundAndHurryWhilePausedNeverRestarts() {
        val recording = live()
        recording.beginLine(0)
        clip.positionMs = 888
        audio.focus(false)
        audio.focus(true)
        recording.play()
        recording.visible(false)
        recording.hurry()
        recording.visible(true)
        recording.play()
        assertEquals(listOf("play 200..<5000", "pause", "play 888..<5000", "pause", "reveal A"), events)
    }

    @Test fun mutedClockAndDirectorNeverTouchAudio() {
        val silent = RecordingPlayback(track, Selection().apply { focus(true) }.select(track, clip), false)
        silent.play()
        silent.advanceBy(5200)
        assertEquals(lines[1], silent.highlighted)
        silent.seekLine(2)
        silent.advanceBy(Long.MAX_VALUE)
        assertFalse(silent.playing)
        val recording = live(false)
        recording.beginLine(0)
        recording.hurry()
        assertEquals(listOf("reveal A"), events)
    }

    @Test fun mutedViewSettlesSeekAndHideBetweenFramesWithoutCountingHiddenTime() {
        val rows = lines.map {
            Entry(RecordingRow(it.markMs, ContactId("a"), it.text, false), MessageTarget(ThreadId("r"), it.text))
        }
        var now = 100L
        val player = RecordingPlayback(Track.finished(rows, 8000), clockMs = { now })
        val view = RecordingView(rows, 8000, { null }, { error("unexpected request") }, player)
        assertFalse(view.scrubber.hasSound)
        view.scrubber.play()
        now += 400
        view.tap(1)
        now += 200
        view.scrubber.frame()
        assertEquals(5200L, player.positionMs)
        assertEquals(rows[1], view.highlighted)
        now += 50
        player.visible(false)
        now += 90_000
        player.play()
        player.frame()
        player.visible(true)
        assertFalse(player.playing)
        assertEquals(5250L, player.positionMs)
        player.play()
        now += 1750
        player.frame()
        assertEquals(rows[2], view.highlighted)
        view.close()
        now += 100
        player.frame()
        assertEquals(7000L, player.positionMs)
    }

    @Test fun mutedClockRejectsMixedDeltasAndIgnoresClockRollback() {
        var now = 20L
        val player = RecordingPlayback(track, clockMs = { now })
        player.play()
        now = 40
        player.frame()
        assertFailsWith<IllegalStateException> { player.advanceBy(5) }
        now = 30
        player.frame()
        now = 45
        player.frame()
        player.frame()
        assertEquals(25L, player.positionMs)
        now = Long.MAX_VALUE
        player.seekLine(0)
        assertFalse(player.playing)
        assertEquals(200L, player.positionMs)
    }

    @Test fun mutedLateFrameAndPauseStopAtTheNextMarkWithoutRevealingIt() {
        var now = 100L
        val live = RecordingPlayback(track, clockMs = { now }) { events += it.text }
        live.beginLine(0)
        val stale = live.hurryAction()
        now += 12_000
        live.frame()
        live.play()
        assertFalse(live.playing)
        assertEquals(5000L, live.positionMs)
        assertNull(live.highlighted)
        assertEquals(emptyList<String>(), events)
        live.finishLine(0)
        live.beginLine(1)
        stale()
        now += 4000
        live.visible(false)
        assertEquals(7000L, live.positionMs)
        assertEquals(listOf("A"), events)
        live.finishLine(1)
        live.visible(true)
        live.beginLine(2)
        now += 150
        live.hurry()
        live.finishLine(2)
        assertEquals(7150L, live.positionMs)
        assertEquals(listOf("A", "B", "C"), events)
    }

    @Test fun mutedLiveTiedMarksNeedTheirOwnDirectorCompletion() {
        var now = 0L
        val short = Track(listOf(Caption(0, "A"), Caption(0, "B")), 100)
        val live = RecordingPlayback(short, clockMs = { now }) { events += it.text }
        live.beginLine(0)
        now += 200
        live.frame()
        assertFalse(live.playing)
        assertEquals(0L, live.positionMs)
        live.finishLine(0)
        live.beginLine(1)
        now += 50
        live.frame()
        assertEquals(50L, live.positionMs)
        live.close()
        live.finishLine(1)
        assertEquals(listOf("A"), events)
    }

    @Test fun malformedOrUnwrittenSoundCannotStart() {
        for (captions in listOf(emptyList(), lines.reversed(), lines + lines.last(),
            lines + Caption(8000, "D"), lines + Caption(7200, " "))) {
            val invalid = Track(captions, 8000)
            assertFailsWith<IllegalArgumentException> { RecordingPlayback(invalid, Selection().apply { focus(true) }.select(invalid, clip)) }
        }
        assertFailsWith<IllegalArgumentException> { live().beginLine(1) }
        assertEquals(emptyList(), events)
    }

    @Test fun finishedViewAndClipShareOneCursorAcrossArrivalAndSeek() {
        val rows = lines.mapIndexed { index, line ->
            Entry(RecordingRow(line.markMs, ContactId("a"), line.text, false),
                MessageTarget(ThreadId("t"), "row-$index"))
        }.toMutableList()
        rows.add(1, Entry(RecordingRow.notification(1000), null))
        val bound = Track.finished(rows, 8000)
        val player = RecordingPlayback(bound, audio.select(bound, clip))
        val view = RecordingView(rows, 8000, { null }, { error("unexpected action") }, player)
        assertNull(view.audioNote)
        view.scrubber.play()
        clip.positionMs = 5200
        view.scrubber.advanceBy(1)
        assertEquals(rows[2], view.highlighted)
        view.tap(1)
        view.tap(3)
        assertEquals(7000L, clip.positionMs)
        view.close()
        view.close()
        view.scrubber.seek(0)
        assertEquals(listOf("play 0..<8000", "seek 7000", "pause", "release"), events)
    }

    @Test fun oldCopiesCannotReclaimOrReleaseAfterDisposal() {
        val authority = Selection().apply { focus(true) }.select(track, clip)
        val snapshots = List(2) { lines.toList() }
        val owner = RecordingPlayback(track, authority) { error("stale reveal") }
        owner.beginLine(0)
        val queued = owner.hurryAction()
        owner.close()
        queued()
        for (copy in snapshots) {
            assertFailsWith<IllegalStateException> { RecordingPlayback(Track(copy, 8000), authority) }
            owner.close()
            owner.finishLine(0)
            owner.play()
        }
        assertEquals(listOf("play 200..<5000", "pause", "release"), events)
    }

    @Test fun muteDoesNotClaimTheVoiceOrPauseOnAudioFocusLoss() {
        val authority = audio.select(track, clip)
        val silent = RecordingPlayback(track, authority, false)
        silent.play()
        audio.focus(false)
        silent.advanceBy(5200)
        assertEquals(lines[1], silent.highlighted)
        silent.close()
        assertEquals(emptyList(), events)
        RecordingPlayback(track, authority).close()
        assertEquals(listOf("release"), events)
    }

    @Test fun mutedPlaybackAcceptsTheSameCoincidentAndEmptyTicksAsTheSilentCursor() {
        val authority = Selection().apply { focus(true) }.select(track, clip)
        val coincident = listOf(Caption(50, "X"), Caption(50, "Y"))
        val muted = RecordingPlayback(Track(coincident, 50), authority, soundOn = false)
        muted.play()
        muted.advanceBy(50)
        assertEquals(coincident.last(), muted.highlighted)
        assertFalse(muted.playing)
        muted.close()
        val empty = RecordingPlayback(Track(emptyList(), 0), authority, soundOn = false)
        empty.play()
        assertFalse(empty.playing)
        empty.close()
        assertEquals(emptyList(), events)
        assertFailsWith<IllegalArgumentException> { RecordingPlayback(Track(coincident, 50), authority) }
        RecordingPlayback(track, authority).close()
        assertEquals(listOf("release"), events)
    }

    @Test fun matchingRowsDoNotGrantAccessToAnotherRecordingOrSurviveWithdrawal() {
        val host = Selection().apply { focus(true) }
        val grant = host.select(track, clip)
        val copies = List(2) { Track(lines.toList(), 8000) }
        for (copy in copies) assertFailsWith<IllegalStateException> { RecordingPlayback(copy, grant) }
        val owner = RecordingPlayback(track, grant)
        owner.play()
        host.withdraw()
        host.withdraw()
        repeat(2) { assertFailsWith<IllegalStateException> { RecordingPlayback(track, grant) } }
        owner.play()
        owner.seek(50)
        owner.close()
        assertEquals(listOf("play 0..<8000", "pause", "release"), events)
    }

    @Test fun supersededUnusedGrantCannotClaimEvenTheSameTrack() {
        val host = Selection().apply { focus(true) }
        val first = host.select(track, clip)
        val other = object : RecordingPlayback.VoiceClip by clip {
            override fun release() { events += "other release" }
        }
        val next = host.select(track, other)
        repeat(2) { assertFailsWith<IllegalStateException> { RecordingPlayback(track, first) } }
        val current = RecordingPlayback(track, next)
        current.close()
        host.withdraw()
        assertEquals(listOf("release", "other release"), events)
    }

    @Test fun replacingInsidePositionReadRetiresQueuedHurryAndSeekBeforeUse() {
        for (live in listOf(false, true)) {
            events.clear()
            val host = Selection().apply { focus(true) }
            lateinit var queued: () -> Unit
            val other = object : RecordingPlayback.VoiceClip by clip {
                override fun release() { events += "other release" }
            }
            val old = object : RecordingPlayback.VoiceClip by clip {
                override val positionMs: Long
                    get() {
                        host.select(track, other)
                        queued()
                        return 500L
                    }
            }
            val grant = host.select(track, old)
            val player = if (live) RecordingPlayback(track, grant) { error("stale reveal") }
                else RecordingPlayback(track, grant)
            if (live) player.beginLine(0) else player.play()
            queued = player.hurryAction()
            if (live) player.hurry() else player.seek(8000)
            queued()
            player.close()
            host.withdraw()
            assertFalse(player.playing)
            val start = if (live) "play 200..<5000" else "play 0..<8000"
            assertEquals(listOf(start, "pause", "release", "other release"), events)
        }
    }

    @Test fun withdrawalDuringReleaseCannotResurrectThePendingReplacement() {
        val host = Selection().apply { focus(true) }
        val old = object : RecordingPlayback.VoiceClip by clip {
            override fun release() {
                events += "old release"
                host.withdraw()
            }
        }
        val player = RecordingPlayback(track, host.select(track, old))
        val revoked = host.select(track, clip)
        assertFailsWith<IllegalStateException> { RecordingPlayback(track, revoked) }
        host.withdraw()
        player.close()
        assertEquals(listOf("old release", "release"), events)
    }

    @Test fun selectingTheSameHandleTwiceCannotDisposeOrReviveItEvenDuringRelease() {
        val host = Selection().apply { focus(true) }
        val otherTrack = Track(lines, 8000)
        val handle = object : RecordingPlayback.VoiceClip by clip {
            override fun release() {
                events += "old release"
                assertFailsWith<IllegalStateException> { host.select(otherTrack, this) }
            }
        }
        val first = host.select(track, handle)
        assertFailsWith<IllegalStateException> { host.select(track, handle) }
        val owner = RecordingPlayback(track, first)
        assertFailsWith<IllegalStateException> { host.select(otherTrack, handle) }
        owner.play()
        val next = host.select(otherTrack, clip)
        assertFailsWith<IllegalStateException> { host.select(track, handle) }
        RecordingPlayback(otherTrack, next).close()
        host.withdraw()
        assertFailsWith<IllegalStateException> { host.select(track, clip) }
        assertEquals(listOf("play 0..<8000", "pause", "old release", "release"), events)
    }

    @Test fun onlyTheOriginalRowsCanAttachOnceAndRevocationClosesMenus() {
        val rows = lines.mapIndexed { index, line ->
            Entry(RecordingRow(line.markMs, ContactId("a"), line.text, false),
                MessageTarget(ThreadId("t"), "row-$index"))
        }
        val bound = Track.finished(rows, 8000)
        val player = RecordingPlayback(bound, audio.select(bound, clip))
        fun open(entries: List<Entry>) = RecordingView(entries, 8000, { null }, { error("stale action") }, player)
        repeat(2) {
            val stale = rows.map { Entry(it.row, it.target) }
            assertFailsWith<IllegalArgumentException> { open(stale) }
        }
        val other = Entry(rows[0].row, MessageTarget(ThreadId("other"), "row-0"))
        assertFailsWith<IllegalArgumentException> { open(listOf(other) + rows.drop(1)) }
        val view = open(rows)
        assertFailsWith<IllegalStateException> { open(rows) }
        val menu = checkNotNull(view.longPress(1))
        player.play()
        audio.withdraw()
        menu.choose(RecordingView.Action.SAVE)
        assertNull(view.longPress(0))
        view.close()
        assertEquals(listOf("play 0..<8000", "pause", "release"), events)
    }

    @Test fun missingOrLostFocusSurvivesReplacementUntilExplicitResume() {
        val host = Selection()
        val old = RecordingPlayback(track, host.select(track, clip))
        old.play()
        assertFalse(old.playing)
        host.focus(true)
        old.play()
        host.focus(false)
        val other = object : RecordingPlayback.VoiceClip by clip {
            override fun release() { events += "other release" }
        }
        val next = RecordingPlayback(track, host.select(track, other))
        next.play()
        host.focus(true)
        assertFalse(next.playing)
        next.play()
        old.close()
        host.withdraw()
        assertEquals(listOf("play 0..<8000", "pause", "release", "play 0..<8000", "pause", "other release"), events)
    }

    @Test fun ambiguousReleaseDiscardsPendingHandleAndBlocksReuseWithoutRetry() {
        val host = Selection().apply { focus(true) }
        val old = object : RecordingPlayback.VoiceClip by clip {
            override fun release() {
                events += "uncertain"
                error("unknown release")
            }
        }
        val player = RecordingPlayback(track, host.select(track, old))
        player.play()
        assertFailsWith<IllegalStateException> { host.select(track, clip) }
        val fresh = object : RecordingPlayback.VoiceClip by clip {}
        assertFailsWith<IllegalStateException> { host.select(track, fresh) }
        player.close()
        host.withdraw()
        assertEquals(listOf("play 0..<8000", "pause", "uncertain", "release"), events)
    }

    @Test fun repeatedFocusLossWhileSamplingPausesOnceAtTheLastValidPosition() {
        var reads = 0
        val losing = object : RecordingPlayback.VoiceClip by clip {
            override val positionMs: Long
                get() {
                    val sample = ++reads
                    check(sample <= 2)
                    audio.focus(false)
                    return sample.toLong()
                }
        }
        val player = RecordingPlayback(track, audio.select(track, losing))
        player.play()
        player.advanceBy(1)
        assertEquals(2L, player.positionMs)
        assertFalse(player.playing)
        player.close()
        assertEquals(listOf("play 0..<8000", "pause", "release"), events)
    }

    @Test fun aRetiredPlayerCannotClaimOrReleaseAnUnusedSuccessor() {
        val previous = finished
        previous.close()
        val fresh = object : RecordingPlayback.VoiceClip by clip {
            override fun release() { events += "fresh release" }
        }
        val grant = audio.select(track, fresh)
        assertFailsWith<IllegalStateException> { grant.claim(track, previous) }
        val current = RecordingPlayback(track, grant)
        current.play()
        previous.close()
        audio.withdraw()
        assertEquals(listOf("release", "play 0..<8000", "pause", "fresh release"), events)
    }

    @Test fun releaseNeedsSilenceEvenAtEndAfterFadeOrWithoutPlay() {
        for (state in listOf("unused", "playing", "end", "fading")) {
            events.clear()
            val handle = object : RecordingPlayback.VoiceClip by clip {
                override fun confirmSilence(): Boolean {
                    events += "confirmed"
                    return true
                }
            }
            val grant = audio.select(track, handle)
            val prefix = when (state) {
                "unused" -> emptyList()
                "playing" -> {
                    RecordingPlayback(track, grant).play()
                    listOf("play 0..<8000", "pause")
                }
                "end" -> {
                    val player = RecordingPlayback(track, grant)
                    player.play()
                    clip.positionMs = 8000
                    player.frame()
                    listOf("play 0..<8000")
                }
                else -> {
                    val player = RecordingPlayback(track, grant) { events += it.text }
                    player.beginLine(0)
                    player.hurry()
                    listOf("play 200..<5000", "fade 40", "A")
                }
            }
            audio.withdraw()
            audio.withdraw()
            assertEquals(prefix + listOf("confirmed", "release"), events)
        }
    }

    @Test fun failedPauseOrUnconfirmedStopBlocksReleaseAndReplacementWithoutRetry() {
        for (failure in listOf("pause", "unknown", "exception")) {
            events.clear()
            val host = Selection().apply { focus(true) }
            val old = object : RecordingPlayback.VoiceClip by clip {
                override fun pause() {
                    events += "pause"
                    check(failure != "pause")
                }
                override fun confirmSilence(): Boolean {
                    events += "confirm"
                    check(failure != "exception")
                    return false
                }
                override fun release() { events += "unsafe release" }
            }
            val grant = host.select(track, old)
            val player = RecordingPlayback(track, grant)
            player.play()
            assertFailsWith<IllegalStateException> { host.select(track, clip) }
            repeat(2) {
                player.close()
                host.withdraw()
                assertFailsWith<IllegalStateException> { RecordingPlayback(track, grant) }
                val fresh = object : RecordingPlayback.VoiceClip by clip {}
                assertFailsWith<IllegalStateException> { host.select(track, fresh) }
            }
            // Only the distinct unused replacement confirmed silence and released.
            val prefix = listOf("play 0..<8000", "pause")
            val confirmed = if (failure == "pause") emptyList() else listOf("confirm")
            assertEquals(prefix + confirmed + "release", events)
        }
    }

    @Test fun confirmationCannotReenterSelectionOrReviveAWithdrawnReplacement() {
        val next = object : RecordingPlayback.VoiceClip by clip {}
        val old = object : RecordingPlayback.VoiceClip by clip {
            override fun confirmSilence(): Boolean {
                events += "confirm"
                assertFailsWith<IllegalStateException> { audio.select(track, next) }
                audio.withdraw()
                return true
            }
            override fun release() { events += "old release" }
        }
        val player = RecordingPlayback(track, audio.select(track, old))
        val revoked = audio.select(track, clip)
        assertFailsWith<IllegalStateException> { RecordingPlayback(track, revoked) }
        player.close()
        RecordingPlayback(track, audio.select(track, next)).close()
        assertEquals(listOf("confirm", "release", "old release", "release"), events)
    }

    @Test fun seekDuringFrameCannotBeUndoneByTheOlderVoicePosition() {
        lateinit var player: RecordingPlayback
        val voice = object : RecordingPlayback.VoiceClip by clip {
            override val positionMs: Long
                get() {
                    player.seekLine(1)
                    return 8000L
                }
        }
        player = RecordingPlayback(track, audio.select(track, voice))
        player.play()
        player.frame()
        assertEquals(5000L, player.positionMs)
        assertEquals(lines[1], player.highlighted)
        assertEquals(true, player.playing)
        player.close()
    }

    @Test fun completingDuringFrameCannotRewindTheNextSpokenLine() {
        lateinit var player: RecordingPlayback
        var nested = false
        val voice = object : RecordingPlayback.VoiceClip by clip {
            override val positionMs: Long
                get() {
                    if (nested) return clip.positionMs
                    nested = true
                    player.finishLine(0)
                    return 5000L
                }
        }
        player = RecordingPlayback(track, audio.select(track, voice)) {
            events += it.text
            player.beginLine(1)
            clip.positionMs = 5200
            player.frame()
        }
        player.beginLine(0)
        player.frame()
        assertEquals(5200L, player.positionMs)
        assertEquals(listOf("play 200..<5000", "pause", "A", "play 5000..<7000"), events)
        player.close()
    }

    @Test fun focusLostAndRegainedDuringQueuedFadeRequiresAnExplicitResumeAndNewPress() {
        var interrupted = true
        val voice = object : RecordingPlayback.VoiceClip by clip {
            override fun fadeOut(durationMs: Long) {
                clip.fadeOut(durationMs)
                if (interrupted) {
                    interrupted = false
                    audio.focus(false)
                    audio.focus(true)
                }
            }
        }
        val player = RecordingPlayback(track, audio.select(track, voice)) { events += "reveal ${it.text}" }
        player.beginLine(0)
        clip.positionMs = 400
        val stale = player.hurryAction()
        stale()
        stale()
        assertFalse(player.playing)
        assertEquals(400L, player.positionMs)
        assertEquals(listOf("play 200..<5000", "fade 40"), events)
        player.play()
        stale()
        assertTrue(player.playing)
        val fresh = player.hurryAction()
        fresh()
        fresh()
        player.finishLine(0)
        audio.withdraw()
        assertEquals(listOf("play 400..<5000", "fade 40", "reveal A", "release"), events.drop(2))
    }

    @Test fun queuedHurryExpiresAcrossFocusAndScreenLossOnTheSameLine() {
        val player = live()
        player.beginLine(0)
        val beforeLoss = player.hurryAction()
        clip.positionMs = 400
        audio.focus(false)
        val away = player.hurryAction()
        beforeLoss()
        audio.focus(true)
        player.play()
        beforeLoss()
        away()
        val beforeHide = player.hurryAction()
        player.visible(false)
        val hidden = player.hurryAction()
        player.visible(true)
        player.play()
        beforeHide()
        hidden()
        assertEquals(400L, player.positionMs)
        assertEquals(listOf("play 200..<5000", "pause", "play 400..<5000", "pause", "play 400..<5000"), events)
        val fresh = player.hurryAction()
        fresh()
        fresh()
        player.close()
        audio.withdraw()
        assertEquals(listOf("fade 40", "reveal A", "release"), events.drop(5))
    }

    private val rows = lines.mapIndexed { i, line ->
        Entry(RecordingRow(line.markMs, ContactId("a"), line.text, false), MessageTarget(ThreadId("t"), "row-$i"))
    }
    private val take = Track.finished(rows, 8000)

    @Test fun replacementSamplesTheClipAndRequiresAFreshFocusedGrantForTheExactTake() {
        val question = RecordingView.Question("q")
        val requests = mutableListOf<RecordingView.Request>()
        val screens = audio.Finished("take", take, { question }, requests::add)
        val original = object : RecordingPlayback.VoiceClip by clip {
            override fun confirmSilence(): Boolean {
                events += "silent"
                return true
            }
        }
        val start = audio.select(take, original)
        val first = assertNotNull(screens.replace(start))
        first.scrubber.play()
        clip.positionMs = 5200
        assertNull(screens.replace(start))
        val menu = assertNotNull(first.longPress(0))
        val saved = assertNotNull(screens.save(first))
        assertEquals(5200L, saved.positionMs)
        assertEquals(listOf("seek 0", "play 0..<8000", "pause", "silent", "release"), events)
        assertFailsWith<IllegalStateException> { audio.select(take, original) }
        val copies = List(2) { saved.copy() }
        val foreign = Selection()
        assertNull(screens.replace(foreign.select(take, clip), saved))
        foreign.withdraw()
        val wrong = audio.select(Track.finished(rows, 8000), object : RecordingPlayback.VoiceClip by clip {})
        assertNull(screens.replace(wrong, saved))
        audio.focus(false)
        val next = audio.select(take, object : RecordingPlayback.VoiceClip by clip {})
        events.clear()
        for (copy in copies) {
            assertNull(screens.replace(start, copy))
            assertNull(screens.replace(next, copy.copy(positionMs = 200)))
            assertNull(screens.replace(next, copy.copy(occurrence = "other")))
        }
        assertTrue(events.isEmpty())
        val restored = assertNotNull(screens.replace(next, saved))
        assertNull(restored.audioNote)
        assertEquals(rows[1], restored.highlighted)
        assertFalse(restored.scrubber.playing)
        restored.scrubber.play()
        audio.focus(true)
        assertEquals(listOf("seek 5200"), events)
        restored.scrubber.play()
        restored.tap(2)
        menu.choose(RecordingView.Action.ANSWER)
        assertNotNull(restored.longPress(2)).choose(RecordingView.Action.ANSWER)
        val recent = assertNotNull(screens.save(restored))
        assertEquals(rows[2].target, recent.selected)
        assertEquals(listOf("seek 5200", "play 5200..<8000", "seek 7000", "pause", "release"), events)
        val last = audio.select(take, object : RecordingPlayback.VoiceClip by clip {})
        copies.forEach { assertNull(screens.replace(last, it)) }
        val final = assertNotNull(screens.replace(last, recent))
        assertEquals(rows[2], final.selected)
        assertEquals(listOf(RecordingView.Action.SAVE), assertNotNull(final.longPress(2)).actions)
        assertEquals(1, requests.size)
        screens.withdraw()
        audio.withdraw()
        assertEquals(listOf("seek 7000", "release"), events.takeLast(2))
    }

    @Test fun unconfirmedStopBlocksBothCopiesAndAnyFurtherVoiceGrant() {
        val screens = audio.Finished("take", take, { null }, {})
        val unsafe = object : RecordingPlayback.VoiceClip by clip {
            override fun confirmSilence() = false
        }
        val grant = audio.select(take, unsafe)
        val view = assertNotNull(screens.replace(grant))
        view.scrubber.play()
        assertFailsWith<IllegalStateException> { screens.save(view) }
        repeat(2) {
            assertNull(screens.replace(grant))
            assertFailsWith<IllegalStateException> { audio.select(take, clip) }
            view.close()
            screens.withdraw()
            audio.withdraw()
        }
        assertEquals(listOf("seek 0", "play 0..<8000", "pause"), events)
    }

    @Test fun interruptedRestoreCannotPublishTheScreenOrReleaseItsSuccessor() {
        for (fail in listOf(false, true)) {
            events.clear()
            val screens = audio.Finished("take", take, { null }, {})
            val handle = object : RecordingPlayback.VoiceClip by clip {
                override fun seek(toMs: Long) {
                    if (fail) error("seek failed")
                    audio.select(take, object : RecordingPlayback.VoiceClip by clip {
                        override fun release() { events += "next release" }
                    })
                }
            }
            val grant = audio.select(take, handle)
            if (fail) assertFailsWith<IllegalStateException> { screens.replace(grant) }
            else assertNull(screens.replace(grant))
            screens.withdraw()
            assertEquals(listOf("release"), events)
            audio.withdraw()
            if (!fail) assertEquals(listOf("release", "next release"), events)
        }
    }
}
