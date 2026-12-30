package studio.surfaces.statement

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import studio.engine.paper.StatementReader
import studio.engine.paper.StatementReader.Signing
import studio.engine.paper.StatementReader.Writing
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ir.Target
import studio.script.model.story.Statement
import studio.surfaces.hearing.END
import studio.surfaces.hearing.runsOut
import studio.ui.kit.Studio
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PageBackHandler

/** A statement he writes himself, line by line, and signs. [fallback] draws the question where the pack has no form for it. */
public class StatementPlugin(
    private val session: TitleSession,
    private val cast: Cast,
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
        // What he signed stays before him until the phone takes the page away.
        val his = if (writing == null) signedFor(state, request) else penFor(state, writing)
        if (his == null) return fallback.Surface(request, host)
        val latest by rememberUpdatedState(host)
        val called = LocalGlass.current?.called == true
        LaunchedEffect(his, his.signed, called) {
            val signed = his.signed?.takeUnless { called } ?: return@LaunchedEffect
            // Nobody speaks into his signature. A clock does not wait for that.
            if (!session.state.value.director.runsOut) delay(STILL_MS)
            while (!signed.over(session.state.value)) {
                // The story may be in the middle of something. His name is not lost by that.
                if (session.state.value.decisionContext != null) latest.submit(signed.answer.target)
                delay(UNHEARD_MS)
            }
        }
        // Another page has another line to hold. A finger that signed the last one has not touched this one.
        key(his) { statement(his) { sign(his) } }
        // Whoever signs and goes has given it: with Back, into the settings, or with the phone in his pocket.
        PageBackHandler(his.signed?.over(state) == false) { his.signed?.let { latest.submit(it.answer.target) } }
        LifecycleResumeEffect(his) { onPauseOrDispose { giveNow(his) } }
    }

    private fun signedFor(
        state: SessionState,
        request: SurfaceRequest,
    ): Pen? = pen?.takeIf { it.key == state.playback to request.interaction.index && it.signed?.over(state) == true }

    /** Past the page, which nobody may see any more. Android ends only what it has paused before, and then his name is in the save. */
    private fun giveNow(his: Pen) {
        val now = session.state.value
        his.signed?.takeUnless { it.over(now) }?.let { session.playFrom(now, it.answer) { _, _ -> } }
    }

    /** Against the story as it stands now, whatever it has told since the page was laid down. */
    private fun sign(his: Pen) {
        val now = session.state.value
        var answer: Input.Submit? = null
        when (reader.sign(now, his.page) { answer = it }) {
            Signing.SENT -> answer?.let { his.sign(Signed(it, now)) }
            Signing.MISSING, Signing.EMPTY -> his.refused()
            Signing.STALE -> Unit
        }
    }

    /** The page is his from the first touch on: the engine keeps every line, and he never waits for it. */
    private fun penFor(
        state: SessionState,
        writing: Writing,
    ): Pen {
        val key = state.playback to writing.ask
        // A page that was pushed back is dry: what he changes on it now is struck.
        return pen?.takeIf { it.key == key && it.signed?.over(state) != true } ?: Pen(key, writing, signer(writing)) {
            session.intent(Intent.Write(state.playback, writing.ask, it))
        }.also { pen = it }
    }

    private fun signer(writing: Writing): String {
        val by = writing.form?.by
        val him = cast.contacts.firstOrNull { if (by == null) it.kind == ContactKind.ME else it.id == by }
        return him?.name.orEmpty()
    }
}

@Composable
private fun statement(
    pen: Pen,
    sign: () -> Unit,
) {
    val open = pen.open
    val blank = Studio.lexicon.text(EMPTY)
    val sheet = remember(pen.page, open, pen.asked, blank) { pen.sheet(blank) }
    val choice = remember(pen.page, open) { open?.let(pen::choice) }
    val acts = remember(pen) { StatementActs(pen::open, pen::write, pen::none, pen::reach) { sign() } }
    statementDesk(sheet, choice, rememberReady(open), acts, Signature(pen.name, open == null, pen.signed?.time))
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
    /** The pen goes to the signature, though lines may still be empty. */
    val reach: () -> Unit = {},
    val sign: () -> Unit = {},
)

/** The paper, and on its lower edge the slip with what could stand on the open line. */
@Composable
internal fun statementDesk(
    sheet: StatementSheet,
    choice: PlaceChoice?,
    ready: Boolean,
    acts: StatementActs,
    signature: Signature? = null,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val most = maxHeight * SLIP
    val look = statementLook()
    Column {
        statementPage(sheet, acts.open, Modifier.weight(END)) {
            signature?.let { signatureLine(it, look, acts.reach, acts.sign) }
        }
        if (choice != null) placeChooser(choice, ready, acts, Modifier.heightIn(max = most))
    }
}

private const val EMPTY = "statement.empty"

/** So long the page lies still under his name before anybody speaks, and after that he is heard again if nobody was listening. */
private const val STILL_MS = 1_200L
private const val UNHEARD_MS = 1_000L

/** The page stays the greater part of what he sees, however many sentences there are. */
private const val SLIP = 0.5f
