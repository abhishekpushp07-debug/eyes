package studio.apps.chat.composer

import androidx.compose.runtime.staticCompositionLocalOf
import studio.kernel.Lexicon
import studio.script.model.Cast

/** Only copy and contact names cross into the timeline. The session stays with its host. */
internal class SpeakerWords(
    val cast: Cast,
    val lexicon: Lexicon,
)

internal val LocalSpeakerWords = staticCompositionLocalOf<SpeakerWords?> { null }
