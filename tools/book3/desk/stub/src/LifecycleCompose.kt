package androidx.lifecycle.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

/** Newer than the desk's lifecycle: an owner that follows its parent and never goes above [maxLifecycle]. */
@Composable
fun rememberLifecycleOwner(maxLifecycle: Lifecycle.State = Lifecycle.State.RESUMED, parent: LifecycleOwner = LocalLifecycleOwner.current): LifecycleOwner {
    val owner = remember(parent, maxLifecycle) { Capped(maxLifecycle) }
    DisposableEffect(parent, owner) {
        val watch = LifecycleEventObserver { source, _ -> owner.follow(source.lifecycle.currentState) }
        parent.lifecycle.addObserver(watch)
        onDispose {
            parent.lifecycle.removeObserver(watch)
            owner.follow(Lifecycle.State.DESTROYED)
        }
    }
    return owner
}

private class Capped(private val most: Lifecycle.State) : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this)

    fun follow(state: Lifecycle.State) {
        val next = minOf(state, most)
        if (next != Lifecycle.State.DESTROYED || lifecycle.currentState != Lifecycle.State.INITIALIZED) lifecycle.currentState = next
    }
}
