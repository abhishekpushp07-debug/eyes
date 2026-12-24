@file:UseSerializers(
    SavedContactId::class,
    SavedPlaceId::class,
)

package studio.engine.director

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.save.OmittedText
import studio.engine.save.SavedContactId
import studio.engine.save.SavedPlaceId
import studio.engine.world.Ctx
import studio.kernel.ContactId
import studio.kernel.PlaceId

@Serializable
public data class SceneStarts(
    val place: PlaceId,
)

public enum class NoticeKind { MESSAGE, GROUP, APP, CALL, REMINDER, SYSTEM }

@Serializable
public data class Notice(
    val context: Ctx,
    val sender: ContactId?,
    @Serializable(with = OmittedText::class)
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

@Serializable
public data class EpisodeEnding(
    @Serializable(with = OmittedText::class)
    val text: String,
)

public data class Cue(
    val id: String,
    val context: Ctx,
)

@Serializable
public data class Tension(
    val level: Double,
)

@Serializable
public data class Ambient(
    val id: String,
)

public data class Nudge(
    val context: Ctx,
)
