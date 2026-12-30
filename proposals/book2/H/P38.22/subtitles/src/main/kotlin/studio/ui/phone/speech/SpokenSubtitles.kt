package studio.ui.phone.speech

import kotlin.coroutines.CoroutineContext
import studio.media.audio.FloatState
import studio.media.audio.SilentPlay
import studio.media.audio.SpokenLinePlayer
import studio.media.audio.SpokenResult
import studio.media.call.VoiceOwner
import studio.script.model.ir.SpokenMarks

/** One UI surface on the shared host. Only bind the authorized current row. */
internal class SpokenSubtitles(
    private val host: SpokenA11yHost,
    private val player: SpokenLinePlayer,
    private val tables: SubtitleLines,
    private val ui: CoroutineContext,
    private val reader: PoliteReader,
    private val showSound: (String) -> Unit,
    private val showCaption: (SubtitleLines.Line) -> Unit,
) {
    /** False reports an invalid binding. The source caption still goes through the host without audio. */
    fun present(
        occurrence: Long,
        marks: SpokenMarks,
        index: Int,
        durationMs: Int,
        owner: VoiceOwner,
        spoken: SpeakingState,
        key: String,
        language: String,
        speakerPrefix: String = "",
        sounds: List<String> = emptyList(),
        callListening: (() -> Boolean)? = null,
    ): Boolean {
        val captured = marks.copy(startsMs = marks.startsMs.toList())
        var playback: SpokenResult? = SpokenResult.Shown
        fun playing() = playback == null && host.isCurrent(occurrence)
        val clock = object : FloatState {
            override val floatValue: Float
                get() {
                    // The position read can drain this line and start another on the same grant.
                    if (!playing()) return 1f
                    val position = player.fraction.floatValue
                    return if (playing()) position else 1f
                }
        }
        val bound = tables.bind(captured, index, durationMs, spoken, key, language) { clock }
        val subtitle = bound?.withSilentClock(spoken) {
            playback == SpokenResult.Shown && host.isCurrent(occurrence)
        } ?: SubtitleLines.Line(spoken)
        val line = SpokenA11y.Line(occurrence, speakerPrefix + subtitle.caption.text, bound != null, sounds)
        val output = SpokenOutput(
            show = { display ->
                when (display.part) {
                    SpokenA11y.Part.SOUND -> showSound(display.text)
                    SpokenA11y.Part.LINE -> showCaption(subtitle)
                }
            },
            readPolitely = reader::read,
            speak = player.voiceFor(occurrence, captured, index, owner, ui, callListening) { playback = it },
        )
        host.present(line, output)
        return bound != null
    }

    private fun SubtitleLines.Line.withSilentClock(spoken: SpeakingState, silent: () -> Boolean): SubtitleLines.Line {
        val length = spoken.durationMs
        if (!hasOriginal || length == 0L) return this
        val profile = if (length <= Int.MAX_VALUE) SilentPlay(0, false).line(length.toInt()) { false } else null
        val span = caption.durationMs
        val half = length / 2
        val limit = (Long.MAX_VALUE - half) / span
        val timed = SpeakingState(caption.contact, caption.text, caption.mine, span) {
            if (!silent()) caption.elapsedMs() else {
                val elapsed = spoken.elapsedMs()
                // Reading the profile can retire this line or start its queued recording.
                if (!silent()) return@SpeakingState caption.elapsedMs()
                val position = profile?.positionMs(elapsed)?.toLong() ?: elapsed.coerceIn(0L, length)
                if (position == length) span else {
                    // Round once. Only oversized products need wider arithmetic.
                    val rounded = if (position <= limit) (position * span + half) / length else {
                        val scaled = position.toBigInteger() * span.toBigInteger() + half.toBigInteger()
                        (scaled / length.toBigInteger()).toLong()
                    }
                    rounded.coerceAtMost(span - 1)
                }
            }
        }
        return SubtitleLines.Line(timed, display(true))
    }
}
