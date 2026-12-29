package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.tan

/**
 * The torn side of one piece. [teeth] are the heights of the tear at even steps along it, from left to right or from top to
 * bottom, as parts of its length. Two pieces of one sheet carry the same line, seen from its two sides.
 */
@Serializable
@ConsistentCopyVisibility
public data class TornEdge private constructor(
    val side: Side,
    @Serializable(with = FrozenListSerializer::class)
    val teeth: List<Double>,
) {
    public constructor(side: Side, teeth: Collection<Double>) : this(side, teeth.frozenList())

    @Serializable
    public enum class Side {
        @SerialName("top")
        TOP,

        @SerialName("bottom")
        BOTTOM,

        @SerialName("left")
        LEFT,

        @SerialName("right")
        RIGHT,

        ;

        public val opposite: Side
            get() =
                when (this) {
                    TOP -> BOTTOM
                    BOTTOM -> TOP
                    LEFT -> RIGHT
                    RIGHT -> LEFT
                }
    }

    public fun faces(other: TornEdge): Boolean = other.side == side.opposite

    /**
     * Two pieces pushed together stop at the first tooth that touches. This is the mean light left between them then, for a
     * piece that lies [slip] of the length to the side and is turned by [lean] degrees. Null when the sides do not face.
     */
    public fun gap(
        other: TornEdge,
        slip: Double = NONE,
        lean: Double = NONE,
    ): Double? {
        if (!faces(other)) return null
        val slope = tan(lean * PI / HALF_TURN)
        val room =
            (FIRST..STEPS).mapNotNull { step ->
                val at = step.toDouble() / STEPS
                val mine = height(at)
                val theirs = height(at - slip, other.teeth)
                if (mine == null || theirs == null) null else mine - theirs - slope * at
            }
        if (room.size <= STEPS / HALF) return null
        // The piece above, or on the left, is stopped by its deepest tooth, the other one by its highest.
        val touch = if (side == Side.BOTTOM || side == Side.RIGHT) room.max() else room.min()
        return abs(touch - room.average())
    }

    public fun fits(other: TornEdge): Boolean = gap(other)?.let { it <= CLOSED } == true

    /** Null beside the sheet. */
    private fun height(
        at: Double,
        line: List<Double> = teeth,
    ): Double? {
        if (at !in NONE..END) return null
        val exact = at * line.lastIndex
        val left = exact.toInt().coerceAtMost(line.lastIndex.dec())
        val start = line[left]
        return start + (line[left.inc()] - start) * (exact - left)
    }

    internal fun valid(): Boolean = teeth.size in FEWEST..MOST && teeth.all { it in -DEEPEST..DEEPEST }

    public companion object {
        /** Torn fibres never meet perfectly. */
        public const val CLOSED: Double = 0.006
        private const val NONE = 0.0
        private const val FIRST = 0
        private const val HALF = 2
        private const val STEPS = 96
        private const val HALF_TURN = 180.0
        private const val DEEPEST = 0.25
        private const val FEWEST = 8
        private const val MOST = 64
        private const val END = 1.0
    }
}

/** Creases, in fractions of the sheet: [across] run from side to side, [down] from top to bottom. */
@Serializable
@ConsistentCopyVisibility
public data class PaperFolds private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val across: List<Double> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val down: List<Double> = emptyList(),
) {
    public constructor(across: Collection<Double> = emptyList(), down: Collection<Double> = emptyList()) :
        this(across.frozenList(), down.frozenList())

    /** Folded along every crease, a sheet is as large as its largest panel. */
    public fun folded(sheet: PaperSize): PaperSize =
        PaperSize(largest(down, sheet.width), largest(across, sheet.height))

    private fun largest(
        creases: List<Double>,
        length: Int,
    ): Int {
        val edges = listOf(START) + creases + END
        return ceil(edges.zipWithNext { a, b -> b - a }.max() * length - ROUNDING).toInt()
    }

    internal fun valid(): Boolean = (across + down).isNotEmpty() && listOf(across, down).all { it.rises() }

    private fun List<Double>.rises(): Boolean =
        all { it > START && it < END } && zipWithNext().all { (first, next) -> first < next }

    public companion object {
        private const val START = 0.0
        private const val END = 1.0
        private const val ROUNDING = 0.001
    }
}

/**
 * Words covered with black. A bar is a run of [BLOCK] in the page's own text, so it is counted and measured from what the
 * player sees and the covered word is nowhere in the pack.
 */
public data class PaperBar(
    val id: String,
    /** One-based line across all pages, as everywhere. */
    val line: Int,
    /** Letters before the bar in its line. */
    val start: Int,
    val letters: Int,
) {
    /** On a typed page every letter is equally wide, so a word fits under a bar exactly or not at all. */
    public fun covers(word: String): Boolean = word.trim().length == letters

    public companion object {
        public const val BLOCK: Char = '█'
        private const val ID = "bar-"

        public fun of(lines: List<String>): List<PaperBar> =
            buildList {
                lines.forEachIndexed { index, text ->
                    for (run in RUN.findAll(text)) {
                        add(PaperBar(ID + size.inc(), index.inc(), run.range.first, run.value.length))
                    }
                }
            }

        private val RUN = Regex("$BLOCK+")
    }
}
