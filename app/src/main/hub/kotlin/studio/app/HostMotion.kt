package studio.app

import androidx.compose.runtime.Composable
import studio.ui.hub.HubMotionHost
import studio.ui.hub.HubPhoneLayer

@Composable
internal fun HostMotion(content: @Composable () -> Unit) {
    HubMotionHost(content)
}

@Composable
internal fun PhoneMotion(content: @Composable () -> Unit) {
    HubPhoneLayer(content)
}
