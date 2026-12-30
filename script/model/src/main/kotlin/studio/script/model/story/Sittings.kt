@file:UseSerializers(ContactIdSerializer::class, FlagExprSerializer::class, InstantSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.StoryInstant
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FlagExprSerializer
import studio.script.model.ir.InstantSerializer
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

/**
 * A hearing or an interrogation: a stretch of the episode under rules, with a record of its own.
 * [from] is its first line and [until] the first one after it. The writer types it as it stands here, docs/bindings/sittings.md.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
public data class Sitting(
    @Words val name: String,
    val kind: Kind,
    val from: StoryLine,
    val until: StoryLine,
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
    @Words(false) val voices: Map<String, String> = emptyMap(),
) {
    @Serializable
    public enum class Kind {
        @SerialName("hearing")
        HEARING,

        @SerialName("interrogation")
        INTERROGATION,
    }

    @Serializable
    public enum class Side {
        @SerialName("bench")
        BENCH,

        @SerialName("ours")
        OURS,

        @SerialName("theirs")
        THEIRS,

        @SerialName("witness")
        WITNESS,
    }

    /** [mark] numbers the papers this side puts in, for example `D-`. */
    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    public data class Seat(
        val who: ContactId,
        @Words val role: String,
        val side: Side,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Words val mark: String = "",
    )

    /** From this line on, [who] may ask and show. Everybody else may only object. */
    @Serializable
    public data class Floor(
        val from: StoryLine,
        val who: ContactId,
    )

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    public data class Move(
        /** The question itself. [question] finds it in the pack. */
        val at: StoryLine,
        val kind: MoveKind,
        /** Proofs from this many different voices, for a [MoveKind.CHAIN]. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val voices: Int = 1,
        /** The first words of the options after which the last thing the other side said is struck from the record. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        @Words(false) val strikes: List<String> = emptyList(),
        /** The first words of the options that are no words: he says nothing. The clerk writes that, and not the option. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        @Words(false) val silent: List<String> = emptyList(),
        /** What the other side puts in after an option. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val answers: List<Answer> = emptyList(),
    )

    @Serializable
    public enum class MoveKind {
        @SerialName("question")
        QUESTION,

        @SerialName("exhibit")
        EXHIBIT,

        @SerialName("chain")
        CHAIN,

        @SerialName("objection")
        OBJECTION,

        @SerialName("plea")
        PLEA,
    }

    @Serializable
    public data class Answer(
        /** The first words of the option it follows. */
        @Words(false) val option: String,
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
        @Words(false) val id: String,
        @Words val words: String,
        @SerialName("when")
        val whenever: FlagExpr? = null,
    )
}

/**
 * Table `sittings` of an episode: one [Sitting] by its id. A picture table: it only says how the evening is written down,
 * so another word in an outcome never begins a running episode again.
 */
public object Sittings {
    public val TABLE: StoryTable<Map<String, Sitting>> =
        StoryTable("sittings", MapSerializer(String.serializer(), Sitting.serializer()), picture = true)
}

/** The room, and the chats in which the writer has let the sitting begin, given somebody the floor or put a question. */
public fun EpisodePack.places(sitting: Sitting): Set<OpContext> {
    val anchors = sitting.floors.map { it.from } + sitting.moves.map { it.at } + sitting.from
    return anchors.mapTo(mutableSetOf(OpContext.InScene)) { place(it.pc) }
}

/** Every block of the script enters its place anew, so the last way in before a line is right on every road. */
public fun EpisodePack.place(pc: Int): OpContext =
    (pc downTo ops.indices.first).firstNotNullOfOrNull { before ->
        when (val op = ops[before]) {
            is Op.Enter -> op.context
            is Op.Scene -> OpContext.InScene
            else -> null
        }
    } ?: OpContext.InScene

/** The question of a move, by its index in the pack. Null when the line is something else. */
public fun EpisodePack.question(move: Sitting.Move): Int? = question(move.at)

public fun EpisodePack.question(at: StoryLine): Int? = (ops.getOrNull(at.pc) as? Op.Ask)?.interaction

/** The one option that begins with these words of the writer. */
public fun InteractionDef.option(words: String): Int? =
    options.indices.singleOrNull { words.isNotBlank() && options[it].label.startsWith(words) }
