package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.ProofVoices
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings

/**
 * A sitting that cannot be won, lost or left. The type names what is wrong inside a key. All of this needs the finished
 * episode: where a line stands, what the player can hold by then and which outcome comes first.
 */
internal object SittingCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { episode ->
            val written = episode.tables.of(Sittings.TABLE) ?: return@flatMap emptyList()
            val ground = SittingGround(input, episode)
            val sittings =
                written.value.map { (id, sitting) ->
                    SittingRules(ground, sitting) { written.at("sittings.$id$it") }
                }
            sittings.sortedBy { it.sitting.from.pc }.zipWithNext().mapNotNull { (one, next) -> next.after(one) } +
                sittings.flatMap { it.check() }
        }
}

/** The finished episode a sitting is held against. */
internal class SittingGround(
    private val input: SeasonInput,
    private val episode: LoweredEpisode,
) {
    private val files = input.source.fileDeclarations().getOrNull()
    private val scopes =
        input.tree.episodes.associate { script ->
            val file = script.bindings.overrides.file ?: BindingFile.none
            script.number to TargetScope(Anchors(input.tree, script, files), file, input.tree.apps)
        }
    private val number = episode.pack.header.episode
    private val anchors = scopes.getValue(number).anchors
    val pack = episode.pack
    val cast = input.source.cast
    val player = input.source.player
    val roads = PaperRoads(anchors, episode)
    val every = EveryRoad(input, episode, files)

    fun voices(declared: Map<String, String>): ProofVoices {
        val earlier = scopes.filterKeys { it < number }.values.map { ProofVoices(it, declared).later() }
        return ProofVoices(scopes.getValue(number), declared, earlier.flatMap { it.entries }.associate { it.toPair() })
    }

    fun line(pc: Int): SourceRef = episode.sources.refs[pc]

    private val meant by lazy {
        input.tree.episodes
            .first { it.number == number }
            .meant()
    }

    /** Whether the writer has said above this line that it is as he wants it. */
    fun isMeant(pc: Int): Boolean = line(pc) in meant

    fun isPaper(id: String): Boolean =
        PinId(id) in anchors.tree.pins.pins || AssetId(id) in anchors.directory?.byId.orEmpty()

    /** `caller = "P07"`: the number is his whose voice P07 has, from the moment the player holds P07. */
    fun isNumber(id: String): Boolean =
        cast.contacts.any { it.id.value == id && it.kind == ContactKind.UNKNOWN_NUMBER } ||
            cast.threads.any { it.id.value == id && it.kind == ThreadKind.UNKNOWN_NUMBER }
}

/** What the rows of one sitting promise each other. [at] is the line of a key, `.moves[0].at`. */
internal class SittingRules(
    private val ground: SittingGround,
    val sitting: Sitting,
    private val at: (String) -> SourceRef,
) {
    fun check(): List<Problem> =
        span() + outcomes() + voices() + seats() + RecordGaps(ground, sitting).check() +
            sitting.moves.flatMapIndexed { row, move ->
                MoveRules(ground, sitting, move) { at(".moves[$row]$it") }.check()
            }

    private fun seats(): List<Problem> {
        val floors = sitting.floors.mapIndexed { row, floor -> ".floors[$row].who" to floor.who }
        val answers =
            sitting.moves.flatMapIndexed { row, move ->
                move.answers.mapIndexed { index, answer -> ".moves[$row].answers[$index].by" to answer.by }
            }
        val seated = sitting.seats.map { it.who }
        return (floors + answers).filter { (_, who) -> who !in seated }.map { (key, who) ->
            fault(key, "$who has no seat in this sitting. Add one to seats, or name somebody else")
        }
    }

    fun after(before: SittingRules): Problem? {
        if (sitting.from.pc >= before.sitting.until.pc) return null
        return fault(".from", "Begins before \"${before.sitting.name}\" is over. Two sittings cannot share a line")
    }

    private fun span(): List<Problem> {
        val custody = sitting.custody
        return listOfNotNull(
            fault(".until", "The sitting ends before it begins. until is the first line that no longer belongs to it")
                .takeIf { sitting.until.pc <= sitting.from.pc },
            fault(".custody", "Custody ends before it begins. Check since and until")
                .takeIf { custody != null && custody.until < custody.since },
        )
    }

    private fun voices(): List<Problem> =
        sitting.voices.flatMap { (item, voice) ->
            val known = ground.isPaper(voice) || ground.cast.contacts.any { it.id.value == voice }
            val people = ground.cast.contacts.joinToString { it.id.value }
            listOfNotNull(
                fault(".voices.$item", "$item is no pin, no file and no unknown number of this title")
                    .takeIf { !ground.isPaper(item) && !ground.isNumber(item) },
                fault(".voices.$item", "$item speaks as $voice, which is no contact and no paper. Known are $people")
                    .takeIf { !known },
            )
        }

    private fun outcomes(): List<Problem> {
        val degrees = sitting.degrees
        if (degrees.isEmpty()) return listOf(fault(".degrees", "No outcome. Add a row to degrees"))
        val hidden =
            degrees.indices.firstOrNull { row -> !free(degrees[row].terms(), degrees.take(row).map { it.terms() }) }
        val open = fault(".degrees[${degrees.lastIndex}]", "The last outcome still has a condition. Take away its when")
        return listOfNotNull(open.takeIf { degrees.last().whenever != null }, hidden?.let(::hidden))
    }

    private fun hidden(row: Int): Problem {
        val way =
            if (sitting.degrees[row].whenever != null) {
                "one above it always holds first. Move it up"
            } else {
                "those above it leave nothing over. Take it away, and the when of the one before it"
            }
        return fault(".degrees[$row]", "${sitting.degrees[row].id} can never be the outcome: $way")
    }

    private fun fault(
        path: String,
        text: String,
    ): Problem = Problem(ProblemCode.BIND_SITTING_INVALID, Severity.ERROR, text, at(path))

    private companion object {
        const val NEXT = 1

        fun Sitting.Degree.terms(): Set<FlagExpr.Term> = whenever?.terms.orEmpty().toSet()

        /** Whether these flags can stand together while none of [earlier] holds. */
        fun free(
            held: Set<FlagExpr.Term>,
            earlier: List<Set<FlagExpr.Term>>,
        ): Boolean {
            val first = earlier.firstOrNull() ?: return true
            return first.filter { it !in held }.any { free(held + it.copy(negated = !it.negated), earlier.drop(NEXT)) }
        }
    }
}
