@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.lifecycle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The few types of androidx.lifecycle that Compose for the desktop and our sources name. Everything is always resumed. */
abstract class Lifecycle {
    abstract val currentState: State

    val currentStateFlow: StateFlow<State>
        get() = MutableStateFlow(currentState)

    abstract fun addObserver(observer: LifecycleObserver)

    abstract fun removeObserver(observer: LifecycleObserver)

    enum class State {
        DESTROYED,
        INITIALIZED,
        CREATED,
        STARTED,
        RESUMED,
        ;

        fun isAtLeast(state: State): Boolean = this >= state
    }

    enum class Event {
        ON_CREATE,
        ON_START,
        ON_RESUME,
        ON_PAUSE,
        ON_STOP,
        ON_DESTROY,
        ON_ANY,
        ;

        val targetState: State
            get() =
                when (this) {
                    ON_CREATE, ON_STOP -> State.CREATED
                    ON_START, ON_PAUSE -> State.STARTED
                    ON_RESUME -> State.RESUMED
                    else -> State.DESTROYED
                }
    }
}

interface LifecycleObserver

interface LifecycleOwner {
    val lifecycle: Lifecycle
}

fun interface LifecycleEventObserver : LifecycleObserver {
    fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event)
}

interface DefaultLifecycleObserver : LifecycleObserver {
    fun onResume(owner: LifecycleOwner) = Unit

    fun onPause(owner: LifecycleOwner) = Unit

    fun onStop(owner: LifecycleOwner) = Unit
}

object Resumed : LifecycleOwner {
    override val lifecycle: Lifecycle =
        object : Lifecycle() {
            override val currentState = State.RESUMED

            override fun addObserver(observer: LifecycleObserver) = Unit

            override fun removeObserver(observer: LifecycleObserver) = Unit
        }
}

val LifecycleOwner.lifecycleScope: CoroutineScope get() = CoroutineScope(Dispatchers.Unconfined)

suspend fun Lifecycle.repeatOnLifecycle(state: Lifecycle.State, block: suspend CoroutineScope.() -> Unit) = coroutineScope { block() }

suspend fun LifecycleOwner.repeatOnLifecycle(state: Lifecycle.State, block: suspend CoroutineScope.() -> Unit) = coroutineScope { block() }
