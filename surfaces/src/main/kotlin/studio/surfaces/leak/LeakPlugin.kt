package studio.surfaces.leak

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.query.Ledgers
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadKind
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.maskedNumber
import studio.ui.phone.shell.LocalAnswerMiss

/** "Those are your words. Who had them from you?" Without a sentence that came back the question stays a list. */
public class LeakPlugin(
    private val session: TitleSession,
    private val title: TitlePack,
    private val fallback: SurfacePlugin,
) : SurfacePlugin {
    override val kind: String = "leak"
    private val desk = LeakDesk()

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame = session.state.collectAsState().value
        val question = request.interaction
        // The page stays as it was while it closes, although the question is already gone.
        val asked = remember(session, question) { Ledgers.leak(frame)?.takeIf { it.question == question.index } }
        if (asked == null || asked.mine.isEmpty()) {
            fallback.Surface(request, host)
            return
        }
        var laid by rememberSaveable(question.index) { mutableStateOf<Int?>(null) }
        val state = remember(asked) { desk.open(asked, laid) }
        LaunchedEffect(state.under) { laid = state.under?.seq }
        val page = remember(asked) { frame.page(asked, title.cast, question.prompt) }
        val missed = LocalAnswerMiss.current
        leakSheet(page, state) { answer ->
            session.routeAnswer(session.state.value, answer, missed) { host.submit(it.target) }
        }
    }
}

/** A sentence or a message as it stood on the phone: with whom, and at which minute. */
internal data class LeakLine(
    val name: String,
    val minute: String,
    val words: String,
) {
    val head: String get() = "$name  $minute"
}

/** All that the sheet shows. The names and minutes are those of the chats, the faces stand in the order of the title. */
@Stable
internal class LeakPage(
    val question: Int,
    val prompt: String,
    val came: LeakLine,
    val mine: ImmutableMap<Ledgers.Version, LeakLine>,
    val faces: ImmutableList<Contact>,
) {
    fun mine(message: Ledgers.Version): Input.Submit = Input.Submit(question, message.on, message.seq)

    fun face(person: ContactId): Input.Submit = Input.Submit(question, ContactTarget(person))
}

private fun SessionState.page(
    leak: Ledgers.Leak,
    cast: Cast,
    prompt: String,
): LeakPage {
    val came = leak.came
    val speaker =
        cast.contacts
            .find { it.id == came.from }
            ?.name
            .orEmpty()
    val people = leak.faces.mapNotNull { face -> cast.contacts.find { it.id == face } }
    return LeakPage(
        leak.question,
        prompt,
        LeakLine(speaker, minute(came.on, came.seq), came.words),
        leak.mine.associateWith { LeakLine(cast.above(it.on), minute(it.on, it.seq), it.words) }.toPersistentMap(),
        people.toPersistentList(),
    )
}

private fun SessionState.minute(
    thread: ThreadId?,
    seq: Int,
): String {
    val rows = view.items(thread?.let(OpContext::InThread) ?: OpContext.InScene)
    return rows
        .find { it.seq == seq }
        ?.at
        ?.clock
        ?.toString()
        .orEmpty()
}

/** The name above that conversation. */
private fun Cast.above(thread: ThreadId): String {
    val chat = threads.find { it.id == thread } ?: return ""
    return if (chat.kind == ThreadKind.UNKNOWN_NUMBER) maskedNumber(chat.title) else chat.title
}
