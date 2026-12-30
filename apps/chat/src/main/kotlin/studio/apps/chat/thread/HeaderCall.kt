package studio.apps.chat.thread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import studio.apps.chat.ChatHost
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.words.P64Words
import studio.ui.phone.call.LocalCalling

/** The receiver in the header, while it can be used. */
internal class HeaderCall(
    val label: String,
    val place: () -> Unit,
)

/** Null: the receiver rests in its place, and says that nobody can be called now. */
internal val LocalHeaderCall = compositionLocalOf<HeaderCall?> { null }

private val direct = setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)

/** In a conversation of two the receiver calls the other one. [name] is what the header shows, a number stays masked. */
@Composable
internal fun ChatHost.callTo(
    thread: ThreadDef,
    name: String,
): HeaderCall? {
    if (thread.kind !in direct) return null
    val people = title.cast.contacts.filter { it.id in thread.members && it.kind != ContactKind.ME }
    val place = people.singleOrNull()?.let { LocalCalling.current(it.id) } ?: return null
    return HeaderCall(lex.text(P64Words.CALL_NOW, "name" to name), place)
}
