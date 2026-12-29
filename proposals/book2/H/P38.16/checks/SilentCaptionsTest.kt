package studio.ui.phone.speech

import org.junit.Test
import studio.media.audio.SilentPlay
import studio.ui.phone.speech.SoundCaptions.Setting
import studio.ui.phone.speech.SoundCaptions.Surface

/** Isolated UI-side check with the P38.08 draft. */
class SilentCaptionsTest {
    @Test fun bothSilentModesOverrideCaptionOffAndKeepTheWritersDecision() {
        val captions = SoundCaptions { false }
        fun start(id: Long, mode: SilentPlay, heard: String) =
            captions.start(id, Surface.RECORDING, heard, mode.captionVolume, Setting.OFF)

        val zero = SilentPlay(0, true)
        val off = SilentPlay(8, false)
        check(start(1, zero, "sound-a")?.text == "[sound-a]")
        check(start(1, zero, "sound-a") == null)
        check(start(2, off, "sound-b")?.text == "[sound-b]")
        check(start(3, off, "atmosphere") == null)
        check(start(4, SilentPlay(8, true), "sound-c") == null)
    }
}
