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
import studio.engine.phone.Examination
import studio.engine.phone.endExamination
import studio.engine.phone.examination
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.layout.safeTop
import studio.ui.phone.shell.PageBackHandler

/** Around the whole phone. A phone that nobody examines is drawn as it is. [phone] keeps its place in both cases. */
@Composable
public fun examinedPhone(
    session: TitleSession,
    title: TitlePack,
    phone: @Composable () -> Unit,
) {
    val visits = remember(session, title) { session.examinations(title) }
    val visit by visits.collectAsState(session.examination(session.state.value, title))
    val gate =
        remember(session, visit?.exam, visit?.since) {
            if (visit == null) null else ExamGate { session.intent(Intent.Look(session.state.value.playback, it)) }
        }
    CompositionLocalProvider(LocalExamGate provides gate) {
        tapedPhone(visit, title, phone)
    }
    val shown = visit
    if (gate != null && shown != null) {
        SideEffect { gate.over = shown.over }
        openChat(session, gate, shown.locked)
        if (shown.over) phoneTaken(session, title, gate)
    }
}

/** The strip lies on top, so the phone below starts lower. Its page covers the phone and hides nothing of the strip. */
@Composable
private fun tapedPhone(
    visit: Examination?,
    title: TitlePack,
    phone: @Composable () -> Unit,
) {
    var page by remember(visit?.exam) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        if (visit != null) {
            examStrip(
                StripFace(visit.note(title), visit.left, visit.over),
                { page = !page },
                Modifier.safeTop(),
            )
        }
        Box(if (visit == null) Modifier.weight(FILL) else Modifier.weight(FILL).consumeWindowInsets(top())) {
            phone()
            if (visit != null && page) {
                PageBackHandler { page = false }
                custodyPage(visit.rows(title, Studio.lexicon), Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun top(): WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)

/** A conversation is on the screen when the phone has its focus there, whichever way led to it. */
@Composable
private fun openChat(
    session: TitleSession,
    gate: ExamGate,
    locked: Boolean,
) {
    val places = remember(session) { session.state.map { it.director.focus }.distinctUntilChanged() }
    val place by places.collectAsState(session.state.value.director.focus)
    val chat = (place as? OpContext.InThread)?.takeIf { !locked }?.let { Target.Thread(it.id) } ?: return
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
    if (gate.reading && !gate.refused) return
    LaunchedEffect(session, gate, gate.refused) {
        if (!gate.refused) delay(MOMENT_MS)
        session.state.collect { session.endExamination(it, title) }
    }
}

/** A frame that was overtaken while it was read says nothing. The next one is already on its way. */
private fun TitleSession.examinations(title: TitlePack): Flow<Examination?> =
    state
        .transform { frame ->
            val visit = examination(frame, title)
            if (state.value === frame) emit(visit)
        }.distinctUntilChanged()

/** What is written on the bag. Without a note the phone is called by its owner. */
private fun Examination.note(title: TitlePack): String {
    val owner =
        PhonesTable.TABLE
            .of(title)
            ?.device(exam.phone)
            ?.owner
    return exam.note ?: title.cast.contacts
        .firstOrNull { it.id == owner }
        ?.name
        .orEmpty()
}

private fun Examination.rows(
    title: TitlePack,
    words: Lexicon,
): List<CustodyRow> =
    looks.map { look ->
        val name =
            when (val thing = look.target) {
                is Target.Thread -> {
                    title.cast.threads
                        .firstOrNull { it.id == thing.id }
                        ?.title
                }

                is Target.File -> {
                    title.files
                        ?.files
                        ?.firstOrNull { it.id == thing.id }
                        ?.details
                        ?.name
                        ?: words.text(P58Words.PHOTO)
                }

                else -> {
                    null
                }
            }
        CustodyRow(look.at.clock.format(), name)
    }

private const val FILL = 1f
private const val MOMENT_MS = 1_500L
