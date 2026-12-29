package studio.script.model

// Only the proposed speech field of the absent title pacing model.
data class PacingProfile(val speech: SpeechProfile = SpeechProfile()) {
    fun speechFor(contactSpeech: SpeechProfile?) = contactSpeech ?: speech
}
