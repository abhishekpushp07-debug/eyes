package studio.engine.director

import studio.engine.world.Ctx
import studio.kernel.ContactId
import studio.kernel.PlaceId

public data class SceneStarts(
    val place: PlaceId,
)

public enum class NoticeKind { MESSAGE, GROUP, APP, CALL, REMINDER, SYSTEM }

public data class Notice(
    val context: Ctx,
    val sender: ContactId?,
    val preview: String,
    val kind: NoticeKind,
)

public data class Composing(
    val context: Ctx,
    val text: String,
    val typedGraphemes: Int,
)

public data class ReadyToSend(
    val context: Ctx,
    val text: String,
)

public enum class DraftPhase { TYPE, REST, DELETE }

public data class DraftGhost(
    val context: Ctx,
    val text: String,
    val phase: DraftPhase,
    val typedGraphemes: Int,
)

public data class LockState(
    val locked: Boolean = true,
    val text: String? = null,
    val ending: EpisodeEnding? = null,
)

public data class EpisodeEnding(
    val text: String,
)

public data class Cue(
    val id: String,
    val context: Ctx,
)

public data class Tension(
    val level: Double,
)

public data class Ambient(
    val id: String,
)

public data class Nudge(
    val context: Ctx,
)
