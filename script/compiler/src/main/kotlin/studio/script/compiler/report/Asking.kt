package studio.script.compiler.report

import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonPrimitive
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/** How a question is asked. One answer can have a hand for a tool and none for a search (decision 145). */
public enum class Asking(
    internal val told: String,
) {
    TOOL("a tool"),
    SEARCH("a search"),
    ACTION("an action"),
    ;

    /** What `abilities.tsv` says of [answer], the word before its bracket. What is no answer of a writer has no row. */
    internal fun hand(answer: String): Abilities.Hand? = Abilities.answer(answer)?.hands?.getValue(this)

    internal fun reaches(answer: String): Boolean = hand(answer)?.word.let { it == null || it == "ready" }

    public companion object {
        /**
         * Null where he touches the option itself, on a card, in a chat, or because the list of answers lies open. A proof takes
         * pins and looks at no answer.
         */
        internal fun of(
            pack: EpisodePack,
            question: Int,
        ): Asking? {
            val asked = pack.interactions[question]
            return when (asked.present) {
                Presentation.ACTION -> ACTION
                Presentation.TOOL -> if (asked.tool == "search") SEARCH else TOOL
                else -> null
            }.takeUnless { pack.liesOpen(question) }
        }

        /**
         * Whether a hand gives [target] to this [question]. The robot asks here, so that it does not vouch for an answer that
         * nobody can give.
         */
        public fun hasHand(
            target: Target,
            pack: EpisodePack,
            question: Int,
        ): Boolean = of(pack, question)?.gives(target) != false

        /** A panel is opened, and what it is about is not handed in with it. */
        private fun Asking.gives(target: Target): Boolean =
            reaches(target.head) && (target is Details || target.parts().all { gives(it) })

        /**
         * The same rule as the phone's: from the start for a tool that waits and where one option has nothing to touch, or after
         * a while, which an action has not. A list that comes only after wrong answers helps nobody who can give none.
         */
        private fun EpisodePack.liesOpen(question: Int): Boolean {
            val asks = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
            val rules = direction["choice.$asks"].orEmpty()
            val asked = interactions[question]
            val bound = asked.options.all { option -> option.targets.any { it !is Target.Pick } }
            val comes = asked.present == Presentation.TOOL && "optionDelayMs" in rules
            return !bound || comes || rules["optionPolicy"] == JsonPrimitive("always")
        }
    }
}

/** The word before its bracket. A thing in a film has a longer name in the packs. */
internal val Target.head: String
    get() {
        val name = checkNotNull(javaClass.getAnnotation(SerialName::class.java)) { "$javaClass has no name" }.value
        return if (name == "regionAt") "thing" else name
    }
