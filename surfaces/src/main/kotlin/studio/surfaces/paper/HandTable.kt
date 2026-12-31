package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import studio.engine.paper.Papers
import studio.script.model.ir.Target
import studio.script.model.story.PaperBox
import studio.ui.phone.paper.Cut
import studio.ui.phone.paper.PairStrip
import studio.ui.phone.shell.writtenList

/** What lies on the strip, and which place of its page each cut is. It never knows whether two hands are one. */
@Stable
internal class HandTable(
    question: Papers.Question,
) {
    private val sheets = listOf(question.held, question.others.first())
    var strip by mutableStateOf(PairStrip<String>())
        private set
    private var places by mutableStateOf(emptyMap<Cut<String>, Int>())

    fun name(trait: String): String = sheets.flatMap { it.traits }.first { it.id == trait }.name

    fun trait(cut: Cut<String>): Papers.Trait = traits(cut.second).first { it.id == cut.id }

    fun box(cut: Cut<String>): PaperBox = trait(cut).places[places.getValue(cut)]

    /** The width of a cut in its own heights, on [sheets] that are so many times as wide as high. */
    fun wide(
        cut: Cut<String>,
        sheets: List<Float>,
    ): Float = box(cut).run { width / height }.toFloat() * if (cut.second) sheets.last() else sheets.first()

    fun spots(second: Boolean): List<Spot> =
        traits(second).flatMap { trait -> trait.places.mapIndexed { index, box -> Spot(trait.id, index, box) } }

    fun holes(second: Boolean): List<PaperBox> = places.keys.filter { it.second == second }.map(::box)

    /** What can still be cut out of this page and will hold on the strip. */
    fun loose(second: Boolean): List<Papers.Trait> =
        traits(second).filter { Cut(it.id, second).let { cut -> !strip.holds(cut) && laid(cut).holds(cut) } }

    /** Cuts the character out. Another one of the same trait takes the place of the first. False when it does not hold on the strip. */
    fun lift(
        spot: Spot,
        second: Boolean,
    ): Boolean {
        val cut = Cut(spot.trait, second)
        val next = laid(cut)
        if (!next.holds(cut)) return false
        strip = next
        places = places.filterKeys(next::holds) + (cut to spot.index)
        return true
    }

    fun takeOff(trait: String) {
        strip = strip.without(trait)
        places = places.filterKeys(strip::holds)
    }

    /** The places always lie on the later paper. */
    fun proof(): ImmutableList<Target.Hotspot> =
        strip.pairs
            .map {
                Target.Hotspot(sheets.last().file, it)
            }.toImmutableList()

    private fun laid(cut: Cut<String>) = strip.tap(cut.id, cut.second)

    private fun traits(second: Boolean) = if (second) sheets.last().traits else sheets.first().traits

    /** Page, place and trait of every cut, in the order in which laying them down again gives the same strip. */
    private fun rows(): List<String> {
        val whole = strip.pairs.reversed().flatMap { id -> listOf(Cut(id, false), Cut(id, true)) }
        return (whole + listOfNotNull(strip.open)).map { "${it.second} ${places[it]} ${it.id}" }
    }

    private fun lay(row: String) {
        val (page, index, trait) = row.split(' ', limit = ROW).takeIf { it.size == ROW } ?: return
        val second = page.toBoolean()
        spots(second).firstOrNull { it.trait == trait && "${it.index}" == index }?.let { lift(it, second) }
    }

    companion object {
        private const val ROW = 3

        fun saver(question: Papers.Question): Saver<HandTable, *> =
            writtenList({ it.rows() }) { rows ->
                HandTable(question).apply { rows.filterIsInstance<String>().forEach(::lay) }
            }
    }
}

/** The strip stays as it is after a miss and after the screen was away. */
@Composable
internal fun PaperDesk.handTable(): HandTable =
    rememberSaveable(key, saver = HandTable.saver(question)) { HandTable(question) }
