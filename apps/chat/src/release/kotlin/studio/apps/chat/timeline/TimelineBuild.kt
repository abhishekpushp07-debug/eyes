package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

@Stable
internal object TimelineBuild {
    const val COUNTERS = false

    @Composable
    fun recorder(): FallbackRecorder? = null
}
