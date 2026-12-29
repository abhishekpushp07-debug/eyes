package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.bind.invalid

/** Whoever acts on a fact had to learn it first, in every world in which he acts. The player notices when he did not. */
internal class KnowledgeCheck(
    private val lines: LedgerLines,
) {
    private val told = lines.told.groupBy({ it.fact }, { it.speech })

    fun check(): List<Problem> = lines.acts.flatMap { deed -> deed.who.mapNotNull { fault(deed, it) } }

    private fun fault(
        deed: Deed,
        who: ContactId,
    ): Problem? {
        val words = told[deed.fact].orEmpty()
        val world =
            when (val reach = lines.readable.reaches(words, who, deed.at)) {
                Reach.Yes -> return null
                Reach.No -> ""
                is Reach.Unless -> reach.flags?.let { " in the world $it" } ?: " in every world"
            }
        val message = "Here $who acts on '${deed.fact}', which nobody has told him yet$world. ${later(
            words,
            deed,
            who,
        )}"
        return invalid(deed.ref, message, ProblemCode.STORY_FACT_BEFORE_KNOWN)
    }

    /** The first line after this one that would tell him. */
    private fun later(
        words: List<Speech>,
        deed: Deed,
        who: ContactId,
    ): String {
        val now = lines.readable.talk.chapter(deed.at.op)
        val here = compareBy<Road>({ it.episode }, { it.pc })
        val by = Road(who, now.number, deed.at.op - now.ops.first, null, null, null)
        val next =
            words
                .flatMap { speech -> lines.readable.roads(speech).map { it to speech.ref } }
                .filter { (road) -> road.person == who && here.compare(road, by) > SAME }
                .minWithOrNull { one, two -> here.compare(one.first, two.first) }
        return next?.let { (_, ref) -> "He learns it at ${ref.file}:${ref.line}" } ?: "Nothing later tells him either"
    }

    private companion object {
        const val SAME = 0
    }
}
