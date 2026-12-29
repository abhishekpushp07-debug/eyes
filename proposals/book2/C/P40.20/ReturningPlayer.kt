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

    companion object {
        /** Called on the serialized writer only after the verified local slot has been installed. */
        fun afterInstall(
            book: SkillBook,
            bookPresentAtImport: Boolean,
            finishedEpisodes: Set<Int>,
            current: () -> Boolean,
            skillsUsed: (Int) -> Set<Skill>
        ): ReturningPlayer? {
            if (!current()) return null
            if (!bookPresentAtImport) {
                val episodes = finishedEpisodes.toList()
                if (!current()) return null
                val skills = linkedSetOf<Skill>()
                for (episode in episodes) {
                    val used = skillsUsed(episode)
                    // A synchronous lookup can retire its own player before returning a borrowed set.
                    if (!current()) return null
                    skills.addAll(used)
                    if (!current()) return null
                }
                book.rememberFinished(skills)
            }
            return ReturningPlayer(true, emptySet(), skillsUsed)
        }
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

    fun open(book: SkillBook, interaction: Interaction): Prompt {
        val ticket = generation
        val primary = Skill.of(interaction).first()
        // Reading borrowed forms can select another title or player before begin spends first use.
        if (ticket !== generation) {
            return Prompt(book, primary, firstUse = false, returning = false, demonstrated = false).apply { close() }
        }
        return open(book, primary)
    }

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
        private var settings: Any? = null
        private var view = Any()
        private val live get() = !closed && ticket === generation
        val active get() = live && settings == null
        val presentation get() = view.takeIf { active }
        val available get() = active && !claimed && !demonstrated

        /** A callback can leave and return to the same prompt before it finishes. */
        inline fun whileActive(action: () -> Boolean): Boolean {
            val before = presentation ?: return false
            return action() && presentation === before
        }

        /** Suspend question controls. Only this settings opening can return to them. */
        fun openSettings(): Any? {
            if (!active) return null
            return Any().also { settings = it }
        }

        fun returnFromSettings(opening: Any, replay: Boolean): Boolean {
            if (!live || settings !== opening) return false
            if (replay) resetShown()
            view = Any()
            settings = null
            return true
        }

        fun claim(stuck: Int): Boolean {
            require(stuck in 0..3)
            if (!available || (returning && stuck < 2)) return false
            claimed = book.claim(primary, stuck)
            return claimed
        }

        /** Reset the player's shown flags without spending another allowance or replaying this mark twice. */
        fun showAgain(): Boolean {
            if (!active) return false
            resetShown()
            return true
        }

        private fun resetShown() {
            book.showAgain()
            demonstrated = false
        }

        fun close() {
            closed = true
        }
    }
}
