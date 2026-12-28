package studio.services.core.access

// The engine supplies this decision. A stored gate alone never establishes a next episode.
sealed interface Handover {
    data object Next : Handover
    data class NoNext(val reason: NoNextReason) : Handover
}

enum class Pace { Own, Live }

data class Gate(val untilEpochMs: Long, val reason: WaitReason)

data class TitleSnapshot(val handover: Handover, val pace: Pace, val gate: Gate?)

/** The title supplies an already adjusted deadline. Reading it never moves that deadline. */
class AccessPolicy(private val nowEpochMs: () -> Long) {
    fun access(title: TitleSnapshot): EpisodeAccess = when (val handover = title.handover) {
        is Handover.NoNext -> EpisodeAccess.Unavailable(handover.reason)
        Handover.Next -> {
            val gate = title.gate
            if (title.pace == Pace.Own || gate == null || nowEpochMs() >= gate.untilEpochMs) {
                EpisodeAccess.Ready
            } else {
                EpisodeAccess.Waiting(gate.untilEpochMs, gate.reason)
            }
        }
    }
}
