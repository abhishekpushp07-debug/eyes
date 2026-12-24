package studio.platform

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AndroidFileSpaceRoboTest {
    @Test
    fun privateDirectoryHonoursTheFileContract() {
        verifyStorage(RuntimeEnvironment.getApplication())
    }
}
