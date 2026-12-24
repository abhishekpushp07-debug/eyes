package studio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Surface
import studio.ui.kit.components.Text

@Stable
internal fun interface StartupAction {
    suspend operator fun invoke(): Unit
}

@Composable
internal fun DeferredStartup(load: StartupAction) {
    LaunchedEffect(Unit) {
        withFrameNanos { }
        load()
    }
}

@Composable
internal fun HubSkeleton() {
    StudioTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading titles…")
            }
        }
    }
}
