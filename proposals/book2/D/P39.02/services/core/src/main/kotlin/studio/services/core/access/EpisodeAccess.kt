package studio.services.core.access

sealed interface EpisodeAccess {
    data object Ready : EpisodeAccess
    data class Waiting(val untilEpochMs: Long, val reason: WaitReason) : EpisodeAccess
    data class Unavailable(val reason: NoNextReason) : EpisodeAccess
}

enum class WaitReason { NextDay, StoryHour }

// Opaque local boundary until P35.07 supplies the canonical engine type.
interface NoNextReason
