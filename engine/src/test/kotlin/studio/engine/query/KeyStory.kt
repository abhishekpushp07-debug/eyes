package studio.engine.query

import studio.engine.SessionClock
import studio.engine.followNotices
import studio.engine.forTitle
import studio.engine.perform
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.sessionClock
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.testkit.EngineDriver
import kotlin.test.assertEquals

/** The first evening of this phase's own title, through the real session at a reader's pace: every frame can be looked at. */
internal class KeyStory(
    private val pack: EpisodePack = sample("p53").second,
) {
    val title = sample("p53").first

    /** Question to option. Where nothing is said the first option is taken. */
    fun play(
        answers: Map<Int, Int>,
        watch: SessionClock.() -> Unit,
    ) {
        val journal = mutableListOf<Input>()
        val driver = EngineDriver.forTitle("p53") { _, input -> input?.let(journal::add) }
        driver.start(FIRST)
        driver.runPolicy { _, step ->
            when (val now = step.block) {
                Block.NeedsSend -> {
                    Input.Send
                }

                is Block.NeedsChoice -> {
                    Input.Choose(
                        now.interaction,
                        answers.getOrDefault(now.interaction, FIRST_OPTION),
                    )
                }

                else -> {
                    null
                }
            }
        }
        (title to pack).sessionClock().use { time ->
            time.advanceUntilIdle()
            time.watch()
            time.followNotices()
            for (input in journal) time.take(input)
            assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
        }
    }

    /** At this pace a line that is ready may have gone out by itself. */
    private fun SessionClock.take(input: Input) {
        if (input == Input.Send && director.state.value.director.ready == null) return
        perform(Intent.Play((input as? Input.Choose)?.submitted() ?: input))
        followNotices()
    }

    /** Where the question is a tool, the hand gives a target and no number. */
    private fun Input.Choose.submitted(): Input? {
        val question = pack.interactions[interaction].takeIf { it.present == Presentation.TOOL } ?: return null
        return Input.Submit(interaction, question.options[option].targets.first())
    }

    private companion object {
        const val FIRST = 1
        const val FIRST_OPTION = 0
    }
}
