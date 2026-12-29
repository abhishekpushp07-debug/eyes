package studio.ui.phone.guide

import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.of

/** One player across title handles. Only a missing book permits inference from completed episodes. */
class ReturningPlayer(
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

    /** Retire delayed callbacks across title handles, keeping both the book and imported knowledge. */
    fun storyReset() {
        generation = Any()
    }

    fun forget(book: SkillBook) {
        book.forgetAll()
        inferred.clear()
        storyReset()
    }

    fun open(book: SkillBook, interaction: Interaction) = open(book, Skill.of(interaction).first())

    /** Called once per open occurrence on the serialized guide owner. */
    fun open(book: SkillBook, primary: Skill): Prompt {
        val (history, firstUse) = book.begin(primary)
        val known = primary in history.known || primary in inferred
        return Prompt(book, primary, firstUse && !known, known, primary in history.demonstrated)
    }

    /** Surfaces owns timing, urgency and dismissal. The phone owns the durable claim. */
    inner class Prompt internal constructor(
        private val book: SkillBook,
        val primary: Skill,
        val firstUse: Boolean,
        val returning: Boolean,
        private var demonstrated: Boolean
    ) {
        private val ticket = generation
        private var closed = false
        private var claimed = false
        val active get() = !closed && ticket === generation
        val available get() = active && !claimed && !demonstrated

        /** A coach or reader callback can synchronously close this occurrence or reset the player. */
        inline fun whileActive(action: () -> Boolean): Boolean = active && action() && active

        fun claim(stuck: Int): Boolean {
            require(stuck in 0..3)
            if (!available || (returning && stuck < 2)) return false
            claimed = book.claim(primary, stuck)
            return claimed
        }

        /** Reset the player's shown flags without spending another allowance or replaying this mark twice. */
        fun showAgain(): Boolean {
            if (!active) return false
            book.showAgain()
            demonstrated = false
            return true
        }

        fun close() {
            closed = true
        }
    }
}
