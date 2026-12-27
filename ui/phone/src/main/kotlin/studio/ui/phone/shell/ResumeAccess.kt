package studio.ui.phone.shell

import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner

/** Capture current with the action. Even a pause and return between frames must retire it. */
internal class ResumeAccess(
    private val lifecycle: Lifecycle,
) : RememberObserver,
    DefaultLifecycleObserver {
    private class Visit : () -> Boolean {
        var active = true

        override fun invoke() = active
    }

    private var visit by mutableStateOf(
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) Visit() else null,
    )
    val current: () -> Boolean get() = visit ?: { false }

    override fun onRemembered() = lifecycle.addObserver(this)

    override fun onForgotten() {
        lifecycle.removeObserver(this)
        retire()
    }

    override fun onAbandoned() = retire()

    override fun onResume(owner: LifecycleOwner) {
        if (visit == null) visit = Visit()
    }

    override fun onPause(owner: LifecycleOwner) = retire()

    private fun retire() {
        visit?.active = false
        visit = null
    }
}
