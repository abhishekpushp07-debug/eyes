package studio.app

import android.graphics.Bitmap
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.PackSource
import studio.render.fx.Effects
import studio.render.fx.depth.DepthParams
import studio.render.fx.depth.ImageSurface
import studio.render.fx.depth.LocalTilt
import studio.render.fx.depth.Tilt
import studio.render.fx.fx
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Use the compiled test title on the same clock as the five-frame motion assertions. */
internal class MotionApp : FrameApp() {
    override fun source(): PackSource = TestPacks()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = MotionApp::class)
internal class LiveMotionTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun motionDisabledBeforeStartupKeepsTheFirstWallpaperStill() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val scale = Settings.Global.ANIMATOR_DURATION_SCALE
            val resolver = activity.contentResolver
            val original = Settings.Global.getString(resolver, scale)
            val graph = (activity.application as FrameApp).graph
            val closing = Job()
            graph.closingHost = closing
            val host = RootHost(graph, activity.lifecycleScope, null)
            val tilt = CountingTilt()
            try {
                Settings.Global.putFloat(resolver, scale, STOPPED)
                host.start(null)
                mount(activity, host, tilt)
                repeat(FRAMES) { frames.step() }
                closing.complete()
                repeat(FRAMES) { frames.step() }
                assertNotNull(host.startup.value)
                assertTrue(host.preferences.value.reduceMotion)
                assertEquals(NONE, tilt.starts)
                Settings.Global.putFloat(resolver, scale, NORMAL)
                repeat(FRAMES) { frames.step() }
                assertEquals(ONE, tilt.subscribers)
            } finally {
                closing.complete()
                graph.closingHost = null
                Settings.Global.putString(resolver, scale, original)
            }
        }
    }

    @Test
    fun changingMotionPreferencesRetiresAndRestoresTheMountedEffect() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val scale = Settings.Global.ANIMATOR_DURATION_SCALE
            val resolver = activity.contentResolver
            val original = Settings.Global.getString(resolver, scale)
            val host = RootHost((activity.application as FrameApp).graph, activity.lifecycleScope, null)
            val tilt = CountingTilt()

            fun checkMotion(expected: Int) {
                repeat(FRAMES) { frames.step() }
                assertEquals(expected, tilt.subscribers)
            }
            try {
                Settings.Global.putFloat(resolver, scale, NORMAL)
                host.start(null)
                mount(activity, host, tilt)
                checkMotion(ONE)
                Settings.Global.putFloat(resolver, scale, STOPPED)
                checkMotion(NONE)
                Settings.Global.putFloat(resolver, scale, NORMAL)
                checkMotion(ONE)
                owner.pause()
                checkMotion(NONE)
                Settings.Global.putFloat(resolver, scale, STOPPED)
                owner.resume()
                checkMotion(NONE)
                Settings.Global.putFloat(resolver, scale, HALF_SPEED)
                checkMotion(ONE)
                host.scope.launch { host.graph.settings.update { it.copy(reduceMotion = true) } }
                checkMotion(NONE)
                Settings.Global.putFloat(resolver, scale, STOPPED)
                checkMotion(NONE)
                Settings.Global.putFloat(resolver, scale, NORMAL)
                checkMotion(NONE)
                host.scope.launch { host.graph.settings.update { it.copy(reduceMotion = false) } }
                checkMotion(ONE)
            } finally {
                Settings.Global.putString(resolver, scale, original)
            }
        }
    }

    private fun mount(
        activity: ComponentActivity,
        host: RootHost,
        tilt: CountingTilt,
    ) {
        val bitmap = Bitmap.createBitmap(ONE, ONE, Bitmap.Config.ARGB_8888)
        val depth = DepthParams(bitmap, bitmap, ImageSurface.WALLPAPER)
        activity.setContent {
            CompositionLocalProvider(LocalDeviceTier provides DeviceTier.HIGH) {
                WindowEffects(host) {
                    val preferences by host.preferences.collectAsState()
                    val startup by host.startup.collectAsState()
                    if (startup == null) return@WindowEffects
                    StudioTheme(reduceMotion = preferences.reduceMotion) {
                        CompositionLocalProvider(LocalTilt provides tilt) {
                            Box(Modifier.fx(Effects.DEPTH, depth))
                        }
                    }
                }
            }
        }
    }

    private class CountingTilt : Tilt {
        var starts = NONE
        var subscribers = NONE

        override fun subscribe(): () -> Unit {
            starts++
            subscribers++
            return { subscribers-- }
        }

        override fun read(): Offset = Offset.Zero
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val FRAMES = 5
        const val STOPPED = 0f
        const val HALF_SPEED = 0.5f
        const val NORMAL = 1f
    }
}
