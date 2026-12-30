package studio.ui.phone.shell

import kotlin.properties.Delegates
import studio.kernel.ThreadId

// JVM substitutes only for storage, Compose state and the reader's focus hook.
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
