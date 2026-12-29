// Host-only storage for CompareAnswer. Snapshot observation requires the Android checks.
package androidx.compose.runtime

interface State<T> {
    val value: T
}

class MutableState<T>(override var value: T) : State<T>

fun referentialEqualityPolicy() = Unit
fun <T> mutableStateOf(value: T, policy: Unit) = MutableState(value)
