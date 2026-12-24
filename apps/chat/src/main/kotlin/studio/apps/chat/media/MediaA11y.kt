package studio.apps.chat.media

import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.Lexicons

internal data class RegionChoice(
    val id: String,
    val label: String,
)

internal enum class VoiceAction { PLAY, PAUSE, SEEK, TRANSCRIPT }

internal object MediaA11y {
    /** No art brief or hidden region description is accepted at this boundary. */
    fun photo(
        alt: String?,
        sender: String,
        time: String,
        words: Lexicon = Lexicons.defaults,
    ): String =
        alt?.takeUnless(String::isBlank) ?: words.text(LexKeys.MEDIA_PHOTO_ALT, "sender" to sender, "time" to time)

    fun choices(
        comparing: Boolean,
        regions: List<PictureRegion>,
    ): List<RegionChoice> {
        if (!comparing) return emptyList()
        return regions.mapNotNull { region ->
            val label = region.altLabel?.takeUnless(String::isBlank)
            if (label == null || region.id.isBlank()) null else RegionChoice(region.id, label)
        }
    }

    fun voice(
        playable: Boolean,
        playing: Boolean,
        transcript: Transcript,
    ): List<VoiceAction> =
        buildList {
            if (playable) {
                add(if (playing) VoiceAction.PAUSE else VoiceAction.PLAY)
                add(VoiceAction.SEEK)
            }
            if (transcript.available) add(VoiceAction.TRANSCRIPT)
        }
}
