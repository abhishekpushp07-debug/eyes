package studio.script.compiler.check

import studio.kernel.Problem
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.story.PhoneStory
import studio.script.model.ir.Resolution

/** Somebody else's phone on the table: nothing may wait there for ever. */
internal object ExamCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { input.lonely(it.pack.header.episode, PhoneStory(it)) }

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

/** Whether the time of an examination can run out while the story waits for this answer. */
private fun PhoneStory.ends(question: PhoneStory.Question): Boolean =
    exam(question.pc)?.minutes != null && question.def.resolve != Resolution.OPTIONAL
