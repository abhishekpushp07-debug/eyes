package studio.media

import org.junit.Test
import studio.media.audio.SilentPlay

class SilentPlayTest {
    private val zero = SilentPlay(0, true)
    private val off = SilentPlay(7, false)
    private val on = SilentPlay(7, true)

    @Test fun recordingUsesTheProfileWithoutOpeningAudio() {
        var requests = 0
        for (mode in listOf(zero, off)) {
            val recording = listOf(800, 1200).map { duration ->
                checkNotNull(mode.line(duration) {
                    requests++
                    true
                })
            }
            check(recording.sumOf { it.durationMs } == 2000)
            check(recording.first().fraction(-1L) == 0f)
            check(recording.first().fraction(400L) == 0.5f)
            check(recording.first().fraction(800L) == 1f)
            check(recording.last().fraction(300L) == 0.25f)
            check(recording.last().fraction(Long.MAX_VALUE) == 1f)
            check(mode.captionVolume == 0 && !mode.audible)
        }
        check(requests == 0)
    }

    @Test fun profileKeepsTheLastMillisecondDistinctFromCompletion() {
        val profile = checkNotNull(off.line(Int.MAX_VALUE) { error("silent") })
        val end = profile.durationMs.toLong()
        check(profile.fraction(end - 1) < 1f)
        check(profile.fraction(end) == 1f)
        check(profile.positionMs(Long.MIN_VALUE) == 0)
        check(profile.positionMs(end - 1) == Int.MAX_VALUE - 1)
        check(profile.positionMs(Long.MAX_VALUE) == Int.MAX_VALUE)
    }

    @Test fun audibleLineDefersOnlyToAcceptedPlayback() {
        var requests = 0
        check(on.captionVolume == 7 && on.audible)
        fun request(accepted: Boolean): Boolean {
            requests++
            return accepted
        }
        check(on.line(500) { request(true) } == null)
        val fallback = checkNotNull(on.line(500) { request(false) })
        check(requests == 2 && fallback.fraction(250) == 0.5f)
        check(zero.line(0) { error("silent") }?.durationMs == 1)
    }

    @Test fun arrivalSubstitutesOneAllowedHapticAtCueDispatch() {
        val events = mutableListOf<String>()
        val cue = { events += "cue" }
        val arrival = { events += "arrival" }
        zero.cue(true, cue, arrival)
        off.cue(false, cue, arrival)
        off.cue(true, cue)
        off.cue(true, cue, arrival)
        on.cue(true, cue, arrival)
        check(events == listOf("arrival", "arrival", "cue"))
    }

    @Test fun tensionAlwaysReachesTheVisualPathWithoutRescaling() {
        val visual = mutableListOf<Int>()
        val audio = mutableListOf<Int>()
        zero.tension(3, visual::add, audio::add)
        off.tension(2, visual::add, audio::add)
        on.tension(1, visual::add, audio::add)
        check(visual == listOf(3, 2, 1) && audio == listOf(1))
    }

    @Test fun transcriptHintUsesLexiconOncePerSaveAcrossReopenAndSettingChanges() {
        val seen = mutableSetOf<Int>()
        val text = "hint-token"
        check(on.noteOpened(text) { seen.add(1) } == null)
        check(zero.noteOpened(null) { seen.add(1) } == null)
        for (separator in listOf('\n', '\r', '\u0085', '\u2028', '\u2029')) {
            check(off.noteOpened("a${separator}b") { seen.add(1) } == null)
        }
        check(seen.isEmpty())
        check(zero.noteOpened(text) { seen.add(1) } == text)
        check(SilentPlay(0, true).noteOpened(text) { seen.add(1) } == null)
        check(off.noteOpened(text) { seen.add(2) } == text)
        check(off.noteOpened(text) { seen.add(1) } == null)
    }
}
