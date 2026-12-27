package studio.apps.files

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal fun ComposeView.verifyActionAfterPause(
    writes: List<*>,
    action: () -> () -> Boolean,
) {
    val retained = action()
    val lifecycle = (context as ComponentActivity).lifecycle as LifecycleRegistry
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    assertFalse(retained())
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    assertFalse(retained())
    val fresh = action()
    assertFalse(retained())
    assertTrue(writes.isEmpty())
    assertTrue(fresh())
    assertFalse(fresh())
}
