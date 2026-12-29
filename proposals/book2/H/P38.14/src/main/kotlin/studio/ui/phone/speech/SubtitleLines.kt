package studio.ui.phone.speech

import kotlin.math.roundToLong
import studio.kernel.AssetId
import studio.media.audio.FloatState
import studio.script.model.ir.SpokenMarks

/** Resolve only the current authorized line. The voice language is declared once per asset. */
internal class SubtitleLines(
    private val voiceLanguages: Map<AssetId, String>,
    private val lookup: (language: String, key: String) -> String?,
) {
    class Line(val caption: SpeakingState, private val original: SpeakingState? = null) {
        val hasOriginal: Boolean get() = original != null

        // While pressed, show the complete original. Releasing returns to the live audio position.
        fun display(showOriginal: Boolean): SpeakingState = if (showOriginal) original ?: caption else caption
    }

    /** Pass the same resolved marks and index as speak(). Null means keep the prior caption without this binding. */
    fun bind(
        marks: SpokenMarks,
        index: Int,
        assetDurationMs: Int,
        spoken: SpeakingState,
        key: String,
        playerLanguage: String,
        playing: () -> FloatState?,
    ): Line? {
        val language = voiceLanguages[marks.asset]?.takeIf { it.isNotBlank() } ?: return null
        val start = marks.startsMs.getOrNull(index) ?: return null
        val end = marks.startsMs.getOrNull(index + 1) ?: assetDurationMs
        if (start < 0 || start >= end || end > assetDurationMs) return null
        if (language == playerLanguage) return Line(spoken)
        val text = lookup(playerLanguage, key)?.takeIf { it.isNotBlank() } ?: return Line(spoken)

        // CaptionLayout already spreads the displayed words evenly, preserving spaces and reduced motion.
        val duration = (end - start).toLong()
        val caption = SpeakingState(spoken.contact, text, spoken.mine, duration) {
            val fraction = playing()?.floatValue
            if (fraction == null || !fraction.isFinite()) duration
            else (fraction.coerceIn(0f, 1f).toDouble() * duration).roundToLong()
        }
        return Line(caption, SpeakingState(spoken.contact, spoken.text, spoken.mine, 0L) { 0L })
    }
}
