package studio.app.book3

import android.os.StrictMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.StudioApp
import studio.app.setupStrictMode
import kotlin.test.assertFails
import kotlin.test.assertNotNull

/** A debug build dies of a look at the disk on the first thread. What the app makes at the start does not look yet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class QuietStartTest {
    @Test
    fun theSourceOfThePacksAndThePanelStandReadyWithoutTheDisk() {
        val app = RuntimeEnvironment.getApplication() as StudioApp
        val saved = StrictMode.getThreadPolicy()
        setupStrictMode()
        try {
            assertNotNull(app.graph.packs)
            assertNotNull(app.graph.panel)
            assertFails("The rule of the debug build is not on") { app.noBackupFilesDir }
        } finally {
            StrictMode.setThreadPolicy(saved)
        }
    }
}
