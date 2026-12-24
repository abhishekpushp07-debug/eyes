package studio.app

import androidx.compose.runtime.Composable

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun VariantTools(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    content()
}
