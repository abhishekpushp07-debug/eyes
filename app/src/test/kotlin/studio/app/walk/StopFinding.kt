package studio.app.walk

import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.robolectric.RuntimeEnvironment
import studio.app.FrameApp
import studio.app.SlicePlayer
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.script.model.Words
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target
import studio.sim.walk.WalkPlan
import studio.ui.testkit.audit.JourneyAudit

/**
 * What is wrong on the glass where a player has to decide: a button without a name, too small a target or one under another,
 * words that are cut off or hard to read, two answers that read the same, a word in a language that nobody chose. Each is
 * told once, by its place, never with a word of the story.
 */
@OptIn(ExperimentalCoroutinesApi::class) // The clock of the test, by which the phone knows what he can have read.
internal class StopFinding(
    private val player: SlicePlayer,
    private val glass: Glass,
    private val words: Lexicon,
    scale: Float = USUAL,
) : AtStop {
    private val stages = mutableSetOf<String>()
    private val audit = JourneyAudit(stages, scale)
    private val more = mutableListOf<String>()
    private var colours = emptyMap<String, String>()
    private var dark = true

    /** What the phone says without being told a language, where the chosen one says something else. */
    private val foreign: Map<String, String> =
        Words
            .of(null)
            .snapshot()
            .filter { (key, usual) -> usual.length >= WORD && words.snapshot()[key] != usual }
            .entries
            .associate { (key, usual) -> usual to key }
            .minus(words.snapshot().values.toSet())

    override fun stop(
        plan: WalkPlan,
        answer: Int,
    ) {
        standStill()
        colours = plan.title.manifest.phone.tokens
        dark = plan.title.manifest.phone.dark
        val stage = "e${plan.pack.header.episode}-${answer.inc()}"
        val question = player.state.interaction
        look(stage, question)
        val asked = question?.let { plan.pack.interactions[it.index] } ?: return
        asked.misbound().forEach { more += "$stage: answer $it is bound to another time than the one in its words" }
    }

    /**
     * What slides in belongs to nobody yet. The sheet of a question rises when he can have read what came before it, and in
     * the frame in which it covers the page the glass is empty. A glass that stays empty or never rests is a finding.
     */
    private fun standStill() {
        val clock = (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler
        glass.pause(maxOf(player.state.director.readUntilMs - clock.currentTime, NOTHING) + ARRIVED)
        var before = emptyList<Seen>()
        var still = ONE
        repeat(PATIENT) {
            glass.pause(FRAME)
            val now = glass.shown
            still = if (now.isNotEmpty() && now == before) still.inc() else ONE
            if (still == RESTS) return
            before = now
        }
        throw Lost("The page of the question ${if (before.isEmpty()) "stays empty" else "never stands still"}")
    }

    fun look(
        stage: String,
        question: InteractionView? = null,
    ) {
        stages += stage
        audit.observe(stage, player.root, dark)
        val same =
            question
                ?.options
                .orEmpty()
                .groupBy { it.label }
                .values
                .filter { it.size > ONE }
        val faint = question?.options.orEmpty().filter { !it.tried && it.isFaint() }
        faint.forEach { more += "$stage: answer ${it.index.inc()} cannot be read" }
        same.forEach { rows -> more += "$stage: answers ${rows.map { it.index.inc() }} read the same" }
        val keys = glass.shown.flatMap(Seen::words).mapNotNullTo(sortedSetOf()) { foreign[it.trim()] }
        keys.forEach { more += "$stage: \"$it\" is not in the language that the player chose" }
    }

    /** The answer lies on the glass, and its words have nearly the colour of what they stand on. */
    private fun OptionView.isFaint(): Boolean =
        glass.shown.firstOrNull { it.says(label) && Can.PRESS in it.can }?.let { glass.ink(it.bounds) < READABLE } ==
            true

    /** One line for each finding, in the order of the stops. */
    fun found(): List<String> {
        val seen = runCatching { audit.verify(colours) }.exceptionOrNull()
        return (more + seen?.message?.lines().orEmpty()).map(::sentence).distinct()
    }

    private fun sentence(line: String): String {
        val (mark, said) = SAID.entries.firstOrNull { (mark, _) -> mark in line } ?: return line
        return line.replace(mark, ": $said")
    }

    private companion object {
        const val USUAL = 1f
        const val READABLE = 3f
        const val ARRIVED = 480L
        const val NOTHING = 0L
        const val PATIENT = 250
        const val RESTS = 6
        const val ONE = 1

        /** Shorter ones are the same in many languages. */
        const val WORD = 4

        val SAID =
            mapOf(
                " target" to "too small to touch",
                " label" to "a button without a name",
                " image" to "a picture without a name",
                " clipped" to "words that are cut off",
                " contrast" to "words that are hard to read",
                " overlaps " to "covers another thing that can be pressed, ",
            )
    }
}

/**
 * The answers whose words name one time and whose binding another, counted from one. The engine takes them all the same: who
 * presses the words is right, and who points at that time on a clock is wrong.
 */
internal fun InteractionDef.misbound(): List<Int> =
    options.withIndex().mapNotNull { (index, option) ->
        val said = CLOCK.findAll(option.label).mapNotNull { StoryClock.parse(it.value).getOrNull() }.toList()
        val bound = option.targets.filterIsInstance<Target.Time>()
        index.inc().takeIf { said.isNotEmpty() && bound.isNotEmpty() && bound.none { time -> said.any(time::holds) } }
    }

/** A span may run over midnight. */
private fun Target.Time.holds(time: StoryClock): Boolean {
    val minute = time.minuteOfDay
    val (first, last) = from.minuteOfDay to to.minuteOfDay
    return if (first <= last) minute in first..last else minute >= first || minute <= last
}

private val CLOCK = Regex("""\b[0-9]{1,2}[:.][0-9]{2}\b""")
