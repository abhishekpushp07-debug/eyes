package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import studio.script.model.ir.ClaimId

/** Phase 59, table "papers": what a sheet carries besides its words. One record for each file, under the file's id. */
public object PaperTable {
    public const val NAME: String = "papers"

    /** The forms of the tool `compare` that ask about sheets. Compiler, engine and screens each have an answer for all of them. */
    public val FORMS: Set<String> = setOf("hand", "machine", "light", "layers", "fit", "bars")

    /** What can be said about two hands or two machines. Compiler, engine and screens mean the same two words. */
    public val SAME: ClaimId = ClaimId("same")
    public val APART: ClaimId = ClaimId("apart")

    /** A record that contradicts itself is left out. The page then opens as a plain page, and the compiler has said why. */
    public fun read(table: JsonObject?): Map<AssetId, PaperSheet> =
        buildMap {
            for ((key, record) in table.orEmpty()) {
                val id = AssetId.of(key).getOrNull() ?: continue
                sheet(record as? JsonObject ?: continue)?.takeIf { it.fault() == null }?.let { put(id, it) }
            }
        }

    public fun sheet(record: JsonObject): PaperSheet? =
        try {
            Json.decodeFromJsonElement(PaperSheet.serializer(), record)
        } catch (_: IllegalArgumentException) {
            null
        }
}

/** The finished sheet in millimetres. An envelope gives the size of its inside. */
@Serializable
public data class PaperSize(
    val width: Int = A4_WIDTH,
    val height: Int = A4_HEIGHT,
) {
    /** Paper slides in with a little room to spare, upright or on its side. */
    public fun holds(folded: PaperSize): Boolean {
        val across = folded.width + SPARE_MM
        val down = folded.height + SPARE_MM
        return (across <= width && down <= height) || (down <= width && across <= height)
    }

    internal fun valid(): Boolean = minOf(width, height) >= SMALLEST && maxOf(width, height) <= LARGEST

    public companion object {
        /** The room an envelope needs on both sides together. */
        public const val SPARE_MM: Int = 2
        private const val SMALLEST = 20
        private const val LARGEST = 1_200
        private const val A4_WIDTH = 210
        private const val A4_HEIGHT = 297
    }
}

/** A place on the sheet, in fractions from its top left corner. */
@Serializable
public data class PaperBox(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
) {
    public operator fun contains(point: PaperPoint): Boolean = point.x in x..(x + width) && point.y in y..(y + height)

    internal fun valid(): Boolean =
        x >= START && y >= START && width > START && height > START && x + width <= END && y + height <= END

    public companion object {
        private const val START = 0.0
        private const val END = 1.0
    }
}

public data class PaperPoint(
    val x: Double,
    val y: Double,
)

/**
 * One trait of a hand that can be seen: the tail of a letter, a cross-stroke, the slant. The same [id] on two sheets means
 * the same trait. Equal [value]s agree. The value decides the answer and never leaves the engine; [look] is what the
 * player reads or hears, and it describes without judging.
 */
@Serializable
@ConsistentCopyVisibility
public data class PaperFeature private constructor(
    @property:Words(false)
    val id: String,
    @property:Words
    val name: String,
    @property:Words
    val look: String,
    @property:Words(false)
    val value: String,
    @Serializable(with = FrozenListSerializer::class)
    val places: List<PaperBox>,
) {
    public constructor(id: String, name: String, look: String, value: String, places: Collection<PaperBox>) :
        this(id, name, look, value, places.frozenList())

    internal fun valid(): Boolean =
        listOf(id, name, look, value).none(String::isBlank) && places.isNotEmpty() && places.all(PaperBox::valid)
}

