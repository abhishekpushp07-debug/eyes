package studio.app

import androidx.compose.runtime.Composable

@Composable
internal fun HostMotion(content: @Composable () -> Unit) {
    content()
}

@Composable
internal fun PhoneMotion(content: @Composable () -> Unit) {
    content()
}
