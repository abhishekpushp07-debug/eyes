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

/** One day as a folded sheet. Folded it shows only the [line] that weighs most. */
@Immutable
internal data class Sheet(
    val day: CaseFile.Day,
    val today: Boolean,
    val unfolded: Boolean,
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
    private var file = CaseFile()
    private var open: PersistentList<CaseFile.Question>? = null
    private var face: ContactId? = null

    val page: StateFlow<Tonight> = shown.asStateFlow()

    /** He comes in. What the story owes him is read once now. */
    fun enter() {
        open = null
    }

    fun show(next: CaseFile) {
        file = next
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

    private fun lay() {
        val today = file.days.lastOrNull()?.date
        val days = file.days.filter { face == null || face in it.people }
        shown.value =
            Tonight(
                open
                    .orEmpty()
                    .takeIf { face == null }
                    .orEmpty()
                    .toPersistentList(),
                days
                    .map { Sheet(it, it.date == today, unfolded[it.date] == true) }
                    .asReversed()
                    .toPersistentList(),
                file.people,
                face,
            )
    }

    private companion object {
        const val OPEN_LINES = 3
    }
}
