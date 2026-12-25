package studio.app

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import studio.kernel.TitleId

/** Only the benchmark APK accepts the cold-start script's direct-open command. */
@Composable
internal fun VariantTools(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val intent = LocalActivity.current?.intent
    val scene = intent?.getStringExtra("studio.effects.scene")
    if (intent != null && (scene == "chat" || scene == "photo")) {
        EffectsWorkload(host, scene, intent.getBooleanExtra("studio.effects.enabled", false))
        return
    }
    val launch = intent?.getStringExtra("studio.debug.title")
    LaunchedEffect(host) {
        val id = launch?.let { TitleId.of(it).getOrNull() } ?: return@LaunchedEffect
        host.startup.filterNotNull().first()
        host.open(id)
    }
    content()
}
