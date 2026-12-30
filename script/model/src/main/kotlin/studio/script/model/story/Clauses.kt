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
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack

/**
 * A piece of a statement. [slot] pieces shut each other out; [says] names what a rule or a ledger may look for. A [retired]
 * piece is offered no more and stays on every paper that was signed with it.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Clause(
    @Words(false) val id: String,
    @Words val text: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Words(false) val slot: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    @Words(false) val says: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val retired: Boolean = false,
)

/**
 * What the paper itself insists on before it can be signed: that a sentence with the tag [needs] stands on it, that none
 * with the tag [bars] does, or that the two tags of [apart] do not stand on it together. [why] is the sentence the player
 * reads when it does not hold.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class ClauseRule(
    @Words val why: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Words(false) val needs: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Words(false) val bars: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    @Words(false) val apart: List<String> = emptyList(),
) {
    init {
        require(why.isNotBlank()) { "why is the sentence he reads when the page is refused" }
        require(listOfNotNull(needs, bars, apart.firstOrNull()).singleOrNull() != null) {
            "A rule has needs, bars or apart, one of them"
        }
        require(apart.isEmpty() || (apart.size == PAIR && apart.first() != apart.last())) {
            "apart names two different tags"
        }
    }

    /** What it looks for on the page. */
    public val tags: List<String> get() = listOfNotNull(needs, bars) + apart

    /** Whether a page on which these sentences stand holds to it. */
    public fun keeps(standing: List<Clause>): Boolean =
        tags.all { tag -> standing.any { tag in it.says } } == (needs != null)
}

private const val PAIR = 2

/**
 * Everything one composed text can be, for the question [at]. The order of [clauses] is the order on the paper,
 * except in a reply, which reads in the order the words were picked.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
public data class Statement(
    val at: StoryLine,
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
    public enum class Kind {
        @SerialName("statement")
        STATEMENT,

        @SerialName("reply")
        REPLY,
    }

    /** One line of the paper each. The sentences of one slot shut each other out, and one without a slot stands alone. */
    public fun places(): List<List<Clause>> =
        clauses.groupBy { clause -> clause.slot to clause.id.takeIf { clause.slot == null } }.values.toList()

    /** The printed form around the clauses. */
    @Serializable
    public data class Paper(
        @property:Shows(Shows.PAPER)
        val id: AssetId,
        @Words val title: String,
        val by: ContactId,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        @Words val head: List<String> = emptyList(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        @Words val foot: List<String> = emptyList(),
    )
}

/**
 * Table `statements` of an episode: one [Statement] for each composed answer, by its id. What an answer must say stands in
 * the options, and a save keeps the ids of the clauses, so other words here never begin an evening again.
 */
public object Clauses {
    public val TABLE: StoryTable<Map<String, Statement>> =
        StoryTable("statements", MapSerializer(String.serializer(), Statement.serializer()), picture = true)
}

/**
 * What somebody may have signed in this episode and would read differently in [later]: `form.clause` for a sentence that is
 * gone or has other words, `form` when the paper around them changes, their order, or the page of whoever signs from the list
 * of options. Other words get another id, and the old sentence stays as retired.
 */
public fun EpisodePack.rewrittenPapers(later: EpisodePack): List<String> {
    val forms = Clauses.TABLE.of(later).orEmpty()
    return Clauses.TABLE
        .of(this)
        .orEmpty()
        .filterValues { it.paper != null }
        .flatMap { (name, form) ->
            val now = forms[name]
            val sentences = now?.clauses.orEmpty().associate { it.id to it.text }
            if (now == null ||
                !(
                    form.looksLike(now, sentences.keys) &&
                        examples(form.at) == later.examples(now.at).take(examples(form.at).size)
                )
            ) {
                listOf(name)
            } else {
                form.clauses.filter { sentences[it.id] != it.text }.map { "$name.${it.id}" }
            }
        }
}

private fun Statement.looksLike(
    later: Statement,
    left: Set<String>,
): Boolean {
    val his = clauses.map { it.id }.toSet() intersect left
    return paper == later.paper && kind == later.kind && (later.pen || !pen) && places(his) == later.places(his)
}

/** The sentences that shut each other out share a place, and the places are read in the order of the table. */
private fun Statement.places(among: Set<String>): List<Set<String>> =
    places()
        .map { place -> place.map { it.id }.filter { it in among }.toSet() }
        .filter { it.isNotEmpty() }

/** An answer from the list of options is kept as the option, and its first target is the page. */
private fun EpisodePack.examples(at: StoryLine): List<List<String>?> =
    question(at)
        ?.let(interactions::getOrNull)
        ?.options
        .orEmpty()
        .map { (it.targets.firstOrNull() as? ClauseTarget)?.picked }
