package studio.ui.phone.shell

import kotlin.properties.Delegates
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.ThreadId

// Platform substitutions only for the isolated JVM check. The shell and navigation logic come from the host.
internal typealias PersistentList<T> = List<T>
internal fun <T> persistentListOf(vararg values: T) = values.toList()
internal fun <T> List<T>.adding(value: T) = this + value
internal fun <T> List<T>.removingAt(index: Int) = toMutableList().apply { removeAt(index) }
internal fun <T> List<T>.toPersistentList() = toList()
internal fun <T> mutableStateOf(value: T) = Delegates.observable(value) { _, _, _ -> }
internal class DerivedState<T>(private val read: () -> T) {
    val value get() = read()
}
internal fun <T> derivedStateOf(read: () -> T) = DerivedState(read)
internal class HistoryPlace {
    val beforeFocus: ((ThreadId?) -> Unit)? = null
}

internal enum class SessionStatus { PLAYING, STOPPED }
internal enum class DirectorMode { PLAYING, WAITING_FOCUS }
internal sealed interface OpContext {
    data class InThread(val id: ThreadId) : OpContext
    data class InApp(val app: AppId) : OpContext
}
internal typealias Ctx = OpContext
internal data class Scene(val place: PlaceId)
internal data class Notice(val context: Ctx, val seq: Long?, val sender: String?)
internal data class DirectorState(
    val locked: Boolean,
    val scene: Scene? = null,
    val mode: DirectorMode = DirectorMode.PLAYING,
    val focus: Ctx? = null,
    val notices: List<Notice> = emptyList(),
)
internal data class SessionState(
    val director: DirectorState,
    val playback: Long = 1,
    val status: SessionStatus = SessionStatus.PLAYING,
)
internal class Intent {
    data class Focus(val context: Ctx?)
}
internal class TitleSession(var value: SessionState) {
    val state get() = this
    val intents = mutableListOf<Intent.Focus>()
    fun intent(focus: Intent.Focus) {
        intents.add(focus)
    }
}
