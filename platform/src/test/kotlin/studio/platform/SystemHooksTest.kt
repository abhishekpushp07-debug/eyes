package studio.platform

import android.app.Activity
import android.app.ActivityManager
import android.provider.Settings
import android.view.WindowManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SystemHooksTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun idlePublicationsDoNotExtendTheReaderGracePeriod() =
        runTest {
            Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
                val window = controller.get().window

                fun awake() = window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != NONE
                SystemHooks(window, this).use { hooks ->
                    hooks.update(true, DirectorMode.REVEALING)
                    advanceTimeBy(TWO_MINUTES)
                    assertTrue(awake())
                    hooks.update(true, DirectorMode.IDLE)
                    advanceTimeBy(TWO_MINUTES.dec())
                    hooks.update(true, DirectorMode.IDLE)
                    assertTrue(awake())
                    advanceTimeBy(TICK)
                    runCurrent()
                    assertFalse(awake())
                    hooks.update(true, DirectorMode.REVEALING)
                    assertTrue(awake())
                    hooks.update(true, DirectorMode.IDLE)
                    hooks.update(false, DirectorMode.IDLE)
                    assertFalse(awake())
                    hooks.update(true, DirectorMode.REVEALING)
                    advanceTimeBy(TWO_MINUTES)
                    runCurrent()
                    assertTrue(awake())
                    hooks.update(true, DirectorMode.ENDED)
                    assertFalse(awake())
                }
                assertFalse(awake())
            }
        }

    @Test
    fun deviceSnapshotUsesTheSystemMemoryAndAnimationSettings() {
        val context = RuntimeEnvironment.getApplication()
        val manager = checkNotNull(context.getSystemService(ActivityManager::class.java))
        val memory = ActivityManager.MemoryInfo().apply { totalMem = RAM }
        shadowOf(manager).setMemoryInfo(memory)
        shadowOf(manager).setMemoryClass(HEAP)
        val setting = Settings.Global.ANIMATOR_DURATION_SCALE
        Settings.Global.putFloat(context.contentResolver, setting, STOPPED)
        val info = DeviceInfo.read(context)
        assertTrue(info.reduceMotion)
        assertEquals(RAM, info.totalRamBytes)
        assertEquals(HEAP, info.ramClassMb)
        assertEquals(android.os.Build.VERSION.SDK_INT, info.sdk)
        assertTrue(info.refreshRates.isNotEmpty())
        assertTrue(info.refreshRates.all { it > STOPPED })
        Settings.Global.putFloat(context.contentResolver, setting, NORMAL)
        assertFalse(DeviceInfo.read(context).reduceMotion)
    }

    private companion object {
        const val TWO_MINUTES = 120_000L
        const val TICK = 1L
        const val NONE = 0
        const val RAM = 4_294_967_296L
        const val HEAP = 256
        const val STOPPED = 0f
        const val NORMAL = 1f
    }
}
