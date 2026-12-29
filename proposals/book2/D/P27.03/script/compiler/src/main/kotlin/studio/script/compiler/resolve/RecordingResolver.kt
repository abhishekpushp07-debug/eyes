package studio.script.compiler.resolve

import studio.kernel.ThreadId
import studio.script.model.RecordingDef
import studio.script.model.SpeechProfile

/** One resolved episode path. Positions index original steps, including scene items. */
internal object RecordingResolver {
    sealed interface Step
    data object On : Step
    data class Context(val thread: ThreadId, val place: String) : Step
    data class Line(val text: String, val profile: SpeechProfile? = null) : Step
    data class Gap(val ms: Long) : Step
    data class Notice(val thread: ThreadId) : Step
    data class Off(val seconds: Int? = null) : Step
    data object Scene : Step

    data class Mark(val position: Int, val offsetMs: Long)
    data class SceneItem(val position: Int, val offRecord: Boolean)
    data class TimingInfo(val position: Int, val naturalMs: Long, val writtenMs: Long)
    data class Take(
        val definition: RecordingDef,
        val start: Int,
        val end: Int,
        val durationMs: Long,
        val marks: List<Mark>,
    )

    sealed interface Result
    data class Plans(val takes: List<Take>, val scene: List<SceneItem>, val information: List<TimingInfo>) : Result
    data class Invalid(val code: String, val position: Int) : Result

    fun resolve(steps: List<Step>): Result {
        val takes = mutableListOf<Take>()
        val scene = mutableListOf<SceneItem>()
        val information = mutableListOf<TimingInfo>()
        val marks = mutableListOf<Mark>()
        var start: Int? = null
        var context: Context? = null
        var offRecord = false
        var elapsed = 0L
        var spoken = false
        for ((position, step) in steps.withIndex()) {
            if (start == null && (step is Line || step is Notice)) {
                scene += SceneItem(position, offRecord)
                continue
            }
            val active = context
            when (step) {
                On -> {
                    if (start != null) return Invalid("SEMANTIC_RECORDING_OVERLAP", position)
                    start = position
                    elapsed = 0L
                    spoken = false
                    marks.clear()
                }
                is Context -> {
                    if (start == null) return Invalid("SEMANTIC_RECORDING_NO_START", position)
                    if (active != null) return Invalid("SEMANTIC_RECORDING_OVERLAP", position)
                    if (step.place.isBlank()) return Invalid("SEMANTIC_RECORDING_CONTEXT", position)
                    context = step
                    offRecord = false
                }
                is Line -> {
                    if (active == null) return Invalid("SEMANTIC_RECORDING_NO_CONTEXT", position)
                    val profile = step.profile ?: return Invalid("SEMANTIC_RECORDING_SPEECH", position)
                    if (step.text.isBlank()) return Invalid("SEMANTIC_RECORDING_SPEECH", position)
                    val pause = if (spoken) profile.answerPauseMs.toLong() else 0L
                    val duration = profile.durationMs(step.text)
                    if (Long.MAX_VALUE - elapsed < pause + duration) {
                        return Invalid("SEMANTIC_RECORDING_LENGTH", position)
                    }
                    marks += Mark(position, elapsed + pause)
                    elapsed += pause + duration
                    spoken = true
                }
                is Notice -> {
                    if (active == null || active.thread == step.thread) {
                        return Invalid("SEMANTIC_RECORDING_NOTICE", position)
                    }
                    marks += Mark(position, elapsed)
                }
                is Gap -> if (start != null) {
                    if (step.ms < 0 || Long.MAX_VALUE - elapsed < step.ms) {
                        return Invalid("SEMANTIC_RECORDING_LENGTH", position)
                    }
                    elapsed += step.ms
                }
                is Off -> {
                    val opening = start ?: return Invalid("SEMANTIC_RECORDING_NO_START", position)
                    if (active == null) return Invalid("SEMANTIC_RECORDING_NO_CONTEXT", position)
                    val duration = step.seconds?.times(1000L) ?: elapsed
                    if (duration < 0) return Invalid("SEMANTIC_RECORDING_LENGTH", position)
                    if (duration != elapsed) information += TimingInfo(position, elapsed, duration)
                    // Floor the exact ratio once. Long story gaps can overflow the intermediate product.
                    val adjusted = if (elapsed == 0L || duration == elapsed) marks.toList() else marks.map {
                        it.copy(offsetMs = (it.offsetMs.toBigInteger() * duration.toBigInteger() /
                            elapsed.toBigInteger()).toLong())
                    }
                    val definition = RecordingDef(active.thread, active.place, step.seconds)
                    takes += Take(definition, opening, position, duration, adjusted)
                    start = null
                    context = null
                    offRecord = true
                }
                Scene -> {
                    if (start != null) return Invalid("SEMANTIC_RECORDING_NEVER_STOPPED", start)
                    offRecord = false
                }
            }
        }
        if (start != null) return Invalid("SEMANTIC_RECORDING_NEVER_STOPPED", start)
        return Plans(takes, scene, information)
    }
}
