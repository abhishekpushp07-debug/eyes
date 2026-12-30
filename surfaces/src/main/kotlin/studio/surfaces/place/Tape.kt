package studio.surfaces.place

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import studio.engine.place.Places
import studio.engine.place.evidence
import studio.engine.place.kept
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.render.scene3d.api.ScenePoint
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.TapePoint
import studio.script.model.words.P68Words
import kotlin.math.absoluteValue

private const val ENDS = 2
private const val EVEN = 0

/** Between a thing and a part of it. */
private const val PART = ", "

/** An old length laid along a new one. It begins at the point that was touched first. */
@Immutable
internal data class Laid(
    val old: Int,
    val new: Int,
) {
    /** Centimetres that stand out behind the second point. Below nought they are missing before it. */
    val over: Int get() = old - new

    private val share: Double get() = old.toDouble() / new

    /** Where it ends in the room. */
    fun end(
        first: ScenePoint,
        second: ScenePoint,
    ): ScenePoint = first + (second - first) * share

    /** Where it ends on a drawing. */
    fun end(
        first: Offset,
        second: Offset,
    ): Offset = first + (second - first) * share.toFloat()
}

/** What the tape shows and says. It is worked out from names alone, so no tier and no plan can say anything else. */
@Immutable
internal data class Tape(
    /** In the order of the fingers. */
    val ends: List<TapePoint>,
    val reading: Places.Reading? = null,
    /** The name under which this reading can be kept. */
    val evidence: PinId? = null,
    val laid: Laid? = null,
) {
    /** The few signs that stand on the line. */
    fun number(words: Lexicon): String {
        val length = reading?.let { words.text(P68Words.LENGTH, "count" to "${it.centimetres}") } ?: return ""
        val over = laid?.over ?: EVEN
        return when {
            over > EVEN -> "$length  +$over"
            over < EVEN -> "$length  \u2212${-over}"
            else -> length
        }
    }

    /**
     * The same for a screen reader and for the bar. A length stands before its names. With an old one on it he gets what he
     * measures now, then the old one, then what is left over: he can find it out before it is said, and with the largest
     * letters it is in sight before the names are. With no end yet it says how to begin: [start].
     */
    fun said(
        words: Lexicon,
        start: String = P68Words.TAPE_START,
    ): String {
        val first = ends.firstOrNull()?.label ?: return words.text(start)
        if (reading == null) return words.text(P68Words.TAPE_HELD, "first" to first)
        val second = ends.last().label
        val old = laid ?: return words.reads(first, second, reading)
        val now = words.text(P68Words.LENGTH, "count" to "${reading.centimetres}")
        val names = words.text(P68Words.TAPE_ENDS, "first" to first, "second" to second.after(first))
        return listOf(now, old.said(words), names).joinToString(". ")
    }
}

/** `Hatch, first corner` and `Hatch, second corner`: whose corner it is, he has just read. */
private fun String.after(first: String): String =
    removePrefix(first.substringBefore(PART, missingDelimiterValue = "") + PART)

private fun Lexicon.reads(
    first: String,
    second: String,
    reading: Places.Reading,
): String = text(P68Words.TAPE_READS, "first" to first, "second" to second, "count" to "${reading.centimetres}")

private fun Laid.said(words: Lexicon): String {
    val key =
        when {
            over > EVEN -> P68Words.LAID_LONG
            over < EVEN -> P68Words.LAID_SHORT
            else -> P68Words.LAID_EVEN
        }
    return words.text(key, "old" to "$old", "count" to "${over.absoluteValue}")
}

/** [names] as they were touched. A length [carried] from other points of this place is laid on them. */
internal fun PlaceRef.tape(
    names: List<String>,
    carried: PinId? = null,
): Tape {
    val ends = names.mapNotNull { name -> things.tape.find { it.id == name } }
    if (ends.size != ENDS) return Tape(ends)
    val (first, second) = names
    val reading = Places.reading(this, first, second) ?: return Tape(ends)
    val old = carried?.let { Places.kept(this, it) }?.takeIf { it != reading && reading.centimetres > EVEN }
    return Tape(
        ends,
        reading,
        Places.evidence(this, first, second),
        old?.let { Laid(it.centimetres, reading.centimetres) },
    )
}

/** What he kept and what he carries. Names only: the labels and the number are read again from the place. */
@Immutable
internal data class TapeShelf(
    val names: List<PinId> = emptyList(),
    val carried: PinId? = null,
    /** He has no place for one more thing of his own, whatever the others are. */
    val full: Boolean = false,
) {
    fun keep(name: PinId): TapeShelf = if (name in names) this else copy(names = names + name)

    fun drop(name: PinId): TapeShelf = TapeShelf(names - name, carried.takeIf { it != name })

    /** What lies in his save now. He goes on carrying what is still there. */
    fun holding(
        names: List<PinId>,
        full: Boolean,
    ): TapeShelf = TapeShelf(names, carried.takeIf { it in names }, full)

    /** He would like to keep it, and there is no place for it. */
    fun refuses(name: PinId?): Boolean = full && name != null && name !in names

    /** The same one again is put down. */
    fun carry(name: PinId): TapeShelf = copy(carried = name.takeIf { it in names && it != carried })
}

/** One kept reading as the player reads it. */
@Immutable
internal data class KeptTape(
    val name: PinId,
    val text: String,
)

/** A point that a later version of the title no longer has takes its reading with it. */
internal fun PlaceRef.kept(
    shelf: TapeShelf,
    words: Lexicon,
): List<KeptTape> {
    val labels = things.tape.associate { it.id to it.label }
    return shelf.names.mapNotNull { name ->
        val reading = Places.kept(this, name) ?: return@mapNotNull null
        KeptTape(name, words.reads(labels.getValue(reading.from), labels.getValue(reading.to), reading))
    }
}
