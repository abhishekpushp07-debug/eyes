package studio.script.model.guidance

/** Text-free projection of the question. The compiler maps the bound IR to these closed categories. */
data class Interaction(
    val kind: Kind,
    val forms: Set<Form> = emptySet(),
    val staging: Set<Stage> = emptySet()
) {
    enum class Kind { Reply, Dialog, Action, Proof, Search, Clock, Compare, Cross, DayPage }
    enum class Form {
        Written, Message, Event, DocumentLine, LogRow, File, Pin, Hotspot, Time, Pair, Phrase,
        SetOf, Nothing, Details, ControlTarget, Sequence
    }
    enum class Stage { Deadline, PlaceChoice, Loupe, Lists, Case, Stream }
}
