package studio.ui.phone.speech

import studio.media.audio.SpokenLinePlayer
import studio.media.audio.SpokenResult
import studio.media.call.VoiceOwner
import studio.script.model.ir.SpokenMarks
import studio.ui.phone.speech.SpokenA11yHost.Signal
import kotlin.coroutines.CoroutineContext

/** Bind at presentation time, before a previous surface or a sound description can delay playback. */
internal fun SpokenLinePlayer.voiceFor(
    occurrence: Long,
    marks: SpokenMarks,
    index: Int,
    owner: VoiceOwner,
    ui: CoroutineContext,
    playback: (SpokenResult?) -> Unit = {},
): (Long, (Signal) -> Unit) -> SpokenOutput.Request? {
    val captured = marks.copy(startsMs = marks.startsMs.toList())
    return voice@{ id, report ->
        if (id != occurrence) return@voice null
        var stopping = false
        val request = SpokenOutput.Request(status = {
            // The player allows a retry after a sink failure and ignores it during a fade.
            if (stopping) cut(owner)
            null // Only the suspended call can confirm the outcome and silence.
        }) { _, _ ->
            stopping = true
            cut(owner)
        }
        request.start(ui, report) {
            // Shown means the player never started. A cut or natural end retires this clock.
            playback(null)
            var result = SpokenResult.Cut
            try {
                result = speak(captured, index, owner)
            } finally {
                playback(result)
            }
            when (result) {
                SpokenResult.Shown -> Signal.NOT_STARTED
                SpokenResult.Played -> Signal.FINISHED
                SpokenResult.Cut -> Signal.CANCELLED
            }
        }
    }
}
