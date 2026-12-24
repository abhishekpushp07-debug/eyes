package studio.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Surface
import studio.ui.kit.components.Text

public class StudioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateWindow(resources.configuration)
        if ((application as StudioApp).openTools(this)) return
        setContent { HubSkeleton() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateWindow(newConfig)
    }

    private fun updateWindow(configuration: Configuration) {
        val compact = !isInMultiWindowMode && configuration.screenWidthDp < EXPANDED
        val target =
            if (compact) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        if (requestedOrientation != target) requestedOrientation = target
    }
}

@Composable
internal fun HubSkeleton() {
    StudioTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading titles…")
            }
        }
    }
}

private const val EXPANDED = 600
