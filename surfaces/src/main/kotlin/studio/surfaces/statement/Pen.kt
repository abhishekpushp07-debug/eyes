package studio.surfaces.statement

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.paper.Composition
import studio.engine.paper.StatementReader.Writing
import studio.engine.session.SessionState
import studio.engine.vm.Input

/** His name under a page, and the story as it stood when he wrote it there. */
internal class Signed(
    val answer: Input.Submit,
    frame: SessionState,
) {
    private val inputs = frame.playback to frame.committedInputs
    val time: String =
        frame.storyClock
            ?.clock
            ?.format()
            .orEmpty()

    /** Whether the story has taken it, or gone on without it. */
    fun over(now: SessionState): Boolean = now.playback to now.committedInputs != inputs
}

/** The pen stands over one line of the page. When a line is written, or left out, it goes to the next one that is still empty. */
@Stable
internal class Pen(
    val key: Any,
    private val writing: Writing,
    val name: String = "",
    private val keep: (Composition) -> Unit,
) {
    var page: Composition by mutableStateOf(writing.page)
        private set
    var open: Int? by mutableStateOf(after(page.lines.maxOfOrNull { it.place } ?: BEFORE))
        private set

    /** What the paper has asked him. A note goes away when what he writes answers it. */
    var asked: Set<String> by mutableStateOf(emptySet())
        private set
    var signed: Signed? by mutableStateOf(null)
        private set
    private val blank get() = page.places.all { it.standing == null }

    fun open(place: Int) {
        if (signed == null) open = place
    }

    fun reach() {
        open = null
    }

    fun sign(signed: Signed) {
        this.signed = signed
    }

    /** The paper says what it misses, all of it at once, and the topmost line it means lies open. */
    fun refused() {
        asked = page.missing.mapTo(mutableSetOf()) { it.why } + if (blank) setOf(BLANK) else emptySet()
        open = page.missing.mapNotNull { it.place }.minOrNull() ?: page.places.indices.firstOrNull()
    }

    private fun notes(blankly: String): PersistentMap<Int, String> {
        val whole = StatementSheet.NOWHERE
        val asks = page.missing.filter { it.why in asked }.groupBy({ it.place ?: whole }, { it.why })
        val empty = if (blank && BLANK in asked && asks.isEmpty()) mapOf(whole to listOf(blankly)) else emptyMap()
        return (asks + empty).mapValues { (_, why) -> why.joinToString("\n") }.toPersistentMap()
    }

    fun write(clause: Int) = put(page.write(clause))

    /** Leaves the open line out. What stands on it is taken back first. */
    fun none() {
        open?.let { put(page.takeBack(it)) }
    }

    private fun put(next: Composition) {
        val place = open ?: return
        if (next !== page) {
            page = next
            keep(next)
        }
        open = after(place)
    }

    private fun after(place: Int): Int? {
        val touched = page.lines.mapTo(mutableSetOf()) { it.place }
        return page.places.indices.firstOrNull { it > place && it !in touched }
    }

    fun sheet(blankly: String = ""): StatementSheet {
        val lines = page.lines.groupBy({ it.place }, { PageLine(it.text, it.struck) })
        return StatementSheet(
            writing.form?.title.orEmpty(),
            page.places.indices
                .map { lines[it].orEmpty().toPersistentList() }
                .toPersistentList(),
            open,
            writing.form
                ?.head
                .orEmpty()
                .toPersistentList(),
            writing.form
                ?.foot
                .orEmpty()
                .toPersistentList(),
            notes(blankly),
        )
    }

    fun choice(place: Int): PlaceChoice =
        page.places[place].let { at ->
            PlaceChoice(
                place,
                at.sentences.map { Pencilled(it.clause, it.text, it.clause == at.standing) }.toPersistentList(),
            )
        }

    private companion object {
        const val BEFORE = -1
        const val BLANK = ""
    }
}
