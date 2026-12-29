package studio.app

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import studio.app.book3.PanelGate

public class StudioActivity : ComponentActivity() {
    private var wake: ScreenWake? = null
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
        wake = ScreenWake(root, window)
        val link = if (savedInstanceState == null) launchLink else null
        traced("content") {
            setContent {
                PanelGate(root) {
                    RecoveryHost(root, ::finish) {
                        RootScreen(root, link, ::reportFullyDrawn, ::finish)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val link = intent.internalLink(packageName) ?: return
        host?.follow(link)
    }

    override fun onStart() {
        super.onStart()
        host?.onStart()
        wake?.start()
    }

    override fun onStop() {
        wake?.stop()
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
        wake?.stop()
        wake = null
        host?.destroy(isFinishing)
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateWindow(newConfig)
    }
}

private const val SAVED_ID = "studio.title"
