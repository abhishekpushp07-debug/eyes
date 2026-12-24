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
    val launch = LocalActivity.current?.intent?.getStringExtra("studio.debug.title")
    LaunchedEffect(host) {
        val id = launch?.let { TitleId.of(it).getOrNull() } ?: return@LaunchedEffect
        host.startup.filterNotNull().first()
        host.open(id)
    }
    content()
}
