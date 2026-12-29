package studio.surfaces.timeline

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toImmutableList
import studio.engine.query.Timelines
import studio.kernel.Lexicon
import studio.script.model.ir.Target
import studio.script.model.story.Clash
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.nights
import java.util.IdentityHashMap

/**
 * What stays of his hand while the tool is closed: the night he looked at, as he left it, the clocks he turned, and
 * whether he reads it as a list. One for each playback.
 */
@Stable
internal class NightBook(
    val playback: Long,
) {
    private var face: List<Any?> = emptyList()
    private var turned = emptySet<String>()
    private val seen = mutableSetOf<Target>()

    /** By time. The writer's rule cuts them where nobody has anything for more than two days. */
    var nights: List<Night> = emptyList()
        private set

    /** Null as long as he has kept nothing with a time. */
    var view by mutableStateOf<NightView?>(null)
        private set

    /** Null until he has chosen: then a reader who does not see gets the list. */
    var asList by mutableStateOf<Boolean?>(null)

    /** Lays out what he has kept. The night he looks at stays open, also when something new has come into it. */
    fun lay(
        board: Timelines.Board,
        words: Lexicon,
    ) {
        val next = board.face() + words
        if (next == face) return
        face = next
        nights = board.cut(NightSentences(words))
        val old = view
        val same = old?.let { was -> nights.firstOrNull { it.sources.any(was.night.sources::contains) } }
        view = (same ?: nights.lastOrNull())?.let { open(it, old.takeIf { same != null }) }
    }

    fun turnTo(night: Night) {
        if (view?.night !== night) view = open(night, before = null)
    }

    /** [before] is the same night as he left it. What he has never seen on the line falls into its place. */
    private fun open(
        night: Night,
        before: NightView?,
    ): NightView {
        view?.let { left ->
            turned = turned -
                left.night.dials
                    .map(NightDial::id)
                    .toSet() + left.plan.turned
        }
        val next = NightView(night, turned, before)
        next.arrive { it.fact.source !in seen }
        seen.addAll(night.sources)
        return next
    }
}

/** Everything of the board that he can see. Equal faces are one board, however often the story has moved on. */
private fun Timelines.Board.face(): List<Any?> =
    listOf(
        lanes,
        entries.map { listOf(it.source, it.text, it.from, it.place, it.clock) },
        facts(),
        clocks.map { clock -> clock to told(clock)?.let { it.text to it.from } },
    )

private fun Timelines.Board.cut(speech: NightSpeech): List<Night> {
    val facts = facts()
    val places = IdentityHashMap<LaneFact, Int>(facts.size)
    facts.forEachIndexed { index, fact -> places[fact] = index }
    return facts.nights().map { night -> night(night, night.map(places::getValue).sorted(), speech) }
}

private fun Timelines.Board.night(
    facts: List<LaneFact>,
    places: List<Int>,
    speech: NightSpeech,
): Night {
    val own = places.map(entries::get)
    val taken = facts.mapTo(mutableSetOf(), LaneFact::lane)
    return Night(
        lanes.filter { it.id in taken }.map { NightLane(it.id, it.name.orEmpty()) }.toImmutableList(),
        own.map { NightNote(it.text, it.from, it.place, it.clock) }.toImmutableList(),
        clocks
            .filter { clock -> own.any { it.clock == clock.id } }
            .map { clock ->
                val told = told(clock)
                NightDial(clock.id, clock.name, clock.offset, told?.text.orEmpty(), told?.from.orEmpty())
            }.toImmutableList(),
        NightOfBoard(this, places),
        speech,
    )
}

/** One night of the board. [places] are those of its things among all that he has kept. */
private class NightOfBoard(
    private val board: Timelines.Board,
    private val places: List<Int>,
) : NightReading {
    override fun facts(turned: Set<String>): List<LaneFact> =
        board.facts(turned).let { every -> places.map(every::get) }

    override fun silences(turned: Set<String>): List<Gap> {
        val own = facts(turned).toSet()
        return board.gaps(turned).filter { it.after in own && it.before in own }
    }

    override fun doubles(turned: Set<String>): List<Clash> {
        val own = facts(turned).toSet()
        return board.clashes(turned).filter { it.first in own && it.second in own }
    }
}
