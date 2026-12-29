package studio.apps.calls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.CallLog
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.pack.TitlePack
import studio.script.model.words.P64Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.AppPluginHost

private const val HUNG = "ui.pin"
private const val TAKEN_DOWN = "soft"
private const val REFUSED = "reject"

/** A [call] that can be read again, from the log or from its pin. [at] is a line of this episode. */
@Composable
internal fun keptCallScreen(
    owner: TitleSession,
    host: AppPluginHost,
    call: CallLog.Entry,
    at: Int? = null,
) {
    val thread = call.kept ?: return
    val title = host.title
    val lines by produceState<List<KeptLine>?>(
        null,
        owner,
        call,
    ) { value = call.words(owner.history(thread), title.me) }
    val tonight = remember(owner, call) { owner.state.map { it.takesPins(call) }.distinctUntilChanged() }
    val open by tonight.collectAsState(false)
    val pins by host.session.pins.collectAsState(null)
    var full by remember(pins) { mutableStateOf(false) }
    val said = lines ?: return
    val marks =
        remember(said, open, pins) {
            val board = pins.takeIf { open } ?: return@remember emptyMap()
            said.associate { it.seq to host.session.mark(board, PlayerPin(thread, it.seq, call.episode)) }
        }
    val page = KeptPage(title.nameOf(call), host.lex.about(call), said, marks, full)
    CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
        keptCall(page, at, { full = !host.hang(thread, it.seq, marks[it.seq]) }, host.nav::back)
    }
}

/** The pins of an old night are on the board already. Only the running one takes new ones. */
private fun SessionState.takesPins(call: CallLog.Entry): Boolean =
    status == SessionStatus.PLAYING && episode.episode == call.episode

/** What a phone writes above a call that it kept: what it is and how long, and when it was. */
private fun Lexicon.about(call: CallLog.Entry): List<String> {
    val length = call.seconds?.let { " · ${clock(it)}" }.orEmpty()
    return listOfNotNull(text(P64Words.KEPT) + length, call.at?.let { "${it.date.format()} · ${it.clock.format()}" })
}

private val TitlePack.me get() = cast.contacts.single { it.kind == ContactKind.ME }.id

private fun TitlePack.nameOf(call: CallLog.Entry): String {
    val contact = cast.contacts.firstOrNull { it.id == call.contact } ?: return call.who
    return caller(contact).contact.name
}

private fun Selectors.mark(
    pins: Pins,
    line: PlayerPin,
): Mark =
    when {
        line in pins.saved -> Mark.Mine

        pins.held.any { id ->
            pinOrigin(id)?.let { it.thread == line.thread && it.seq == line.seq } == true
        } -> Mark.Story

        else -> Mark.None
    }

/** One tap hangs a line up, the next takes it down again. False when the board has no room. */
private fun AppPluginHost.hang(
    thread: ThreadId,
    seq: Int,
    mark: Mark?,
): Boolean {
    val offer = session.matchingOffer(thread, seq)
    val input =
        when {
            mark == Mark.Mine -> Input.DropPin(thread, seq)
            mark != Mark.None -> return true
            offer != null -> Input.PinIt(offer)
            session.canSavePin() -> Input.SavePin(thread, seq)
            else -> null
        }
    cue(
        if (input == null) {
            REFUSED
        } else if (mark == Mark.Mine) {
            TAKEN_DOWN
        } else {
            HUNG
        },
    )
    input?.let { intent(Intent.Play(it)) }
    return input != null
}
