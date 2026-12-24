package studio.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Surface
import studio.ui.kit.components.Text

public class StudioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateWindow(resources.configuration)
        val app = application as StudioApp
        if (app.openTools(this)) return
        val graph = traced("graph") { app.graph.also { it.installLogging() } }
        traced("content") {
            setContent {
                StartupPreview({ Startup(graph).load(null) }, ::reportFullyDrawn)
            }
        }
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
private fun StartupPreview(
    load: suspend () -> StartupData,
    report: () -> Unit,
) {
    var data by remember { mutableStateOf<StartupData?>(null) }
    DeferredStartup { data = load() }
    val loaded = data
    if (loaded == null) {
        HubSkeleton()
    } else {
        StudioTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Column {
                    for (item in loaded.catalog.getOrNull().orEmpty()) Text(item.entry.name)
                }
            }
        }
        LaunchedEffect(loaded) {
            withFrameNanos { }
            report()
        }
    }
}

private const val EXPANDED = 600
