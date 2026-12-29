package studio.ui.phone.guide

import studio.script.model.Skill
import studio.surfaces.guide.CoachContext
import studio.surfaces.guide.CoachPolicy

/** One player across title handles. Only a missing book permits inference from completed episodes. */
internal class ReturningPlayer(
    bookPresentAtImport: Boolean,
    finishedEpisodes: Set<Int>,
    skillsUsed: (Int) -> Set<Skill>
) {
    private val inferred = linkedSetOf<Skill>()
    private var generation = Any()

    init {
        if (!bookPresentAtImport) finishedEpisodes.flatMapTo(inferred, skillsUsed)
    }

    fun known(book: SkillBook): Set<Skill> = book.known() + inferred

    /** A story reset keeps this view and its book. Explicit forget also retires old prompt claims. */
    fun forget(book: SkillBook) {
        book.forgetAll()
        inferred.clear()
        generation = Any()
    }

    /** Called once per open occurrence with the primary skill, on the serialized guide owner. */
    fun open(book: SkillBook, primary: Skill): Prompt {
        val (history, firstUse) = book.begin(primary)
        val known = primary in history.known || primary in inferred
        val ticket = generation
        return Prompt(firstUse && !known) { policy, context ->
            generation === ticket && policy.visible(
                context, firstTime = primary !in history.demonstrated, returning = known,
                claim = { book.claim(primary, context.stuck) }
            )
        }
    }

    class Prompt(val firstUse: Boolean, private val evaluate: (CoachPolicy, CoachContext) -> Boolean) {
        private val policy = CoachPolicy {}
        fun visible(context: CoachContext) = evaluate(policy, context)
    }
}
