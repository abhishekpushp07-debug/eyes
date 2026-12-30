package studio.surfaces.statement

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay
import studio.engine.paper.Composition
import studio.engine.paper.StatementReader
import studio.engine.paper.StatementReader.Writing
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.script.model.story.Statement
import studio.surfaces.hearing.END
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** A statement he writes himself, line by line. [fallback] draws the question where the pack has no form for it. */
public class StatementPlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
    override val kind: String = "statement",
) : SurfacePlugin {
    private val reader = StatementReader(session)
    private var pen: Pen? = null

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val state by session.state.collectAsState()
        val writing = remember(state) { reader.open(state)?.takeIf { it.kind == Statement.Kind.STATEMENT } }
        if (writing == null) fallback.Surface(request, host) else statement(penFor(state, writing))
    }

    /** The page is his from the first touch on: the engine keeps every line, and he never waits for it. */
    private fun penFor(
        state: SessionState,
        writing: Writing,
    ): Pen {
        val key = state.playback to writing.ask
        return pen?.takeIf { it.key == key }
            ?: Pen(key, writing) { session.intent(Intent.Write(state.playback, writing.ask, it)) }.also { pen = it }
    }
}

@Composable
private fun statement(pen: Pen) {
    val open = pen.open
    val sheet = remember(pen.page, open) { pen.sheet() }
    val choice = remember(pen.page, open) { open?.let(pen::choice) }
    val acts = remember(pen) { StatementActs(pen::open, pen::write, pen::none) }
    statementDesk(sheet, choice, rememberReady(open), acts)
}

/** The next sentences come when the line is written. A finger that taps twice does not write two lines. */
@Composable
private fun rememberReady(place: Int?): Boolean {
    val ready = remember(place) { mutableStateOf(false) }
    LaunchedEffect(place) {
        delay(WRITING_MS.toLong())
        ready.value = true
    }
    return ready.value
}

/** What he can do with the page. */
@Immutable
internal class StatementActs(
    val open: (place: Int) -> Unit = {},
    val write: (clause: Int) -> Unit = {},
    val none: () -> Unit = {},
)

/** The paper, and on its lower edge the slip with what could stand on the open line. */
@Composable
internal fun statementDesk(
    sheet: StatementSheet,
    choice: PlaceChoice?,
    ready: Boolean,
    acts: StatementActs,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val most = maxHeight * SLIP
    Column {
        statementPage(sheet, acts.open, Modifier.weight(END))
        if (choice != null) placeChooser(choice, ready, acts, Modifier.heightIn(max = most))
    }
}

/** The pen stands over one line of the page. When a line is written, or left out, it goes to the next one that is still empty. */
@Stable
internal class Pen(
    val key: Any,
    private val writing: Writing,
    private val keep: (Composition) -> Unit,
) {
    var page: Composition by mutableStateOf(writing.page)
        private set
    var open: Int? by mutableStateOf(after(page.lines.maxOfOrNull { it.place } ?: BEFORE))
        private set

    fun open(place: Int) {
        open = place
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

    fun sheet(): StatementSheet {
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
    }
}

/** The page stays the greater part of what he sees, however many sentences there are. */
private const val SLIP = 0.5f
