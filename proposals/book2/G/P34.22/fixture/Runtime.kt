package androidx.compose.runtime

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

annotation class Immutable
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.TYPE)
annotation class Composable
class State<T>(var value: T)
fun <T> mutableStateOf(value: T) = State(value)
fun <T> State<T>.collectAsState() = this

// One remembered value at the renderer host call site. Tests drive disposal separately.
private var remembered: Pair<List<Any?>, Any>? = null
@Suppress("UNCHECKED_CAST")
fun <T : Any> remember(vararg keys: Any?, calculation: () -> T): T {
    val current = remembered
    if (current != null && current.first == keys.toList()) return current.second as T
    return calculation().also { remembered = keys.toList() to it }
}

val effects = mutableListOf<() -> Unit>()
fun LaunchedEffect(vararg keys: Any?, block: suspend CoroutineScope.() -> Unit) {
    effects.add { runBlocking(block = block) }
}

class Effect {
    lateinit var dispose: () -> Unit
    fun onDispose(block: () -> Unit) { dispose = block }
}

lateinit var owner: Any
lateinit var release: () -> Unit
fun DisposableEffect(key: Any, block: Effect.() -> Unit) {
    owner = key
    release = Effect().apply(block).dispose
}

fun key(value: Any, block: () -> Unit) {
    check(value === owner)
    block()
}

val wheelKeys = mutableListOf<List<Any?>>()
fun key(vararg values: Any?, block: () -> Unit) {
    wheelKeys.add(values.toList())
    block()
}

fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsState() = State(value)
