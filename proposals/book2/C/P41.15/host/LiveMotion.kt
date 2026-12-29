package studio.ui.phone.motion

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.platform.a11y.SystemComfort
import studio.platform.a11y.effective
import studio.platform.a11y.observe
import studio.platform.settings.ReduceMotion
import studio.platform.settings.SettingsStore

/** Retain with the opening on its serial dispatcher. Detaching a view keeps the observer alive. */
internal class LiveMotion(private val scope: CoroutineScope) {
    private val stream = StillMode.Stream()
    private var watch: Job? = null

    fun mount(settings: SettingsStore, phone: SystemComfort): StillMode.Stream.Host {
        watch?.cancel()
        watch = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            phone.observe(settings, ReduceMotion).collect { reduced ->
                if (reduced && currentCoroutineContext().isActive) stream.veto()
            }
        }
        return stream.replace {
            val saved = settings.get(ReduceMotion)
            phone.reported.value.effective(ReduceMotion, saved)
        }
    }
}
