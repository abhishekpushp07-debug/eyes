package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import studio.engine.world.Item
import studio.ui.phone.plugin.AppPluginHost

@Stable
internal object TimelineBuild {
    const val COUNTERS = false

    @Composable
    fun record(
        host: AppPluginHost,
        item: Item,
    ): Unit = Unit
}
