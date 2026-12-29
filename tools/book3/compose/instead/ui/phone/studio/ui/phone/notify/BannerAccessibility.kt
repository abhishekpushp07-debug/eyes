package studio.ui.phone.notify

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun bannerAccessibilityEnabled(): Boolean = false

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun accessibleBanner(modifier: Modifier, focus: (Boolean) -> Unit, content: @Composable () -> Unit) {
    Box(modifier) { content() }
}
