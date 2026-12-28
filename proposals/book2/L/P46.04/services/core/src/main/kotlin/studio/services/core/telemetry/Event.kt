package studio.services.core.telemetry

import studio.script.model.Skill

sealed interface Event {
    val title: TitleId
    val episode: Int
}

enum class Comfort { Captions, HighContrast, ReducedMotion }

data class EpisodeBegan(override val title: TitleId, override val episode: Int) : Event {
    init { require(episode in 1..255) }
}

data class EpisodeEnded(
    override val title: TitleId,
    override val episode: Int,
    val lengthBucket: Int
) : Event {
    init { require(episode in 1..255 && lengthBucket in 0..7) }
}

data class QuestionAnswered(
    override val title: TitleId,
    override val episode: Int,
    val ordinal: Int,
    val skill: Skill,
    val missBucket: Int,
    val hintSteps: Int,
    val usedOptions: Boolean,
    val timeBucket: Int
) : Event {
    init {
        require(episode in 1..255 && ordinal in 1..4095)
        require(missBucket in 0..3 && hintSteps in 0..15 && timeBucket in 0..7)
    }
}

data class DecisionMade(
    override val title: TitleId,
    override val episode: Int,
    val ordinal: Int,
    val option: Int
) : Event {
    init { require(episode in 1..255 && ordinal in 1..4095 && option in 0..255) }
}

data class ComfortOn(
    override val title: TitleId,
    override val episode: Int,
    val setting: Comfort
) : Event {
    init { require(episode in 1..255) }
}
