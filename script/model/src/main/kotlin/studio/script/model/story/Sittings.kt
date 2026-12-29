@file:UseSerializers(ContactIdSerializer::class, FlagExprSerializer::class, InstantSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.StoryInstant
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer
import studio.script.model.ir.FlagExprSerializer
import studio.script.model.ir.InstantSerializer
import studio.script.model.ir.Target

/**
 * A hearing or an interrogation: a stretch of the episode under rules, with a record of its own.
 * [from] is its first instruction and [until] the first one after it. Questions are named by their index.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
public data class Sitting(
    val name: String,
    val kind: Kind,
    val from: Int,
    val until: Int,
    @Serializable(with = FrozenListSerializer::class)
    val seats: List<Seat>,
    @Serializable(with = FrozenListSerializer::class)
    val moves: List<Move>,
    /** The first one that holds when the sitting ends is its outcome. */
    @Serializable(with = FrozenListSerializer::class)
    val degrees: List<Degree>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val floors: List<Floor> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val custody: Custody? = null,
    /** Papers, pins and registers that speak with somebody's voice: the item's id, then the contact's or paper's. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenMapSerializer::class)
    val voices: Map<String, String> = emptyMap(),
) {
    @Serializable
    public enum class Kind { HEARING, INTERROGATION }

    @Serializable
    public enum class Side { BENCH, OURS, THEIRS, WITNESS }

    /** [mark] numbers the papers this side puts in, for example `D-`. */
    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    public data class Seat(
        val who: ContactId,
        val role: String,
        val side: Side,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val mark: String = "",
        /** How the script calls this person. In a room `Name: "words"` is speech and not prose. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val names: List<String> = emptyList(),
    )

    /** From this instruction on, [who] may ask and show. Everybody else may only object. */
    @Serializable
    public data class Floor(
        val from: Int,
        val who: ContactId,
    )

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    public data class Move(
        val ask: Int,
        val kind: MoveKind,
        /** Proofs from this many different voices, for a [MoveKind.CHAIN]. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val voices: Int = 1,
        /** Options after which the last thing the other side said is struck from the record. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val strikes: List<Int> = emptyList(),
        /** What the other side puts in after an option. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val answers: List<Answer> = emptyList(),
    )

    @Serializable
    public enum class MoveKind { QUESTION, EXHIBIT, CHAIN, OBJECTION, PLEA }

    @Serializable
    public data class Answer(
        val option: Int,
        val by: ContactId,
        val item: Target,
    )

    /** The hours a person may be held. When they are over, the side that holds him has lost. */
    @Serializable
    public data class Custody(
        val who: ContactId,
        val since: StoryInstant,
        val until: StoryInstant,
    )

    @Serializable
    public data class Degree(
        val id: String,
        val words: String,
        val whenever: FlagExpr? = null,
    )
}

/** Table `sittings` of an episode: one [Sitting] by its id. */
public object Sittings {
    public const val TABLE: String = "sittings"

    /** A record this build cannot read is left out: its questions then play as ordinary ones. */
    public fun read(tables: Map<String, JsonObject>): Map<String, Sitting> =
        buildMap {
            for ((id, record) in tables[TABLE].orEmpty()) {
                val sitting = runCatching { Json.decodeFromJsonElement(Sitting.serializer(), record) }
                sitting.getOrNull()?.let { put(id, it) }
            }
        }
}
