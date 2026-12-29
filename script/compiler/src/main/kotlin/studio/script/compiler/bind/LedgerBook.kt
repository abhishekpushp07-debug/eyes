package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.SourceRef
import studio.script.model.story.Held

/** `book/ledger.toml` as the writer wrote it: lines of the script, not yet ops, and papers, not yet read. */
internal class LedgerBook(
    val facts: List<Fact>,
    val told: List<Line>,
    val acts: List<Line>,
    val papers: List<Paper>,
    val holds: List<Hold>,
) {
    /** [words] and [lie] stay on the writer's desk. A pack holds the id alone. */
    data class Fact(
        val id: FactId,
        val words: String,
        val lie: Boolean,
        val ref: SourceRef,
    )

    /** [people] only where the line itself does not say who heard it or who acts. */
    data class Line(
        val fact: FactId,
        val at: SeasonPoint,
        val people: Set<ContactId>?,
        val ref: SourceRef,
    )

    /** A thing goes through hands, a place lies under eyes. */
    data class Subject(
        val eyes: Boolean,
        val name: String,
    )

    /** A register of the title that is its own ledger: every line of it is a hand on the thing or an eye on the place. */
    @Suppress("LongParameterList")
    data class Paper(
        val file: AssetId,
        val subject: Subject,
        val who: Who,
        val end: End,
        /** Lines that say what did not happen. */
        val forged: Set<Int>,
        /** One page can be true in one world and lie in another. */
        val given: FlagExpr?,
        val ref: SourceRef,
    )

    /** What no paper of the title shows. */
    data class Hold(
        val subject: Subject,
        val row: Held,
        val ref: SourceRef,
    )

    sealed interface Who {
        data class Always(
            val person: ContactId,
        ) : Who

        data class In(
            val column: Int,
        ) : Who
    }

    sealed interface End {
        data class In(
            val column: Int,
        ) : End

        data class After(
            val minutes: Int,
        ) : End
    }

    companion object {
        /** The words of a register line. Its cells are columns 1, 2 and on. */
        const val TEXT = 0
    }
}
