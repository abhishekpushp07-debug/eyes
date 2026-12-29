package studio.app

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.os.StrictMode
import androidx.activity.compose.setContent
import androidx.annotation.WorkerThread
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import studio.app.gallery.Gallery
import studio.app.gallery.readProfiles

/** Keep developer controls off the production classpath and use the single exported launcher. */
public class StudioDebugApp : StudioApp() {
    override fun onCreate() {
        super.onCreate()
        setupStrictMode()
    }

    /** No phone calls this. A test does at its end, and the next one on the same thread must not inherit the rule. */
    override fun onTerminate() {
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.LAX)
        super.onTerminate()
    }

    override fun openTools(activity: StudioActivity): Boolean {
        if (activity.intent.action == "studio.app.action.KILL_TEST" && packageName == "studio.app.devicetest") {
            KillTestRunner(activity).start()
            return true
        }
        if (activity.intent.action == OPEN_GALLERY) {
            activity.setContent { Gallery { readProfiles(graph.packs) } }
            return true
        }
        activity.window.decorView.post {
            activity.lifecycleScope.launch(graph.dispatchers.io) { publishGalleryShortcut() }
        }
        return false
    }

    @WorkerThread
    private fun publishGalleryShortcut() {
        val shortcuts = getSystemService(ShortcutManager::class.java)
        if (shortcuts != null && !shortcuts.isRateLimitingActive) {
            val gallery =
                ShortcutInfo
                    .Builder(this, "gallery")
                    .setShortLabel("Studio gallery")
                    .setIntent(Intent(this, StudioActivity::class.java).setAction(OPEN_GALLERY))
                    .build()
            shortcuts.addDynamicShortcuts(listOf(gallery))
        }
    }
}

private const val OPEN_GALLERY = "studio.app.action.GALLERY"
