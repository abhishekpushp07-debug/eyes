package studio.app.debug

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import studio.app.RootHost
import studio.app.book3.LocalPhoneMemory
import studio.ui.kit.effects.DeviceTier

/**
 * Started with `--ez studio.debug.plain true` the phone is a weak one: no 3D, no decoder, small pictures. It says no more
 * than such a phone says of itself: its tier, which decides over 3D and the size of pictures, and its memory, which
 * decides over the decoders.
 */
@Composable
internal fun PlainMode(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val activity = LocalActivity.current
    if (!remember(activity) { activity?.intent?.getBooleanExtra(SWITCH, false) == true }) return content()
    LaunchedEffect(host) { host.forceTier(DeviceTier.LOW.name) }
    CompositionLocalProvider(LocalPhoneMemory provides SMALLEST, content = content)
}

private const val SWITCH = "studio.debug.plain"
private const val SMALLEST = 1_000_000_000L
