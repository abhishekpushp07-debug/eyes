package androidx.compose.runtime

annotation class Immutable
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.TYPE)
annotation class Composable
class State<T>(var value: T)
fun <T> mutableStateOf(value: T) = State(value)
fun <T> State<T>.collectAsState() = this

val effects = mutableListOf<() -> Unit>()
fun SideEffect(effect: () -> Unit) { effects.add(effect) }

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
