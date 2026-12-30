package studio.sim

import studio.engine.query.InHand
import studio.engine.vm.Step
import studio.kernel.PinId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** What was in hand when a question was asked, in places and numbers and never in a word of the story. */
public data class AskedProof(
    /** As a writer reads it, such as `s1.e1:12`. */
    val place: String,
    /** Seasons that came to the question. */
    val asked: Int,
    /** The right answers, counted from one, that he could prove in every one of them. */
    val always: List<Int>,
    /** Seasons in which he could prove none. */
    val without: Int,
    /** The first of these from its beginning: each question with the answer that was given, such as `s1.e1:9, answer 2`. */
    val road: List<String>?,
) {
    public fun sentence(): String =
        "$place comes before its proof in $without of $asked seasons, first " +
            if (road.isNullOrEmpty()) "on the only way there" else "after ${road.joinToString(" and ")}"
}

/**
 * For each question the proof that he can hold on every road that was played to it. A road without any of its proofs is a
 * finding, also where a wrong answer lets him pass: he was asked for something that he could not know.
 */
internal class ProofInHand(
    private val episodes: List<LoweredEpisode>,
) {
    private class Count(
        var asked: Int = NONE,
        var always: Set<Int>? = null,
        var without: Int = NONE,
        var road: List<String>? = null,
    )

    private val counts = episodes.map { sortedMapOf<Int, Count>() }

    /** Seasons come in the order of their numbers, so the road that is told is the same every time. */
    fun record(
        episode: Int,
        evening: Evening,
    ) {
        for ((question, seen) in evening.questions.filterValues { it.tells }) {
            val count = counts[episode].getOrPut(question) { Count() }
            count.asked++
            count.always = count.always?.intersect(seen.proved) ?: seen.proved
            if (seen.proved.isNotEmpty()) continue
            count.without++
            if (count.road == null) count.road = seen.road
        }
    }

    /** One list for each episode, in the order of its lines. */
    fun asked(): List<List<AskedProof>> =
        counts.mapIndexed { index, questions ->
            questions.map { (question, count) ->
                val always = count.always.orEmpty().map { it.inc() }
                AskedProof(episodes[index].place(question), count.asked, always, count.without, count.road)
            }
        }
}

/** One evening of a robot: what is in [hand] after each step, and what it was asked on its [road]. Good for one play. */
internal class Evening(
    private val episode: LoweredEpisode,
    hand: InHand,
    before: Evening? = null,
) {
    class Seen(
        val road: List<String>,
        val optional: Boolean,
    ) {
        /** The right options that he could prove while the question was open. */
        var proved: Set<Int> = emptySet()

        /** Not so where he may answer whenever he likes and has not waited for his proof. */
        var tells = true
    }

    var hand: InHand = hand
        private set
    var road: List<String> = before?.road.orEmpty()
        private set

    /** Every paper that ever lay there to be taken. Whoever left it lying was asked for something that he could know. */
    private var offered: Set<PinId> = before?.offered.orEmpty()
    val questions = linkedMapOf<Int, Seen>()
    private val given = mutableMapOf<Int, Set<Int>>()

    fun observe(step: Step) {
        hand = hand.after(step)
        val pending = step.world.pending
        offered += pending.offers.keys
        for ((question, seen) in questions) {
            val tried = pending.attempt(question).tried
            if (tried.isNotEmpty() && seen.optional && seen.proved.isEmpty()) seen.tells = false
            for (option in tried - given[question].orEmpty()) {
                road = road + "${episode.place(question)}, answer ${option.inc()}"
            }
            given[question] = tried
        }
        for (question in pending.optional + listOfNotNull(pending.interaction)) {
            val seen = questions.getOrPut(question) { Seen(road, question in pending.optional) }
            seen.proved += episode.pack.interactions[question].proved()
        }
    }

    private fun InteractionDef.proved(): List<Int> =
        options.indices.filter { index ->
            val option = options[index]
            val pins = if (present == Presentation.PROOF) option.pins.map(Target::Pin) else emptyList()
            val proofs = pins + option.targets.filterNot { it is Target.Hotspot && tool == VmMoves.COMPARE }
            option.result == ChoiceResult.RIGHT && (proofs.isEmpty() || proofs.any { hand.holds(it, offered) })
        }
}

/** The line on which a question of this episode stands. */
private fun LoweredEpisode.place(question: Int): String {
    val ask = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == question }
    return "${pack.address}:${sources.refs[ask].line}"
}

private const val NONE = 0
