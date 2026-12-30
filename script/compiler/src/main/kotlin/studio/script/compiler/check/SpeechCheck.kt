package studio.script.compiler.check

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode.BIND_CLAUSE_INVALID
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.story.Clauses
import studio.script.model.story.Speech
import studio.script.model.story.Speeches
import studio.script.model.story.question

/** A speech that would lose a point, count a breath he never has or let nothing happen when he says nothing. */
internal object SpeechCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { episode ->
            val written = episode.tables.of(Speeches.TABLE) ?: return@flatMap emptyList()
            val ground = SittingGround(input, episode)
            val speeches = written.value.toList()
            speeches.flatMapIndexed { row, (id, speech) ->
                val others = speeches.take(row).map { (_, other) -> other }
                SpeechRules(
                    ground,
                    speech,
                    others,
                    episode.paperIds(),
                ) { written.at("${Speeches.TABLE.name}.$id$it") }.check()
            }
        }
}

/** The papers this episode can leave behind, by the ids their forms have. */
internal fun LoweredEpisode.paperIds(): List<AssetId> =
    tables
        .of(Clauses.TABLE)
        ?.value
        ?.values
        .orEmpty()
        .mapNotNull { it.paper?.id } +
        tables
            .of(Speeches.TABLE)
            ?.value
            ?.values
            .orEmpty()
            .mapNotNull { it.paper?.id }

/** What the breaths of one speech promise each other. [at] is the line of a key, `.breaths[1]`. */
private class SpeechRules(
    private val ground: SittingGround,
    private val speech: Speech,
    /** The speeches above this one, of the same evening. */
    private val others: List<Speech>,
    private val papers: List<AssetId>,
    private val at: (String) -> SourceRef,
) {
    private val ops = ground.pack.ops
    private val pcs = speech.breaths.map { it.pc }

    /** One question and what he can say there. */
    private inner class Breath(
        val row: Int,
        ask: Int,
    ) {
        val question = ground.pack.interactions[ask]
        val silence = (ground.pack.direction["choice.${pcs[row]}"]?.get("onTimeout") as? JsonPrimitive)?.intOrNull
        val quiet = silence?.let { question.options[it].label }
        val points = question.options.map { it.label }.filterIndexed { option, _ -> option != silence }
    }

    /** A row of questions first. What each of them needs is told when it is one. */
    fun check(): List<Problem> = listOfNotNull(namesake()) + run().ifEmpty { breaths() }

    private fun run(): List<Problem> {
        val asks = speech.breaths.map(ground.pack::question)
        val mute = asks.indices.filter { asks[it] == null }
        if (mute.isNotEmpty()) {
            return mute.map { fault(it, "This line asks nothing. A breath is the start of a question") }
        }
        if (asks.size < PAIR) {
            return listOf(invalid(at(".breaths"), "One breath is a question. A speech has two or more", CODE))
        }
        val back = asks.indices.drop(ONE).firstOrNull { pcs[it] <= pcs[it.dec()] } ?: return emptyList()
        return listOf(
            fault(back, "This breath comes before the one above it. Write each once, in the order of the script"),
        )
    }

    private fun breaths(): List<Problem> {
        val breaths = speech.breaths.mapIndexed { row, line -> Breath(row, checkNotNull(ground.pack.question(line))) }
        return breaths.mapNotNull { gap(it) ?: ordinary(it) ?: clock(it) } +
            // Without its silence a breath has one point too many, and he has just been told so.
            if (breaths.any { it.silence == null }) emptyList() else points(breaths)
    }

    /** Whatever else he is asked in between, the card in his hand has no answer to it. */
    private fun gap(breath: Breath): Problem? {
        val row = breath.row
        if (others.any { speech.breaths[row] in it.breaths }) {
            return fault(row, "This breath belongs to another speech already. Leave it to one of the two")
        }
        val before = pcs.getOrNull(row.dec()) ?: return null
        val asked = (before.inc() until pcs[row]).firstNotNullOfOrNull { ops[it] as? Op.Ask }
        if (asked != null) {
            val prompt = ground.pack.interactions[asked.interaction].prompt
            return fault(
                row,
                "\"$prompt\" is asked between this breath and the one before. Move it out, or make it a breath",
            )
        }
        val never = pcs.take(row).any { !ground.roads.meets(it, pcs[row]) }
        return fault(
            row,
            "No road has both this breath and the ones before, and his card counts them all. " +
                "Ask one question for every road",
        ).takeIf { never }
    }

    private fun ordinary(breath: Breath): Problem? {
        val opens = breath.question.present in setOf(Presentation.PROOF, Presentation.TOOL)
        return fault(
            breath.row,
            "This question opens something else. A breath has answers in words: take present and tool from its [[choice]]",
        ).takeIf { opens }
    }

    /** With only one of the two the question has been refused before, wherever it stands. */
    private fun clock(breath: Breath): Problem? {
        val way = "a deadline, and onTimeout = true at the option that says nothing"
        val text = "This breath never ends, and nobody says what a silence is here. Give its [[choice]] $way"
        return fault(breath.row, text).takeIf { breath.silence == null }
    }

    /** A point can come late, for the room may hand it to him. Once on his card it stays until he says it. */
    private fun points(breaths: List<Breath>): List<Problem> {
        val quiet = breaths.mapNotNull { it.quiet }.toSet()
        val twice =
            breaths.mapNotNull { breath ->
                val point = breath.points.find { point -> breath.points.count { it == point } > ONE }
                point?.let {
                    fault(
                        breath.row,
                        "\"$it\" stands twice in this breath, and only the first could be said. One of them needs other words",
                    )
                }
            }
        val mixed =
            breaths.mapNotNull { breath ->
                val point = breath.points.find { it in quiet } ?: return@mapNotNull null
                fault(
                    breath.row,
                    "\"$point\" is a point here, and in this speech it is also what he says when he says nothing. " +
                        "One of the two needs other words",
                )
            }
        // A point that is spelled in two ways is lost twice. The first place is the slip.
        val lost =
            breaths.zipWithNext().firstNotNullOfOrNull { (one, next) ->
                (one.points - next.points.toSet()).firstOrNull()?.let { point ->
                    fault(next.row, "\"$point\" is on his card, and this breath has no such option. $WAY")
                }
            }
        return twice + mixed.ifEmpty { listOfNotNull(lost) }
    }

    /** His papers lie side by side under their names. */
    private fun namesake(): Problem? {
        val id = speech.paper?.id ?: return null
        val taken = papers.count { it == id } > ONE
        return invalid(at(".paper.id"), "Another paper of this evening is called \"$id\" too. Give it its own id", CODE)
            .takeIf { taken }
    }

    private fun fault(
        row: Int,
        text: String,
    ): Problem = invalid(at(".breaths[$row]"), text, CODE)

    private companion object {
        const val ONE = 1
        const val PAIR = 2
        const val WAY =
            "Write it here too, in the same words. A point stays on the card until he says it, and only a new one may come later"
        val CODE = BIND_CLAUSE_INVALID
    }
}
