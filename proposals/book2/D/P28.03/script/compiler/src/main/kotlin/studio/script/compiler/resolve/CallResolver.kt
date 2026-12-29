package studio.script.compiler.resolve

import studio.script.model.SpeechProfile

/** One resolved episode path. Positions are zero-based indices into the supplied steps. */
internal object CallResolver {
    sealed interface Step
    data class Open(val contact: String, val incoming: Boolean) : Step
    data class Missed(val contact: String, val count: Int = 1) : Step
    data class Context(val contact: String, val oneToOne: Boolean) : Step
    data class Line(val speaker: String, val text: String, val profile: SpeechProfile) : Step
    data class End(val contact: String, val seconds: Int, val note: String? = null, val ordinal: Boolean = false) : Step
    data object Scene : Step

    enum class Kind { Missed, Dialing, Incoming, Connected }
    data class Spoken(val position: Int, val offsetMs: Long)
    data class CallPlan(
        val start: Int,
        val contact: String,
        val kind: Kind,
        val count: Int = 1,
        val end: Int? = null,
        val seconds: Int? = null,
        val note: String? = null,
        val lines: List<Spoken> = emptyList(),
    )

    sealed interface Result
    data class Plans(val calls: List<CallPlan>) : Result
    data class Invalid(val code: String, val position: Int) : Result

    fun resolve(steps: List<Step>): Result {
        val calls = mutableListOf<CallPlan>()
        var open: CallPlan? = null
        val speech = mutableListOf<Spoken>()
        var elapsed = 0L
        for ((position, step) in steps.withIndex()) {
            val active = open
            when (step) {
                is Open, is Missed -> {
                    if (active != null) return Invalid("SEMANTIC_CALL_OVERLAP", position)
                    if (step is Open) {
                        val kind = if (step.incoming) Kind.Incoming else Kind.Dialing
                        open = CallPlan(position, step.contact, kind)
                    } else if (step is Missed) {
                        if (step.count < 1) return Invalid("SEMANTIC_CALL_COUNT", position)
                        calls += CallPlan(position, step.contact, Kind.Missed, step.count)
                    }
                }
                is Context -> {
                    if (!step.oneToOne) return Invalid("SEMANTIC_CALL_THREAD", position)
                    if (active == null) return Invalid("SEMANTIC_CALL_NO_START", position)
                    if (active.contact != step.contact) return Invalid("SEMANTIC_CALL_CONTACT", position)
                    open = active.copy(kind = Kind.Connected)
                }
                is Line -> {
                    if (active?.kind != Kind.Connected) return Invalid("SEMANTIC_CALL_NO_CONTEXT", position)
                    val pause = if (speech.isEmpty()) 0L else step.profile.answerPauseMs.toLong()
                    val duration = step.profile.durationMs(step.text)
                    if (Long.MAX_VALUE - elapsed < pause + duration) return Invalid("SEMANTIC_CALL_LENGTH", position)
                    speech += Spoken(position, elapsed + pause)
                    elapsed += pause + duration
                }
                is End -> {
                    if (step.seconds < 0) return Invalid("SEMANTIC_CALL_LENGTH", position)
                    if (active == null && !step.ordinal) return Invalid("SEMANTIC_CALL_NO_START", position)
                    if (active != null && active.contact != step.contact) {
                        return Invalid("SEMANTIC_CALL_CONTACT", position)
                    }
                    calls += CallPlan(
                        active?.start ?: position, step.contact, Kind.Connected, end = position,
                        seconds = step.seconds, note = step.note, lines = speech.toList(),
                    )
                    open = null
                    speech.clear()
                    elapsed = 0L
                }
                Scene -> if (active != null) {
                    if (active.kind == Kind.Connected) return Invalid("SEMANTIC_CALL_NEVER_ENDED", active.start)
                    calls += active
                    open = null
                }
            }
        }
        open?.let {
            if (it.kind == Kind.Connected) return Invalid("SEMANTIC_CALL_NEVER_ENDED", it.start)
            calls += it
        }
        return Plans(calls)
    }
}
