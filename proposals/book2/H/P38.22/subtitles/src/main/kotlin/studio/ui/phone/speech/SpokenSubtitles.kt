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
    ): Boolean {
        val captured = marks.copy(startsMs = marks.startsMs.toList())
        // Only the host dispatches voice. Muted and refused rows use the supplied pause-aware profile.
        val duration = spoken.durationMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val profile = checkNotNull(SilentPlay(0, false).line(duration) { false })
        val silent = object : FloatState {
            override val floatValue: Float
                get() {
                    val elapsed = spoken.elapsedMs()
                    // Preserve the ratio when a Long row outgrows the media profile's Int range.
                    val time = if (spoken.durationMs <= Int.MAX_VALUE) elapsed
                        else (elapsed.toDouble() / spoken.durationMs * duration).toLong()
                    return profile.fraction(time)
                }
        }
        var playback: SpokenResult? = SpokenResult.Shown
        val bound = tables.bind(captured, index, durationMs, spoken, key, language) {
            if (!host.isCurrent(occurrence)) null else when (playback) {
                null -> player.fraction
                SpokenResult.Shown -> if (spoken.durationMs == 0L) null else silent
                SpokenResult.Cut, SpokenResult.Played -> null
            }
        }
        val subtitle = bound ?: SubtitleLines.Line(spoken)
        val line = SpokenA11y.Line(occurrence, speakerPrefix + subtitle.caption.text, bound != null, sounds)
        val output = SpokenOutput(
            show = { display ->
                when (display.part) {
                    SpokenA11y.Part.SOUND -> showSound(display.text)
                    SpokenA11y.Part.LINE -> showCaption(subtitle)
                }
            },
            readPolitely = reader::read,
            speak = player.voiceFor(occurrence, captured, index, owner, ui) { playback = it },
        )
        host.present(line, output)
        return bound != null
    }
}
