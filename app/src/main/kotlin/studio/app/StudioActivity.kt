package studio.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

public class StudioActivity : ComponentActivity() {
    internal var host: RootHost? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateWindow(resources.configuration)
        val app = application as StudioApp
        if (app.openTools(this)) return
        val graph = traced("graph") { app.graph.also { it.installLogging() } }
        val scope = CoroutineScope(SupervisorJob() + graph.dispatchers.main)
        val root = RootHost(graph, scope, savedInstanceState?.getString(SAVED_ID))
        host = root
        val link = if (savedInstanceState == null) launchLink else null
        traced("content") {
            setContent {
                RecoveryHost(root, ::finish) {
                    RootScreen(root, link, ::reportFullyDrawn, ::finish)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        host?.onStart()
    }

    override fun onStop() {
        host?.onStop()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(SAVED_ID, host?.state?.value?.savedId)
        super.onSaveInstanceState(outState)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        host?.onTrim()
    }

    override fun onDestroy() {
        host?.destroy(isFinishing)
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateWindow(newConfig)
    }

    private fun updateWindow(configuration: Configuration) {
        val compact = !isInMultiWindowMode && configuration.screenWidthDp < EXPANDED
        val target = if (compact) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (requestedOrientation != target) requestedOrientation = target
    }
}

private const val SAVED_ID = "studio.title"
private const val EXPANDED = 600
