package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.Ctx
import studio.kernel.ContactId
import studio.kernel.PlaceId

@OptIn(ExperimentalVersionOverloading::class)
public data class SceneStarts(
    val place: PlaceId,
    @IntroducedAt("1.1")
    val headerSeq: Int? = null,
    @IntroducedAt("1.1")
    val partialBeats: PersistentList<String> = persistentListOf(),
)

public enum class NoticeKind { MESSAGE, GROUP, APP, CALL, REMINDER, SYSTEM }

@OptIn(ExperimentalVersionOverloading::class)
@Suppress("LongParameterList")
public data class Notice(
    val context: Ctx,
    val sender: ContactId?,
    val preview: String,
    val kind: NoticeKind,
    /** Episode-local occurrence order only. A notice can precede disclosure of the item. */
    @IntroducedAt("1.1")
    val seq: Int? = null,
    @IntroducedAt("1.1")
    val part: Int = 0,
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
