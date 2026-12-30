package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.Context
import studio.script.model.ir.Body
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op

/**
 * A pin names the message it was cut from, and the phone looks for it by chat, time and first words. When it can never find
 * one, the pin leads nowhere, and the same message kept by the player does not count for it. The story plays all the same,
 * so this is a warning.
 */
internal object PinSourceCheck : SeasonCheck {
    private const val NO_TIME =
        "The phone finds the message of a pin only with its time: message(chat, 21:04, \"first words\")."
    private const val NO_LINE =
        "No message up to this episode has this chat, this time and these first words, so the pin leads to none."

    /** The same form as the phone reads. */
    private val form = Regex("""message\(\s*([^,]+),\s*([^,]+),\s*"(.+)"\s*\)""")

    /** Words in a chat. Without [at] they take the time of the story, and without [text] they are a picture or a voice. */
    private class Shown(
        val thread: ThreadId?,
        val at: StoryInstant?,
        val text: String?,
    )

    override fun check(input: SeasonInput): List<Problem> {
        val shown by lazy { input.episodes.associate { it.pack.header.episode to it.shown(input) } }
        val old by lazy { input.old() }
        return input.tree.episodes.flatMap { episode ->
            val pins =
                episode.bindings.overrides.file
                    ?.blocks("pin")
                    .orEmpty()
            pins.mapNotNull { pin ->
                pin.fault { old + shown.filterKeys { it <= episode.number }.values.flatten() }
            }
        }
    }

    /** What a source asks for: a chat, a time of day or a date, and how the message begins. */
    private class Wanted(
        private val chat: String,
        private val clock: StoryClock?,
        private val date: StoryDate?,
        start: String,
    ) {
        private val start = Fold.normalize(start)
        val timed = clock != null || date != null
        val dated = clock == null

        fun fits(shown: Shown): Boolean =
            shown.thread?.value == chat && (shown.at == null || fits(shown.at)) &&
                (shown.text == null || Fold.normalize(shown.text).startsWith(start))

        private fun fits(at: StoryInstant) = if (dated) at.date == date else at.clock == clock
    }

    private fun wanted(source: String): Wanted? {
        val (chat, time, start) = form.matchEntire(source)?.destructured ?: return null
        val clock = StoryClock.parse(time.trim()).getOrNull()
        return Wanted(chat.trim(), clock, StoryDate.parse(time.trim()).getOrNull(), start).takeIf { it.timed }
    }

    private fun BindingBlock.fault(shown: () -> List<Shown>): Problem? {
        val source = this["source"]?.takeIf { it.startsWith("message(") } ?: return null
        val wanted = wanted(source) ?: return lost(NO_TIME)
        // Such a pin carries the old message itself. Its binding is held against those words.
        if (wanted.dated && this["grant"] == GrantMode.MANUAL.name.lowercase()) return null
        return if (shown().any(wanted::fits)) null else lost(NO_LINE)
    }

    private fun BindingBlock.lost(message: String) =
        Problem(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, Severity.WARNING, message, ref)

    private fun LoweredEpisode.shown(input: SeasonInput): List<Shown> =
        pack.ops.flatMapIndexed { pc, op ->
            val thread = (input.tree.resolved.contexts[sources.refs[pc]] as? Context.InThread)?.id
            val answers = (op as? Op.Ask)?.let { pack.interactions[it.interaction].options }.orEmpty()
            (listOf(op) + answers.flatMap { it.outcome })
                .filterIsInstance<Op.Say>()
                .map { Shown(thread, it.at, it.body.start()) }
        }

    private fun Body.start(): String? =
        when (this) {
            is Body.Text -> text
            is Body.Doc -> name
            is Body.Forward -> what
            is Body.Media -> null
        }

    /** What stood in the chats before the first evening. */
    private fun SeasonInput.old(): List<Shown> {
        if (source.seeds == null) return emptyList()
        val history = SeedBinding.compileTitle(source, listOf(tree)).getOrNull() ?: return emptyList()
        return history.entries.map { Shown(it.thread, it.at, it.text) }
    }
}
