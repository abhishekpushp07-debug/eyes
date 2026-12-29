package studio.apps.chat.composer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.ReplyPublication

/** JVM owner. Registration replays the current state synchronously, after the first render. */
internal class Lifecycle(var currentState: State = State.RESUMED) {
    enum class State { STARTED, RESUMED }
    enum class Event { ON_START, ON_RESUME, ON_PAUSE }

    private val observers = mutableSetOf<LifecycleEventObserver>()
    val count get() = observers.size

    fun addObserver(observer: LifecycleEventObserver) {
        check(observers.add(observer))
        observer.changed(this, Event.ON_START)
        if (currentState == State.RESUMED) observer.changed(this, Event.ON_RESUME)
    }

    fun removeObserver(observer: LifecycleEventObserver) = check(observers.remove(observer))

    fun emit(event: Event) {
        currentState = if (event == Event.ON_RESUME) State.RESUMED else State.STARTED
        observers.toList().forEach { it.changed(this, event) }
    }
}

internal fun interface LifecycleEventObserver {
    fun changed(owner: Lifecycle, event: Lifecycle.Event)
}

internal object SystemClock {
    fun uptimeMillis() = 0L
}

/** Execute the patched registration with keyed remembers and one deferred disposable effect. */
internal class ReplyMount(var lifecycle: Lifecycle = Lifecycle()) {
    val LocalLifecycleOwner get() = this
    val current get() = this
    private val ui = CoroutineScope(Dispatchers.Unconfined)
    private val slots = mutableMapOf<Int, Pair<List<Any?>, Any?>>()
    private var cursor = 0
    private var effectKeys: List<Any?>? = null
    private var attach: (() -> Unit)? = null
    private var detach: (() -> Unit)? = null

    fun rememberCoroutineScope() = ui
    var delayCollection = false
    lateinit var observedFrame: SessionState
    lateinit var observedDeadline: ReplyPublication
    private val queued = mutableMapOf<StateFlow<*>, () -> Unit>()

    fun takeDelivery(flow: StateFlow<*>) = checkNotNull(queued.remove(flow))
    fun deliver(flow: StateFlow<*>) = takeDelivery(flow).invoke()

    // A new keyed collection starts from the flow's current value even while updates are queued.
    fun <T> StateFlow<T>.collectAsState(): StateFlow<T> {
        val observed = remember(collectionKeys) { MutableStateFlow(value) }
        val captured = value
        if (delayCollection) queued[this] = { observed.value = captured } else observed.value = captured
        return observed
    }

    private var collectionKeys = emptyList<Any?>()

    fun <T> key(vararg keys: Any?, read: () -> T): T {
        val previous = collectionKeys
        collectionKeys = keys.toList()
        return try {
            read()
        } finally {
            collectionKeys = previous
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> remember(vararg keys: Any?, create: () -> T): T {
        val index = cursor++
        val saved = slots[index]
        if (saved != null && saved.first == keys.toList()) return saved.second as T
        return create().also { slots[index] = keys.toList() to it }
    }

    fun DisposableEffect(vararg keys: Any?, effect: () -> () -> Unit) {
        if (keys.toList() == effectKeys) return
        attach = {
            detach?.invoke()
            effectKeys = keys.toList()
            detach = effect()
        }
    }

    fun onDispose(block: () -> Unit) = block

    class Sender(val playback: ChatPlayback)

    fun render(playback: ChatPlayback): SessionControls {
        cursor = 0
        val controls = rememberSessionControls(playback, playback.deadline)
        observe(playback, controls)
        attach?.invoke()
        attach = null
        return controls
    }

    fun dispose() {
        detach?.invoke()
        detach = null
        effectKeys = null
        slots.clear()
        queued.clear()
    }
}
