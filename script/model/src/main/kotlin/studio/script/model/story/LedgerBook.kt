@file:UseSerializers(
    AssetIdSerializer::class,
    ContactIdSerializer::class,
    FactIdSerializer::class,
    FlagExprSerializer::class,
    InstantSerializer::class,
    PinSerializer::class,
)

package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.AssetIdSerializer
import studio.script.model.ContactIdSerializer
import studio.script.model.FactIdSerializer
import studio.script.model.ir.FlagExprSerializer
import studio.script.model.ir.InstantSerializer
import studio.script.model.ir.PinSerializer

/**
 * `book/ledger.toml` as the writer types it. It stays with the compiler: an episode gets a [LedgerTable], which holds who
 * was told and which paper hangs where, but not what a fact is, whether it is a lie, or in which hour nobody was there.
 */
@Serializable
@Suppress("LongParameterList") // One list for each block of the file.
public data class LedgerBook(
    val fact: List<Fact> = emptyList(),
    val told: List<Witness> = emptyList(),
    val acts: List<Witness> = emptyList(),
    val paper: List<Paper> = emptyList(),
    val held: List<Hold> = emptyList(),
    val leak: List<Leak> = emptyList(),
) {
    public companion object {
        public val TABLE: StoryTable<LedgerBook> = StoryTable(LedgerTable.NAME, serializer())
    }
}

/** Something people can know. Who hears it at a line of [told] and who acts at a line of [acts] follows from the line. */
@Serializable
public data class Fact(
    val id: FactId,
    @Words(false) @SerialName("is") val words: String,
    @SerialName("false") val lie: Boolean = false,
    val told: List<StoryLine> = emptyList(),
    val acts: List<StoryLine> = emptyList(),
)

/**
 * The same for a line that does not say it itself, such as something said at a door, and for one option of a question.
 * Without [who] it is everybody who can read its words, and for an act the one who says them.
 */
@Serializable
public data class Witness(
    val fact: FactId,
    val at: StoryLine,
    /** The first words of that option. */
    @Words(false) val option: String? = null,
    val who: List<ContactId> = emptyList(),
)

/** A register of the title that is its own ledger: every line of it is a hand on a thing or an eye on a place. */
@Serializable
@Suppress("LongParameterList") // One row of the file, word by word.
public data class Paper(
    @Shows(Shows.PAPER)
    val file: AssetId,
    @Words(false) val thing: String? = null,
    @Words(false) val place: String? = null,
    /** One person signs the whole page, or [who] is the column with the names: 0 the words of a line, 1 the first cell. */
    val by: ContactId? = null,
    val who: Int? = null,
    /** A line counts up to the time in this column, or for [covers] minutes. */
    val until: Int? = null,
    val covers: Int? = null,
    /** Lines that say what did not happen. */
    val forged: List<Int> = emptyList(),
    /** The lines of the script from which the player can tell that it lies. */
    val against: List<StoryLine> = emptyList(),
    /** One page can be true in one world and lie in another. */
    val given: FlagExpr? = null,
    /** The kept thing on which this paper hangs. */
    val pin: PinId? = null,
)

/** What no paper of the title shows. */
@Serializable
@Suppress("LongParameterList")
public data class Hold(
    @Words(false) val thing: String? = null,
    @Words(false) val place: String? = null,
    val by: ContactId,
    val from: StoryInstant,
    val until: StoryInstant? = null,
    val given: FlagExpr? = null,
)

/** A question that is answered by the player's own words: somebody uses a sentence that he wrote to one person only. */
@Serializable
public data class Leak(
    /** The question. */
    val at: StoryLine,
    val fact: FactId,
    /** The lines in which the words come back, one for each world. They stand in the episode of the question. */
    val came: List<StoryLine>,
)
