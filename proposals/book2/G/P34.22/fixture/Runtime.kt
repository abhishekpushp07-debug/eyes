package androidx.compose.runtime

annotation class Immutable
annotation class Composable
class State<T>(var value: T)
fun <T> mutableStateOf(value: T) = State(value)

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
