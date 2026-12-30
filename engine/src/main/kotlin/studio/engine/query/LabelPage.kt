package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.SessionState
import studio.kernel.ContactId
import studio.kernel.Fold
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.FileDef

/** The lines of [file] as they are written. Null for a paper that is no register, and for one that this pack does not have. */
internal fun SessionState.page(
    file: FileDef,
    before: Set<ContactId> = emptySet(),
): Ledgers.Page? {
    val table = view.pack?.register(file) ?: return null
    val rows = table.rows.map { listOf(it.text) + it.cells }
    val strangers = strangers(before)
    val hands = rows.flatten().mapNotNull { strangers[Fold.normalize(it)] }.distinct()
    val cells =
        rows.map { row ->
            row.map { words ->
                val hand = hands.indexOf(strangers[Fold.normalize(words)])
                if (hand < FIRST) Ledgers.Cell(words) else Ledgers.Cell(null, hand)
            }
        }
    val hours = table.rows.map { it.time }.from(file.details.date)
    val lines = hours.zip(cells) { at, line -> Ledgers.Line(at, line.toPersistentList()) }
    return Ledgers.Page(table.columns.toPersistentList(), lines.toPersistentList())
}

/** All whom he has not met, by their names. If a stranger is called like a friend, he reads the friend. */
private fun SessionState.strangers(before: Set<ContactId>): Map<String, ContactId> {
    val met = before + metAnywhere()
    val (strangers, others) =
        view.raw.cast.contacts
            .partition { it.kind == ContactKind.PERSON && it.id !in met }
    val known = others.flatMap { it.names() }.toSet()
    return strangers.flatMap { person -> (person.names() - known).map { it to person.id } }.toMap()
}

private fun Contact.names(): Set<String> = (aliases + name).map(Fold::normalize).toSet()

private const val FIRST = 0
