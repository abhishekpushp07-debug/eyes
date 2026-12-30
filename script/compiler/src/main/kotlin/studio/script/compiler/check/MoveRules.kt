package studio.script.compiler.check

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.written
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind
import studio.script.model.story.option
import studio.script.model.story.question

/** Whether one move of a sitting can be made, and what it does when it is. [at] is the line of a key of its row, `.kind`. */
internal class MoveRules(
    private val ground: SittingGround,
    private val sitting: Sitting,
    private val move: Sitting.Move,
    private val at: (String) -> SourceRef,
) {
    private val pack = ground.pack
    private val roads = ground.roads

    fun check(): List<Problem> {
        val ask =
            pack.question(move) ?: return listOf(fault(".at", "This line asks nothing. at is the start of a question"))
        val question = pack.interactions[ask]
        val stands = move.at.pc in sitting.from.pc until sitting.until.pc
        val hours = TableHours(ground, sitting, move, question)
        return listOfNotNull(
            fault(
                ".at",
                "This question is asked outside the sitting. Move from or until, or take the move away",
            ).takeIf {
                !stands
            },
            table(question)?.let { fault(".kind", it) },
            objection(question)?.let { fault("", "An objection. $it") },
            fault("", "A plea offers only one paper. Give the question a second option")
                .takeIf { move.kind == MoveKind.PLEA && question.options.size < PAIR },
            fault("", "A chain needs voices = 2 or more").takeIf { move.kind == MoveKind.CHAIN && move.voices < PAIR },
            passed(hours)?.let { fault(".at", it) },
        ) + options(question) + laid(ask, hours) + secrets(question)
    }

    /** Papers need a table to lie on, and only the question can open it. */
    private fun table(question: InteractionDef): String? {
        val opens = tables.firstOrNull { it.word() == question.tool }
        val kind = move.kind.word()
        return when {
            move.kind == opens || (opens == null && move.kind !in tables) -> null
            question.present == Presentation.PROOF -> "[pin] options are a proof in a chat. Write [ok], [x] and targets"
            move.kind in tables -> "No table for papers. Write present = \"tool\", tool = \"$kind\" at its [[choice]]"
            else -> "This question opens the table of ${opens?.word()}. Write kind = \"${opens?.word()}\""
        }
    }

    /** The breath between question and answer needs an end, and what happens when nobody speaks. */
    private fun objection(question: InteractionDef): String? {
        val button = question.tool == MoveKind.OBJECTION.word()
        if (move.kind !=
            MoveKind.OBJECTION
        ) {
            return "This question is asked as one. Write kind = \"objection\"".takeIf { button }
        }
        val direction = pack.direction["choice.${move.at.pc}"].orEmpty()
        val passed = (direction["onTimeout"] as? JsonPrimitive)?.intOrNull
        return when {
            direction["deadline"] == null -> {
                "Give it a deadline in [[choice]], or she never gets to answer"
            }

            passed == null -> {
                "Say what happens when it passes: onTimeout = true at the option that lets her answer"
            }

            passed in
                move.strikes.map(
                    question::option,
                )
            -> {
                "Silence must not strike. Give onTimeout to the option that lets her answer"
            }

            button && question.options.size != PAIR -> {
                "One button cannot say which. Give it two options, and let the bench ask for the ground in a question of its own"
            }

            else -> {
                null
            }
        }
    }

    private fun options(question: InteractionDef): List<Problem> {
        val named =
            move.strikes.mapIndexed { row, words -> ".strikes[$row]" to words } +
                move.silent.mapIndexed { row, words -> ".silent[$row]" to words } +
                move.answers.mapIndexed { row, answer -> ".answers[$row].option" to answer.option }
        return named.filter { (_, words) -> question.option(words) == null }.map { (key, words) ->
            fault(key, "\"$words\" must begin exactly one option of \"${question.prompt}\"")
        }
    }

    /** What he can lay there. Nothing of it matters to a question outside the sitting, or to one that can never be answered. */
    private fun laid(
        ask: Int,
        hours: TableHours,
    ): List<Problem> {
        if (passed(hours) != null) return emptyList()
        val stands = move.at.pc in sitting.from.pc until sitting.until.pc
        val rules = if (stands && move.kind in tables) TableRules(move, hours.question, hours).check() else emptyList()
        return rules.map { fault(".at", it) }.ifEmpty { papers(ask, hours) }
    }

    private fun papers(
        ask: Int,
        hours: TableHours,
    ): List<Problem> =
        hours.question.options
            .flatMap { it.targets }
            .flatMap(::proofs)
            .filterNot { if (hours.open) roads.holds(it, ask, hours.last) else roads.holds(it, ask) }
            .map {
                val text = "This question asks for ${it.written()}, and no road brings it to the player in time"
                val way = if (roads.opening(it)?.isEmpty() == true) ". $UNOPENED = \"${it.chat()}\"" else ""
                fault(".at", text + way, ProblemCode.STORY_ANSWER_ABSENT)
            }.ifEmpty { listOfNotNull(lack(hours)) }

    /** One word for a question: on this road he loses the scene, or he never leaves it. */
    private fun lack(hours: TableHours): Problem? {
        val lack = ground.every.lack(hours) ?: return null
        if (lack.waits) {
            val way = if (lack.offered) "$TAKES, or write an answer that needs no paper" else OTHERS
            return fault(".at", "${lack.text} $STILL $way", ProblemCode.STORY_ANSWER_ABSENT)
        }
        // The writer may want him to lose it. That he stands still nobody can want.
        if (ground.isMeant(move.at.pc)) return null
        val code = if (lack.sure) ProblemCode.STORY_ANSWER_ABSENT else ProblemCode.STORY_ANSWER_UNCHECKED
        val way =
            when {
                lack.passes -> "$BREATH "
                lack.offered -> "$LOST $TAKES. "
                lack.sure -> "$LOST $BRINGS "
                else -> ""
            }
        return fault(".at", "${lack.text} $way$PRICE", code, Severity.WARNING)
    }

    /** True in the story, and nobody in the room can know it. */
    private fun secrets(question: InteractionDef): List<Problem> {
        val voices = ground.voices(sitting.voices)
        val sets =
            question.options
                .flatMap { it.targets }
                .flatMap { it.parts() }
                .filterIsInstance<SetOf>()
        val pairs = sets.flatMap { set -> set.items.map { it to voices.of(it) }.pairs() }
        return pairs.mapNotNull { (one, other) ->
            val refused = one.second.mayBe(other.second)
            if (!refused && one.second.person != other.second.person) return@mapNotNull null
            val proofs = "${one.first.written()} and ${other.first.written()}"
            val text = "This question counts $proofs as two voices, and both ${one.second.shared(other.second)}"
            val way = if (refused) REFUSED else "Leave it if that is the secret"
            fault(".at", "$text. $way", ProblemCode.STORY_PROOF_SAME_SOURCE, Severity.WARNING)
        }
    }

    /** An open table is over as soon as the story reaches its end, and the story stops only where the player has to act. */
    private fun passed(hours: TableHours): String? {
        val taken = hours.taken
        return when {
            !hours.open || hours.stops.isNotEmpty() -> {
                null
            }

            taken == null -> {
                "$PASSED Put a question or a line of his own before it"
            }

            else -> {
                "This question can never be answered: $taken has the floor whenever the story waits for the player, " +
                    "and whoever has the floor is not interrupted. Add a row to floors that gives it to the player, " +
                    "or let somebody ask him something before its until"
            }
        }
    }

    private fun fault(
        key: String,
        text: String,
        code: ProblemCode = ProblemCode.BIND_SITTING_INVALID,
        severity: Severity = Severity.ERROR,
    ): Problem = Problem(code, severity, text, at(key))

    private companion object {
        const val PAIR = 2
        const val NEXT = 1
        const val UNOPENED = "No file opens the old chat it stands in. Give files.toml a [[file]] with thread"
        const val PASSED =
            "This question can never be answered: the story runs on to its until without waiting for the player."
        const val BREATH = "Put a question or a line of his own between it and its until on that road too."
        const val STILL = "The story waits for it, so he stands still for good."
        const val OTHERS =
            "Bring one before that road parts, give that road a right paper of its own, or write an answer that needs none"
        const val TAKES = "Take grant = \"manual\" away, and he always has it"
        const val LOST = "The scene is lost there."
        const val BRINGS = "Bring it before that road parts, or give that road a right paper of its own."
        const val PRICE = "If it is meant, write '# MEANT: why' above the question in the story."
        const val REFUSED =
            "The bench will not take them together: say under voices whose word each paper is, or leave one of them out"
        val tables = TableHours.TABLES

        fun MoveKind.word(): String = name.lowercase()

        fun proofs(target: Target): List<Target> =
            if (target is Target.Against || target is SetOf || target is Target.Sequence) {
                target.parts().flatMap(::proofs)
            } else {
                listOf(target)
            }

        fun <T> List<T>.pairs(): List<Pair<T, T>> =
            flatMapIndexed { place, one -> drop(place + NEXT).map { one to it } }
    }
}
