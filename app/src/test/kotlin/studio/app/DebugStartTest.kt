package studio.app

import android.os.StrictMode
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The app of the debug build, which dies as soon as its first thread asks the disk for anything. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DebugStartTest {
    private val app = RuntimeEnvironment.getApplication() as StudioDebugApp

    @Test
    fun itAsksForNoFolderBeforeItsFirstPicture() {
        assertNotNull(app.graph.panel)
    }

    @Test
    fun itsStrictRuleEndsWithIt() {
        app.onTerminate()
        assertEquals("$FREE", "${StrictMode.getThreadPolicy()}")
    }
}

private val FREE = StrictMode.ThreadPolicy.LAX
