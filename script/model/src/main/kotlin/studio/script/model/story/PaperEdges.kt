package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.Graphemes
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.tan

/**
 * The torn side of one piece. [teeth] are the heights of the tear at even steps along it, from left to right or from top to
 * bottom, as parts of its length. More than 0 points down, or to the right on an upright tear. Two pieces of one sheet carry
 * the same line, seen from its two sides.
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
     * Two pieces pushed together stop at the first tooth that touches. The other piece lies [slip] of the length to the side
     * and is turned by [lean] degrees about the middle of its tear: more than 0 moves the end of the tear down or to the right.
     * On an upright tear that is a turn to the left. Null when the sides do not face or hardly overlap.
     */
    public fun touch(
        other: TornEdge,
        slip: Double = NONE,
        lean: Double = NONE,
    ): Touch? {
        if (!faces(other)) return null
        // The piece above, or on the left, looks along the line as it is written, the other one from the far side.
        val sign = if (side == Side.BOTTOM || side == Side.RIGHT) END else -END
        val slope = tan(lean * PI / HALF_TURN)
        val room =
            (FIRST..STEPS).mapNotNull { step ->
                val at = step.toDouble() / STEPS
                val mine = height(at)
                val theirs = height(at - slip, other.teeth)
                if (mine == null || theirs == null) null else sign * (mine - theirs - slope * (at - MIDDLE))
            }
        if (room.size <= STEPS / HALF) return null
        val rest = room.max()
        return Touch(rest, room.map { rest - it })
    }

    /**
     * [rest] is how far the other piece stays away, [light] the space left along the tear, all in parts of its length. Where
     * one of the two has slipped past the end of the other there is no light to speak of.
     */
    public data class Touch(
        val rest: Double,
        val light: List<Double>,
    ) {
        public val gap: Double get() = light.average()
    }

    public fun fits(other: TornEdge): Boolean = touch(other)?.let { it.gap <= CLOSED } == true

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
        private const val MIDDLE = 0.5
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

    /** Folded along every crease, the paper goes to and fro. All it covers on the table has to go into an envelope. */
    public fun folded(sheet: PaperSize): PaperSize = PaperSize(span(down, sheet.width), span(across, sheet.height))

    private fun span(
        creases: List<Double>,
        length: Int,
    ): Int {
        val panels = (listOf(START) + creases + END).zipWithNext { from, to -> to - from }
        val reached =
            panels.withIndex().runningFold(START) { at, (index, panel) ->
                if (index % PAIR ==
                    FIRST
                ) {
                    at + panel
                } else {
                    at - panel
                }
            }
        return ceil((reached.max() - reached.min()) * length - ROUNDING).toInt()
    }

    internal fun valid(): Boolean = (across + down).isNotEmpty() && listOf(across, down).all { it.rises() }

    private fun List<Double>.rises(): Boolean =
        all { it > START && it < END } && zipWithNext().all { (first, next) -> first < next }

    public companion object {
        private const val PAIR = 2
        private const val FIRST = 0
        private const val START = 0.0
        private const val END = 1.0
        private const val ROUNDING = 0.001
    }
}

/**
 * Words covered with black. A bar is a run of [BLOCK] in the page's own text, so it is counted and measured from what the
 * player sees and the covered word is nowhere in the pack. One [BLOCK] stands for one of the [Graphemes].
 */
public data class PaperBar(
    val id: String,
    /** One-based line across all pages, as everywhere. */
    val line: Int,
    /** Characters before the bar in its line. */
    val start: Int,
    val letters: Int,
) {
    /** On a typed page every letter is equally wide, so a word fits under a bar exactly or not at all. */
    public fun covers(word: String): Boolean = Graphemes.count(word.trim()) == letters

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
