package studio.app

import android.content.pm.PackageManager
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class ManifestTest {
    @Test
    fun theMergedApplicationHasOnlyTheLauncher() {
        val app = RuntimeEnvironment.getApplication()
        val flags =
            PackageManager.GET_ACTIVITIES or PackageManager.GET_PROVIDERS or PackageManager.GET_RECEIVERS or
                PackageManager.GET_SERVICES or PackageManager.GET_PERMISSIONS
        val packageInfo =
            app.packageManager.getPackageInfo(
                app.packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        val launcher = packageInfo.activities.orEmpty().single()
        assertEquals(StudioActivity::class.java.name, launcher.name)
        assertTrue(launcher.exported)
        assertTrue(packageInfo.providers.isNullOrEmpty())
        assertTrue(packageInfo.receivers.isNullOrEmpty())
        assertTrue(packageInfo.services.isNullOrEmpty())
        assertTrue(packageInfo.permissions.isNullOrEmpty())
        assertTrue(packageInfo.requestedPermissions.isNullOrEmpty())
    }
}
