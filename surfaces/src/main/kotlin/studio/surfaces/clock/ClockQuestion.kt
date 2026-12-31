package studio.surfaces.clock

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.Registry
import studio.kernel.StoryInstant
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.surfaces.tool.ToolControls
import studio.ui.phone.plugin.SurfaceHost

/** These capabilities must be authorized by the binding, never inferred from answer values. */
internal data class ClockAnswers(
    val rows: Boolean = false,
    val intervals: Boolean = false,
)

internal class ClockRequest(
    val session: TitleSession,
    val host: SurfaceHost<Target>,
    val source: ClockSource? = null,
    val answers: ClockAnswers = ClockAnswers(),
) {
    val frame = session.state.value
}

@Immutable
internal data class ClockDot(
    val statement: Int,
    val at: StoryInstant,
)

internal typealias ClockRenderer = suspend (ClockRequest) -> ClockQuestion?

internal fun Registry.Builder<String, ClockRenderer>.registerClock() {
    register(CLOCK, ClockQuestion.Companion::open)
}

/** One presentation, tied to the exact reveal and playback for which the phone mounted its host. */
internal class ClockQuestion private constructor(
    private val request: ClockRequest,
    initial: SessionState,
    private val artifact: ClockArtifact?,
    private val prompt: InteractionView,
) {
    private val controls =
        ToolControls(request.session, initial, request.host) { target ->
            if (target is Target.Time) {
                request.answers.intervals
            } else {
                request.answers.rows && artifact?.statements?.any { it.row == target } == true
            }
        }
    private val points = artifact?.statements.orEmpty().points()
    private val model = ClockModel(points.associateWith { it.at.epochMinute })
    private var selection = ClockSurface(model)
    private val representable = points.fitsClock(artifact?.register == true)
    val dots: PersistentList<ClockDot> get() = if (live()) points else persistentListOf()
    val statements: PersistentList<ClockStatement>
        get() = artifact?.statements?.takeIf { live() } ?: persistentListOf()
    val question: InteractionView? get() = prompt.takeIf { live() }
    val start: ClockDot? get() = selection.start?.takeIf { live() }
    val intervals: Boolean get() = request.answers.intervals && representable && live()

    /** A deduction uses the conversation's read-only page. Row and time questions keep their named controls. */
    fun groupPage(): VisibleInfo? =
        artifact?.info?.takeIf { !request.answers.rows && !request.answers.intervals && live() }

    fun rowAllowed(index: Int): Boolean = request.answers.rows && statements.getOrNull(index)?.row != null

    fun row(index: Int): Boolean {
        if (!request.answers.rows) return false
        val target = statements.getOrNull(index)?.row ?: return false
        controls.submit(target)
        return true
    }

    fun choose(position: Int): Boolean {
        val option = question?.options?.getOrNull(position) ?: return false
        if (option.tried) return false
        controls.choose(position)
        return true
    }

    fun selectStart(dot: ClockDot): Boolean = intervals && selection.begin(dot)

    fun selectEnd(dot: ClockDot): Boolean = intervals && start != dot && selection.finish(dot, ::submit)

    fun tap(dot: ClockDot): Boolean {
        if (!intervals) return false
        val first = selection.start
        if (dot != first && (first == null || model.interval(first, dot) != null)) return selection.tap(dot, ::submit)
        selection = ClockSurface(model)
        // Farther than a day from the first one: this one is the first now.
        if (dot != first) selection.begin(dot)
        return true
    }

    fun drag(
        first: ClockDot,
        last: ClockDot,
    ): Boolean {
        if (first == last || !intervals || model.interval(first, last) == null) return false
        return selection.begin(first) && selection.finish(last, ::submit)
    }

    private fun submit(range: LongRange) {
        val from = StoryInstant(range.first).clock
        val to = StoryInstant(range.last).clock
        controls.submit(Target.Time(from, to))
    }

    fun close() {
        controls.close()
    }

    private fun live(): Boolean = controls.current() && artifact?.visible?.invoke() != false

    companion object {
        suspend fun open(request: ClockRequest): ClockQuestion? {
            val state = request.frame
            if (state !== request.session.state.value || !state.ready()) return null
            val prompt = state.interaction ?: return null
            if (prompt.present != Presentation.TOOL || prompt.tool != CLOCK) return null
            val artifact = request.source?.read(request.session)
            return ClockQuestion(request, state, artifact, prompt).takeIf { it.live() }
        }
    }
}

private fun List<ClockStatement>.points(): PersistentList<ClockDot> =
    flatMapIndexed { index, row ->
        listOfNotNull(row.at, row.until).distinct().map { ClockDot(index, it) }
    }.toPersistentList()

/**
 * Target.Time has no date. Never fold a day or a longer span into a shorter interval. A register may be longer, and there
 * the model asks it of each stretch.
 */
private fun List<ClockDot>.fitsClock(register: Boolean): Boolean =
    size >= PAIR && (register || maxOf { it.at } - minOf { it.at } < DAY)

private fun SessionState.ready() =
    status == SessionStatus.PLAYING && director.mode == DirectorMode.IDLE &&
        !director.locked && director.gate == null

private const val CLOCK = "clock"
private const val DAY = 1_440L
private const val PAIR = 2
