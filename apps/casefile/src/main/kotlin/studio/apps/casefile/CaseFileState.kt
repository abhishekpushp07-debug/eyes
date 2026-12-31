package studio.apps.casefile

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.kernel.ContactId
import studio.kernel.StoryDate

/** One day as a folded sheet. Folded it shows only the [line] that weighs most. [night] is whom he suspected when it closed. */
@Immutable
internal data class Sheet(
    val day: CaseFile.Day,
    val today: Boolean,
    val unfolded: Boolean,
    val night: CaseFile.Suspicion? = null,
) {
    val key: String get() = day.date.format()
    val line: CaseFile.Moment? get() = day.moments.maxByOrNull { weight.indexOf(it.kind) }

    private companion object {
        val weight =
            listOf(MomentKind.FOUND, MomentKind.SEALED, MomentKind.DECIDED, MomentKind.PROVED, MomentKind.OPENED)
    }
}

/** The first page of the case file, newest day first. With a [face] only the days with that person are left. */
@Immutable
internal data class Tonight(
    val open: PersistentList<CaseFile.Question> = persistentListOf(),
    val sheets: PersistentList<Sheet> = persistentListOf(),
    val people: PersistentList<CaseFile.Person> = persistentListOf(),
    val face: ContactId? = null,
)

/** Where he reads: a row by its name, because rows come in above it. */
internal data class Place(
    val key: String,
    val offset: Int,
)

/**
 * What he unfolded, whom he chose and where he read. It lives as long as the installation, so leaving the app and coming
 * back changes nothing. A new reveal never moves what he reads: days are only ever added above or below, a day that lay
 * open stays open, and what is [Tonight.open] is taken when he comes in.
 */
internal class CaseFileState {
    private val shown = MutableStateFlow(Tonight())
    private val unfolded = mutableMapOf<StoryDate, Boolean>()
    private val places = mutableMapOf<ContactId?, Place>()
    private val whole = MutableStateFlow(CaseFile())
    private val leaves = mutableListOf<Leaf>()
    private val top = MutableStateFlow<Leaf?>(null)
    private var open: PersistentList<CaseFile.Question>? = null
    private var face: ContactId? = null
    private var today: StoryDate? = null

    val page: StateFlow<Tonight> = shown.asStateFlow()
    val file: StateFlow<CaseFile> = whole.asStateFlow()

    /** The page that lies on top, or null for the first one. */
    val leaf: StateFlow<Leaf?> = top.asStateFlow()

    /** He comes in. What the story owes him is read once now. */
    fun enter() {
        open = null
    }

    /** What he holds on [day], the day that the phone shows. */
    fun show(
        next: CaseFile,
        day: StoryDate?,
    ) {
        whole.value = next
        today = day
        leaves.retainAll(next::has)
        // One person alone has no face at the edge either, and without it nothing brings the other days back.
        if (next.people.size == ALONE || next.people.none { it.contact == face }) face = null
        top.value = leaves.lastOrNull()
        if (open == null) open = next.open.take(OPEN_LINES).toPersistentList()
        next.days.lastOrNull()?.let { unfolded.putIfAbsent(it.date, true) }
        lay()
    }

    fun fold(day: StoryDate) {
        unfolded[day] = unfolded[day] != true
        lay()
    }

    /** A second tap on the same face brings all days back, and with them the place he left. */
    fun choose(person: ContactId) {
        face = person.takeIf { it != face }
        lay()
    }

    /** Kept under the [face] that was chosen when he read there. */
    fun read(
        face: ContactId?,
        place: Place,
    ) {
        places[face] = place
    }

    fun place(): Place? = places[face]

    /** A page that already lies below is not laid twice: he goes back to it. */
    fun turn(leaf: Leaf) {
        val known = leaves.indexOf(leaf)
        if (known < FIRST) leaves.add(leaf) else leaves.subList(known.inc(), leaves.size).clear()
        top.value = leaf
    }

    fun back() {
        leaves.removeLastOrNull()
        top.value = leaves.lastOrNull()
    }

    /** From a line of the search to the day on which it was said. */
    fun day(date: StoryDate) {
        leaves.clear()
        top.value = null
        face = null
        unfolded[date] = true
        places[face] = Place(date.format(), FIRST)
        lay()
    }

    private fun lay() {
        val file = whole.value
        val days = file.days.filter { face == null || face in it.people }
        val nights = file.suspected.associateBy { it.date }
        shown.value =
            Tonight(
                open
                    .orEmpty()
                    .takeIf { face == null }
                    .orEmpty()
                    .toPersistentList(),
                days
                    .map { Sheet(it, it.date == today, unfolded[it.date] == true, nights[it.date]) }
                    .asReversed()
                    .toPersistentList(),
                file.people,
                face,
            )
    }

    private companion object {
        const val OPEN_LINES = 3
        const val FIRST = 0
        const val ALONE = 1
    }
}
