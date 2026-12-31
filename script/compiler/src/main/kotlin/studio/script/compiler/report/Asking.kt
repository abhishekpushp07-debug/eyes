package studio.script.compiler.report

import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.script.compiler.report.Abilities.Panel
import studio.script.model.ir.Body
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.PhotoTable

/** How a question is asked. One answer can have a hand for a tool and none for a search (decision 145). */
public enum class Asking(
    internal val told: String,
) {
    TOOL("a tool"),
    SEARCH("a search"),
    ACTION("an action"),
    ;

    /** Whether a hand gives any form of [answer], the word before its bracket, or will do so one day. */
    internal fun plans(answer: String): Boolean =
        Panel.entries.mapNotNull { Abilities.answer(answer, it) }.any { it.hands.getValue(this).word != "no" }

    /** The row of [answer] if no hand gives it. What is no answer of a writer has no row, as the papers of a case. */
    internal fun lacks(
        answer: String,
        panel: Panel,
    ): Abilities.Row? = Abilities.answer(answer, panel)?.takeUnless { it.hands.getValue(this).ready }

    public companion object {
        /**
         * Null where he touches the option itself, on a card, in a chat, or because the list of answers lies open. A proof takes
         * pins and never looks at the options. An action has no line over the phone that could open a list, whatever its rules say.
         */
        internal fun of(
            pack: EpisodePack,
            question: Int,
        ): Asking? {
            val asked = pack.interactions[question]
            val tool = if (asked.tool == LOOKS_UP) SEARCH else TOOL
            return when (asked.present) {
                Presentation.ACTION -> ACTION
                Presentation.TOOL -> tool.takeUnless { pack.liesOpen(question) }
                else -> null
            }
        }

        /**
         * Whether a hand gives [target] to this [question]. The robot asks here, so that it does not vouch for an answer that
         * nobody can give.
         */
        public fun hasHand(
            target: Target,
            pack: EpisodePack,
            question: Int,
        ): Boolean = of(pack, question)?.gives(target, pack, pack.interactions[question].tool) != false

        private fun Asking.gives(
            target: Target,
            pack: EpisodePack,
            tool: String?,
        ): Boolean {
            val panel = if (target.photo()?.let(pack::shows) == true) Panel.GALLERY else Panel.NONE
            val taken = lacks(target.head, panel) == null && Abilities.takes(tool, target.head)
            return taken && target.parts().all { gives(it, pack, tool) }
        }

        /**
         * The same rule as the phone's: where one option has nothing to touch, or where the list is always open, as it is for a
         * tool that waits. A list that comes after a while names only what he could hand in without it, and so does the list of a
         * search for a message. One that comes only after wrong answers helps nobody who can give none.
         */
        private fun EpisodePack.liesOpen(question: Int): Boolean {
            val asked = interactions[question]
            val targets = asked.options.map { option -> option.targets.filterNot { it is Target.Pick } }
            if (targets.any { it.isEmpty() }) return true
            val asks = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
            val always = direction["choice.$asks"].orEmpty()["optionPolicy"] == JsonPrimitive("always")
            return always && !(asked.tool == LOOKS_UP && targets.flatten().any { it is Target.Message })
        }

        private const val LOOKS_UP = "search"
    }
}

/** A file and the panel about it are heard of only where a picture of that name lies open. */
private fun Target.photo(): AssetId? =
    when (this) {
        is Target.File -> id
        is Details -> (of as? Target.File)?.id
        else -> null
    }

/** Whether the gallery has this [picture], or a message of the evening brings it. */
internal fun EpisodePack.shows(picture: AssetId): Boolean =
    PhotoTable.TABLE
        .of(this)
        ?.photos
        .orEmpty()
        .any { it.asset == picture } ||
        header.assetRefs.any { file ->
            val message = file.op?.let(ops::getOrNull) as? Op.Say
            file.kind == "image" && file.id == picture.value && message?.body is Body.Media
        }

/** The word before its bracket. A thing in a film has a longer name in the packs. */
internal val Target.head: String
    get() {
        val name = checkNotNull(javaClass.getAnnotation(SerialName::class.java)) { "$javaClass has no name" }.value
        return if (name == "regionAt") "thing" else name
    }
