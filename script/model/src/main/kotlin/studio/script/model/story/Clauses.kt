@file:UseSerializers(AssetIdSerializer::class, ContactIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.AssetIdSerializer
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer

/**
 * A piece of a statement. [slot] pieces shut each other out; [says] names what a rule or a ledger may look for. A [retired]
 * piece is offered no more and stays on every paper that was signed with it.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Clause(
    val id: String,
    val text: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val slot: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val says: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val retired: Boolean = false,
)

/** What the paper itself insists on before it can be signed. [why] is the sentence the player reads when it does not hold. */
@Serializable
public sealed interface ClauseRule {
    public val says: String
    public val why: String

    @Serializable
    @SerialName("needs")
    public data class Needs(
        override val says: String,
        override val why: String,
    ) : ClauseRule

    @Serializable
    @SerialName("bars")
    public data class Bars(
        override val says: String,
        override val why: String,
    ) : ClauseRule
}

/**
 * Everything one composed text can be, for the question [ask]. The order of [clauses] is the order on the paper,
 * except in a reply, which reads in the order the words were picked.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
public data class Statement(
    val ask: Int,
    val kind: Kind,
    @Serializable(with = FrozenListSerializer::class)
    val clauses: List<Clause>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val rules: List<ClauseRule> = emptyList(),
    /** The signed paper this becomes. A reply is sent as a message and becomes none. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val paper: Paper? = null,
    /** How many words were asked for. A longer reply can be sent; what it gives away is the story's business. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val words: Int? = null,
    /** Written with a pen: a line taken back stays on the paper, struck out. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val pen: Boolean = false,
) {
    @Serializable
    public enum class Kind { STATEMENT, REPLY }

    /** The printed form around the clauses. */
    @Serializable
    public data class Paper(
        val id: AssetId,
        val title: String,
        val by: ContactId,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val head: List<String> = emptyList(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val foot: List<String> = emptyList(),
    )
}

/**
 * Table `clauses` of an episode: one [Statement] for each composed answer, by its id. What an answer must say stands in
 * the options, and a save keeps the ids of the clauses, so other words here never begin an evening again.
 */
public object Clauses {
    public val TABLE: StoryTable<Map<String, Statement>> =
        StoryTable("clauses", MapSerializer(String.serializer(), Statement.serializer()), picture = true)
}

/**
 * What somebody may have signed and would read differently in [later]: `form.clause` for a sentence that is gone or has other
 * words, `form` for the printed text around it. Other words get another id, and the old sentence stays as retired.
 */
public fun Map<String, Statement>.rewritten(later: Map<String, Statement>): List<String> =
    filterValues { it.paper != null }.flatMap { (name, form) ->
        val now = later[name]
        if (now?.paper != form.paper) {
            listOf(name)
        } else {
            val kept = now?.clauses.orEmpty().map { Triple(it.id, it.text, it.slot) }
            form.clauses.filter { Triple(it.id, it.text, it.slot) !in kept }.map { "$name.${it.id}" }
        }
    }
