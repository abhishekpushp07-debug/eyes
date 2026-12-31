package studio.ui.phone.examine

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import studio.engine.director.DirectorMode
import studio.engine.phone.Examination
import studio.engine.phone.custody
import studio.engine.phone.endExamination
import studio.engine.phone.examination
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.layout.safeTop
import studio.ui.phone.shell.PageBackHandler

/**
 * Around the whole phone. A phone that nobody examines is drawn as it is. [phone] keeps its place in both cases.
 * [cast] is everybody under the writer's name: the tape is not part of the phone, so it does not call anybody as this phone
 * has saved him.
 */
@Composable
public fun examinedPhone(
    session: TitleSession,
    title: TitlePack,
    cast: Cast = title.cast,
    phone: @Composable () -> Unit,
) {
    val visits = remember(session, title) { session.examinations(title) }
    val visit by visits.collectAsState(remember(visits) { session.examinationNow(title) })
    val gate =
        remember(session, visit?.exam, visit?.since) {
            visit?.let { shown ->
                ExamGate(shown, { session.state.value.covered }) {
                    session.intent(Intent.Look(session.state.value.playback, it))
                }
            }
        }
    val owner = visit?.shut(title)
    val shut = remember(session, owner) { owner?.let { ShutPhone(session, title, it) } }
    CompositionLocalProvider(LocalExamGate provides gate, LocalShutPhone provides shut) {
        tapedPhone(session, title, visit, visit?.face(title, cast), phone)
    }
    val shown = visit
    if (gate != null && shown != null) {
        SideEffect { gate.over = shown.over }
        openChat(session, gate) { !shown.locked && cast.isRead(it) }
        if (shown.over) phoneTaken(session, title, gate)
    }
}

/** The strip lies on top, so the phone below starts lower. Its page covers the phone and hides nothing of the strip. */
@Composable
private fun tapedPhone(
    session: TitleSession,
    title: TitlePack,
    visit: Examination?,
    face: StripFace?,
    phone: @Composable () -> Unit,
) {
    var page by remember(visit?.exam) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        if (face != null) examStrip(face, { page = !page }, Modifier.safeTop())
        Box(if (visit == null) Modifier.weight(FILL) else Modifier.weight(FILL).consumeWindowInsets(top())) {
            phone()
            if (face != null && page) {
                PageBackHandler { page = false }
                val opened = remember(visit) { session.opened(title) }
                custodyPage(face, opened.map { it.row(Studio.lexicon) }, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun top(): WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)

/** Nobody opens a call, and nothing of it is there to be read: it costs no minutes, and the page under it stays open. */
private fun Cast.isRead(thread: ThreadId): Boolean = threads.any { it.id == thread && it.kind != ThreadKind.CALL }

/** A conversation is on the screen when the phone has its focus there, whichever way led to it. */
@Composable
private fun openChat(
    session: TitleSession,
    gate: ExamGate,
    opens: (ThreadId) -> Boolean,
) {
    val places = remember(session) { session.state.map { it.director.focus }.distinctUntilChanged() }
    val place by places.collectAsState(session.state.value.director.focus)
    val chat = (place as? OpContext.InThread)?.takeIf { opens(it.id) }?.let { Target.Thread(it.id) } ?: return
    DisposableEffect(gate, chat) {
        gate.show(chat)
        onDispose { gate.leave(chat) }
    }
}

/** Whoever still reads may finish. Then there is a moment for the strip, and the story takes the phone back. */
@Composable
private fun phoneTaken(
    session: TitleSession,
    title: TitlePack,
    gate: ExamGate,
) {
    val away = remember(session) { session.state.map { it.covered }.distinctUntilChanged() }
    val covered by away.collectAsState(session.state.value.covered)
    if (covered || (gate.reading && !gate.refused)) return
    LaunchedEffect(session, gate, gate.refused) {
        if (!gate.refused) delay(MOMENT_MS)
        session.state.collect { session.endExamination(it, title) }
    }
}

/**
 * The page is not drawn and he has not left it: he is away or in the settings, the recap of a long absence lies over it, or
 * somebody rings and talks to him.
 */
private val SessionState.covered: Boolean
    get() =
        director.mode == DirectorMode.PAUSED || call != CallState.Idle || restoredRecap != null ||
            director.recap?.page == true

/** For the first frame, which must not draw a shut phone open. An overtaken state is no answer, so it asks again. */
private fun TitleSession.examinationNow(title: TitlePack): Examination? {
    while (true) {
        val frame = state.value
        val visit = examination(frame, title)
        if (state.value === frame) return visit
    }
}

/** A frame that was overtaken while it was read says nothing. The next one is already on its way. */
private fun TitleSession.examinations(title: TitlePack): Flow<Examination?> =
    state
        .transform { frame ->
            val visit = examination(frame, title)
            if (state.value === frame) emit(visit)
        }.distinctUntilChanged()

private fun Examination.shut(title: TitlePack): Device? =
    if (locked) PhonesTable.TABLE.of(title)?.device(exam.phone) else null

/** What is written on the bag. Without a note the phone is called by its owner. */
private fun Examination.face(
    title: TitlePack,
    cast: Cast,
): StripFace {
    val owner =
        PhonesTable.TABLE
            .of(title)
            ?.device(exam.phone)
            ?.owner
    return StripFace(exam.note ?: cast.nameOf(owner).orEmpty(), left, exam.cost, cast.nameOf(exam.custodian))
}

private fun Cast.nameOf(contact: ContactId?): String? = contacts.firstOrNull { it.id == contact }?.name

/** The page belongs to the frame on the screen. One that was overtaken while it was read is read again. */
private fun TitleSession.opened(title: TitlePack): List<Examination.Line> {
    while (true) {
        val frame = state.value
        val lines = custody(frame, title)
        if (state.value === frame) return lines
    }
}

/** A picture without a name goes by its day, as in the gallery. A wrong code is said without its digits. */
private fun Examination.Line.row(words: Lexicon): CustodyRow {
    val picture = listOfNotNull(words.text(P58Words.PHOTO), taken?.date?.format()).joinToString()
    return CustodyRow(at.clock.format(), name ?: picture.takeIf { kind == Examination.Line.Kind.PICTURE })
}

private const val FILL = 1f
private const val MOMENT_MS = 1_500L
