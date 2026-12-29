package studio.script.model.guidance

import java.util.IdentityHashMap

/** Text-free projection of the question. The compiler maps the bound IR to these closed categories. */
data class Interaction(
    val kind: Kind,
    val forms: Set<Form> = emptySet(),
    val staging: Set<Stage> = emptySet(),
    val memberForms: Set<Form> = emptySet()
) {
    enum class Kind { Reply, Dialog, Action, Proof, Search, Clock, Compare, Cross, DayPage }
    enum class Form {
        Written, Message, Event, DocumentLine, LogRow, File, Pin, Hotspot, Time, Pair, Phrase,
        SetOf, Nothing, Details, ControlTarget, Sequence
    }
    enum class Stage { Deadline, PlaceChoice, Loupe, Lists, Case, Stream }

    /** Bound target tree without text, member IDs or a correctness flag. */
    interface Target {
        val form: Form
        val parts: List<Target>
    }

    constructor(kind: Kind, options: List<Target>, staging: Set<Stage> = emptySet()) : this(
        kind, options.mapTo(mutableSetOf()) { it.form }, staging,
        buildSet {
            val pending = ArrayDeque(options)
            val seen = IdentityHashMap<Target, Boolean>()
            while (pending.isNotEmpty()) {
                val target = pending.removeLast()
                if (seen.put(target, true) != null) continue
                for (part in target.parts) {
                    add(part.form)
                    pending.addLast(part)
                }
            }
        }
    )
}
