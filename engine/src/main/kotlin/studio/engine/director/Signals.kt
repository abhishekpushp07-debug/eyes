@file:UseSerializers(
    SavedContactId::class,
    SavedPlaceId::class,
)

package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.save.OmittedText
import studio.engine.save.SavedContactId
import studio.engine.save.SavedPlaceId
import studio.engine.world.Ctx
import studio.kernel.ContactId
import studio.kernel.PlaceId

@OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
@Serializable
public data class SceneStarts(
    val place: PlaceId,
    @IntroducedAt("1.1")
    val headerSeq: Int? = null,
    @IntroducedAt("1.1")
    @kotlinx.serialization.Transient
    val partialBeats: PersistentList<String> = persistentListOf(),
    /** A save keeps how many lines of an unfinished narration were read, never their words. */
    @IntroducedAt("1.4")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val linesRead: Int = 0,
)

public enum class NoticeKind { MESSAGE, GROUP, APP, CALL, REMINDER, SYSTEM, BURST }

@OptIn(ExperimentalVersionOverloading::class)
@Suppress("LongParameterList")
@Serializable
public data class Notice(
    val context: Ctx,
    val sender: ContactId?,
    @Serializable(with = OmittedText::class)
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

@OptIn(ExperimentalVersionOverloading::class)
public data class ReadyToSend(
    val context: Ctx,
    val text: String,
    @IntroducedAt("1.1")
    val autoSendRemainingMs: Long? = null,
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
