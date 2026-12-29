package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The same as in CompareShotsTest.kt, which needs Android's canvas for its other half. */
internal fun toolShot(name: String, config: ShotConfig, content: @Composable () -> Unit) {
    Shot.capture(name, config) {
        StudioTheme(dark = config.dark, reduceMotion = true) {
            Column(
                Modifier.fillMaxSize().background(Studio.colors.surface0).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content() }
        }
    }
}
