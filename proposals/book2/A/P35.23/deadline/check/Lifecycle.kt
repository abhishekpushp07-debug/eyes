package studio.ui.phone.shell

import kotlin.properties.Delegates

// JVM stand-ins for the imports of the pinned ResumeAccess. Drive one observer synchronously.
internal fun <T> mutableStateOf(value: T) = Delegates.observable(value) { _, _, _ -> }
internal interface RememberObserver {
    fun onRemembered()
    fun onForgotten()
    fun onAbandoned()
}
internal typealias LifecycleOwner = Unit
internal interface DefaultLifecycleObserver {
    fun onResume(owner: LifecycleOwner)
    fun onPause(owner: LifecycleOwner)
}
internal class Lifecycle {
    enum class State {
        PAUSED, RESUMED;
        fun isAtLeast(other: State) = this >= other
    }
    var currentState = State.RESUMED
        private set
    private var observer: DefaultLifecycleObserver? = null
    fun addObserver(value: DefaultLifecycleObserver) {
        check(observer == null)
        observer = value
    }
    fun removeObserver(value: DefaultLifecycleObserver) {
        if (value === observer) observer = null
    }
    fun cycle() {
        currentState = State.PAUSED
        observer?.onPause(Unit)
        currentState = State.RESUMED
        observer?.onResume(Unit)
    }
}
