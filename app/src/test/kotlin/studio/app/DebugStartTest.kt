package studio.app

import android.os.StrictMode
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** The app of the debug build sets a rule that ends it at the first look at the disk. No later test may inherit it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DebugStartTest {
    @Test
    fun itsStrictRuleEndsWithIt() {
        (RuntimeEnvironment.getApplication() as StudioDebugApp).onTerminate()
        assertEquals("${StrictMode.ThreadPolicy.LAX}", "${StrictMode.getThreadPolicy()}")
    }
}