/** What a typewriter or a printer always does. The page is drawn from the same numbers the player compares. */
@Serializable
@Suppress("LongParameterList") // Six habits, each with its ordinary value.
public data class TypeHabits(
    /** Per cent of the sheet's width. */
    val margin: Int = NORMAL_MARGIN,
    /** Per cent of the letter's height: 100 is single, 200 is double. */
    val leading: Int = SINGLE,
    /** Spaces after a full stop. */
    val afterStop: Int = ONE,
    /** The letter that sits below the line. */
    @property:Words(false)
    val sinks: String? = null,
    /** The letter that prints pale. */
    @property:Words(false)
    val worn: String? = null,
    /** How a paragraph is counted, with the figure 1 as the sample: "1.", "1)", "(1)". */
    @property:Words(false)
    val numbers: String? = null,
) {
    /** Trait ids and what this machine does. A thing the machine does not do is no trait. */
    public fun traits(): Map<String, String> =
        buildMap {
            put(MARGIN, "$margin")
            put(LEADING, "$leading")
            put(AFTER_STOP, "$afterStop")
            sinks?.let { put(SINKS, it) }
            worn?.let { put(WORN, it) }
            numbers?.let { put(NUMBERS, it) }
        }

    internal fun valid(): Boolean =
        margin in NARROWEST..WIDEST && leading in SINGLE..LOOSEST && afterStop in ONE..MOST_SPACES &&
            numbers in SAMPLES && listOfNotNull(sinks, worn).all { it.length == ONE && it.first().isLetterOrDigit() }

    public companion object {
        public const val MARGIN: String = "margin"
        public const val LEADING: String = "leading"
        public const val AFTER_STOP: String = "after-stop"
        public const val SINKS: String = "sinks"
        public const val WORN: String = "worn"
        public const val NUMBERS: String = "numbers"

        private const val NORMAL_MARGIN = 9
        private const val SINGLE = 100
        private const val ONE = 1
        private const val NARROWEST = 2
        private const val WIDEST = 30
        private const val LOOSEST = 250
        private const val MOST_SPACES = 3
        private val SAMPLES = setOf(null, "1.", "1)", "(1)")

        /** Seen by what one letter does, so a machine that does not do it can still be compared with one that does. */
        public val LETTERS: Set<String> = setOf(SINKS, WORN)

        /** No trait of a hand may carry one of these names. */
        internal val ALL = LETTERS + setOf(MARGIN, LEADING, AFTER_STOP, NUMBERS)
    }
}

@Serializable
@Suppress("LongParameterList") // One optional part for each thing a sheet can carry.
@ConsistentCopyVisibility
public data class PaperSheet private constructor(
    val size: PaperSize = PaperSize(),
    @Serializable(with = FrozenListSerializer::class)
    val features: List<PaperFeature> = emptyList(),
    val machine: TypeHabits? = null,
    val relief: PaperRelief? = null,
    val layers: PaperLayers? = null,
    val torn: TornEdge? = null,
    val folds: PaperFolds? = null,
    /** An envelope takes a folded sheet; [size] is then its inside. */
    val envelope: Boolean = false,
    /** What stands on a picture for every eye, for whoever hears it. What was pressed into the sheet is not among it. */
    @property:Words
    val words: String? = null,
) {
    public constructor(
        size: PaperSize = PaperSize(),
        features: Collection<PaperFeature> = emptyList(),
        machine: TypeHabits? = null,
        relief: PaperRelief? = null,
        layers: PaperLayers? = null,
        torn: TornEdge? = null,
        folds: PaperFolds? = null,
        envelope: Boolean = false,
        words: String? = null,
    ) : this(size, features.frozenList(), machine, relief, layers, torn, folds, envelope, words)

    /** The first part that contradicts itself, or null for a sound sheet. */
    public fun fault(): Part? =
        when {
            !size.valid() -> Part.SIZE
            !soundFeatures() -> Part.FEATURES
            machine?.valid() == false -> Part.MACHINE
            relief?.valid() == false -> Part.RELIEF
            layers?.valid() == false -> Part.LAYERS
            torn?.valid() == false -> Part.TORN
            folds?.valid() == false -> Part.FOLDS
            words?.isBlank() == true -> Part.WORDS
            else -> null
        }

    private fun soundFeatures(): Boolean {
        val ids = features.map(PaperFeature::id)
        return features.all(PaperFeature::valid) && ids.distinctOnly() && ids.none { it in TypeHabits.ALL }
    }

    /** Traits that can be compared, and whether they agree: what both sheets show, and a letter that only one machine spoils. */
    public fun shared(other: PaperSheet): Map<String, Boolean> {
        val mine = traits()
        val theirs = other.traits()
        val letters = if (machine == null || other.machine == null) emptySet() else TypeHabits.LETTERS
        return (mine.keys + theirs.keys)
            .filter { (it in mine && it in theirs) || it in letters }
            .associateWith { mine[it] == theirs[it] }
    }

    private fun traits(): Map<String, String> = features.associate { it.id to it.value } + machine?.traits().orEmpty()

    public enum class Part { SIZE, FEATURES, MACHINE, RELIEF, LAYERS, TORN, FOLDS, WORDS }
}

internal fun List<String>.distinctOnly(): Boolean = none(String::isBlank) && distinct().size == size
