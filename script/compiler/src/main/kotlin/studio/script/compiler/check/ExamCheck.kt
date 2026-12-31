package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode.BIND_TABLE_INVALID
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.story.PhoneStory
import studio.script.compiler.bind.story.Showings
import studio.script.compiler.bind.story.examRows
import studio.script.compiler.bind.story.fault
import studio.script.compiler.bind.story.lockRows
import studio.script.compiler.bind.story.phones
import studio.script.compiler.bind.story.problem
import studio.script.compiler.bind.story.problems
import studio.script.compiler.bind.story.things
import studio.script.compiler.lower.player
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Exam
import studio.script.model.story.LockDef.Door

/** Somebody else's phone on the table: nothing the story asks there may be impossible, and nothing may wait for ever. */
internal object ExamCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val showings = Showings(input)
        return showings.stories.flatMap { (episode, story) ->
            // A row that is wrong would make every line of its visit look wrong too.
            ExamRows(input, showings, story).problems().ifEmpty {
                VisitedLines(story, input.source.player).problems() + input.lonely(episode, story) + story.open()
            }
        }
    }

    /** Only an examined phone has a glass before it. Any other lies open while a question asks for its code. */
    private fun PhoneStory.open(): List<Problem> {
        val written = episode.tables.of(lockRows) ?: return emptyList()
        return locks.mapIndexedNotNull { row, lock ->
            val phone = (lock.before as? Door.Phone)?.id?.takeIf { it == hand(lock.ask)?.phone }
            val text = "phone $phone stands open for want of an [[exam]], add one with phone = \"$phone\""
            if (phone == null || exam(lock.ask) != null) {
                null
            } else {
                written.problem(lockRows.name, row, text, BIND_TABLE_INVALID)
            }
        }
    }

    /**
     * Only an empty purse answers a question that names an option for the end and no deadline. Asked anywhere else, that
     * option would never come.
     */
    private fun SeasonInput.lonely(
        episode: Int,
        story: PhoneStory,
    ): List<Problem> =
        tree.episodes
            .filter { it.number == episode }
            .flatMap { it.bindings.overrides.choices.values }
            .filter { it.onTimeout != null && it.block["deadline"] == null }
            .filterNot { choice -> story.pc(choice.item.ref)?.let(story::asked)?.let(story::ends) == true }
            .map { invalid(it.block.ref, "onTimeout needs one option and a deadline") }
}

/** Whether the time of an examination can run out while the story waits here. */
private fun PhoneStory.ends(question: PhoneStory.Question): Boolean =
    exam(question.pc)?.minutes != null && question.def.resolve != Resolution.OPTIONAL

private class ExamRows(
    private val input: SeasonInput,
    private val showings: Showings,
    private val story: PhoneStory,
) {
    fun problems(): List<Problem> {
        val written = story.episode.tables.of(examRows) ?: return emptyList()
        return written.problems(written.value.faults(), BIND_TABLE_INVALID).ifEmpty {
            story.exams.mapIndexedNotNull { row, exam ->
                fault(exam)?.let { written.problem(examRows.name, row, it, BIND_TABLE_INVALID) }
            }
        }
    }

    private fun fault(exam: Exam): String? {
        val owner = input.phones?.device(exam.phone)?.owner
        val held = story.held(exam.phone)
        return when {
            input.phones == null -> "phone = \"${exam.phone}\" needs book/phones.toml, this title is one phone"
            owner == null -> input.phones.fault(exam.phone)
            held.isEmpty() -> "phone = \"${exam.phone}\" never lies in the player's hand in this episode"
            held.any { it.holder == owner } -> "phone = \"${exam.phone}\" is in the hand of its own owner, $owner"
            else -> exam.minutes?.let { purse(exam, it) }
        }
    }

    /** Whoever knows where to look must still have the time for as many looks that lead nowhere. */
    private fun purse(
        exam: Exam,
        minutes: Int,
    ): String? {
        val needed = story.held(exam.phone).maxOf { hand -> exam.price(needs(hand)) }
        if (needed * ROOM <= minutes) return null
        return "minutes = $minutes, but the right answers alone need $needed, give ${needed * ROOM} or more"
    }

    private fun needs(hand: PhoneStory.Hand): Set<Target> {
        fun here(pc: Int) = story.hand(pc)?.since == hand.since
        val exam = story.exams.first { it.phone == hand.phone }
        val answers =
            story.questions.filter { here(it.pc) }.flatMap { asked ->
                asked.needs
                    .mapNotNull { ways ->
                        ways.minByOrNull { exam.price(it) }
                    }.maxByOrNull { exam.price(it) }
                    .orEmpty()
            }
        val clues = story.locks.filter { here(it.ask) }.flatMap { it.clues }
        val start = showings.line(story, hand.since)
        return (answers + clues.filterNot { showings.surely(it, start) }.flatMap { it.things() }).toSet()
    }

    private fun Exam.price(things: Set<Target>): Int = things.sumOf { price(it) }

    private fun Exam.price(thing: Target): Int =
        when (thing) {
            is Target.Thread -> cost.chat
            is Target.File -> if (showings.isPaper(thing.id)) cost.paper else cost.picture
            else -> FREE
        }

    private companion object {
        const val ROOM = 2
        const val FREE = 0
    }
}

/** The lines that are played while the player examines a phone. */
private class VisitedLines(
    private val story: PhoneStory,
    private val player: ContactId,
) {
    fun problems(): List<Problem> = story.questions.mapNotNull(::question) + story.ops.indices.mapNotNull(::sent)

    private fun question(asked: PhoneStory.Question): Problem? {
        val exam = story.exam(asked.pc) ?: return null
        val open =
            story.episode.pack.direction["choice.${asked.pc}"]
                ?.let { ON_TIMEOUT !in it } ?: true
        val text =
            when {
                asked.def.present in TOUCHING -> {
                    "nobody can answer or act on phone ${exam.phone} while it is examined, " +
                        "ask with present = \"card\" or hand it back first"
                }

                story.ends(asked) && open -> {
                    "after ${exam.minutes} minutes phone ${exam.phone} is taken away and nobody can answer this, " +
                        "give one option onTimeout = true"
                }

                else -> {
                    return null
                }
            }
        return invalid(story.ref(asked.pc), "[[exam]] $text", BIND_TABLE_INVALID)
    }

    private fun sent(pc: Int): Problem? {
        val line = story.ops[pc] as? Op.Say ?: return null
        val exam = story.exam(pc)
        if (exam == null || line.from != player || line.meta.dated || line.meta.sendsItself) return null
        val text = "nobody can write on phone ${exam.phone} while it is examined, hand it back before this message"
        return invalid(story.ref(pc), "[[exam]] $text", BIND_TABLE_INVALID)
    }

    private companion object {
        const val ON_TIMEOUT = "onTimeout"
        val TOUCHING = setOf(Presentation.REPLY, Presentation.ACTION)
    }
}
