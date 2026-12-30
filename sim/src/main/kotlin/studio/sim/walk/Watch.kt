package studio.sim.walk

import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.sim.POLL_MS
import studio.sim.countWords
import studio.sim.readable

/** Writes down what a session shows while its clock runs, and what it waits for. */
internal class Watch(
    plan: WalkPlan,
    private val session: TitleSession,
) {
    private val pack = plan.pack
    private val places =
        plan.title.cast.threads
            .map { OpContext.InThread(it.id) } +
            plan.title.manifest.apps
                .map { OpContext.InApp(it.id) } + OpContext.InScene
    private val stretches = mutableListOf<Stretch>()
    private val shown = mutableListOf<Shown>()
    private val known = mutableSetOf<Any>()
    private var rows = NONE
    private var now = START

    fun around(advance: (Long) -> Unit): (Long) -> Unit =
        { ms ->
            advance(ms)
            now += ms
            note()
        }

    fun answered(input: Input) = turn(asked(input))

    fun stretches(): List<Stretch> {
        turn(null)
        return stretches
    }

    private fun turn(asked: Asked?) {
        stretches += Stretch(shown.toList(), now, asked)
        shown.clear()
        now = START
    }

    private fun note() {
        val view = session.state.value.view
        if (view.revealed <= rows) return
        val fresh = places.flatMap(view::items).filter { it.seq in rows.inc()..view.revealed }
        for (item in fresh.sortedBy { it.seq }) {
            val from = if (item is Item.Narration) shown.lastOrNull()?.at ?: START else now
            shown += Shown(from, now, item.words(), item.soundMs())
        }
        rows = view.revealed
    }

    private fun asked(input: Input): Asked {
        val state = session.state.value
        val question = input.question ?: state.interaction?.index?.takeIf { input is Input.Act }
        val (words, seconds) =
            when {
                input is Input.Fill -> pack.pages[input.page].let { it.words() to it.blanks() * BLANK }
                question != null -> pack.interactions[question].let { it.words() to it.thinking() }
                else -> NONE to HAND
            }
        val first = known.add(question ?: input)
        // The screen says how long he had when the question came. Whoever answers with the last tick is too late.
        val last = state.director.deadline?.let { it.remainingMs - POLL_MS }
        return Asked(if (first) words else NONE, seconds * SECOND, last)
    }
}

private val Input.question: Int?
    get() =
        when (this) {
            is Input.Choose -> interaction
            is Input.Present -> interaction
            is Input.Submit -> interaction
            is Input.Timeout -> interaction
            else -> null
        }

private fun Item.words(): Int =
    when (this) {
        is Item.Bubble -> body.words()
        is Item.Narration -> beats.sumOf(::countWords)
        is Item.Pill -> event.fields.values.sumOf(::countWords)
        is Item.PlayerAction -> countWords(label)
        is Item.CardEarned -> countWords(text)
        else -> NONE
    }

/** A sound is heard and not read. A glance at a picture takes as long as a short line. */
private fun Body.words(): Int =
    when {
        this !is Body.Media -> countWords(readable())
        seconds != null -> NONE
        else -> GLANCE + countWords(caption)
    }

private fun Item.soundMs(): Long = (((this as? Item.Bubble)?.body as? Body.Media)?.seconds ?: NONE) * SECOND

/** The labels of a tool stay hidden, so only its prompt is read. */
private fun InteractionDef.words(): Int {
    val labels =
        if (present == Presentation.TOOL ||
            present == Presentation.PROOF
        ) {
            emptyList()
        } else {
            options.map { it.label }
        }
    return countWords(prompt) + labels.sumOf(::countWords)
}

private fun InteractionDef.thinking(): Int = THINKING[tool ?: present.name] ?: TOOL

private fun PageDef.words(): Int =
    lines.flatten().filterIsInstance<PagePart.Text>().sumOf { countWords(it.text) } + bank.sumOf(::countWords)

private fun PageDef.blanks(): Int = lines.flatten().count { it is PagePart.Blank }

/**
 * Seconds the usual reader thinks before he answers, for each kind of question. Nobody has measured them: they wait for the
 * first players that somebody watches, and are changed here and nowhere else.
 */
@Suppress("MagicNumber") // The table itself.
private val THINKING =
    mapOf(
        "REPLY" to 4,
        "DIALOG" to 4,
        "ACTION" to 4,
        "CARD" to 8,
        "PROOF" to 20,
        "search" to 25,
        "clock" to 30,
        "compare" to 30,
        "timeline" to 75,
        "chain" to 75,
        "leak" to 75,
        "case" to 120,
    )

private const val TOOL = 45
private const val NONE = 0
private const val START = 0L
private const val BLANK = 10
private const val HAND = 1
private const val GLANCE = 10
private const val SECOND = 1_000L
