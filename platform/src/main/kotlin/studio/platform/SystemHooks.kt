package studio.platform

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.opengl.EGL14
import android.opengl.GLES20
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Window
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.platform.device.DeviceTier
import studio.platform.device.DeviceTierProbe
import java.util.Collections

/** Owned by the activity. Feed foreground changes and director publications from the UI scope. */
public class SystemHooks(
    private val window: Window,
    private val scope: CoroutineScope,
) : AutoCloseable {
    private var idleTimeout: Job? = null
    private var previous: DirectorMode? = null

    public fun update(
        foreground: Boolean,
        mode: DirectorMode?,
    ) {
        val active = mode.takeIf { foreground && it != DirectorMode.ENDED && it != DirectorMode.PAUSED }
        if (active == previous) return
        previous = active
        idleTimeout?.cancel()
        idleTimeout = null
        if (active == null) {
            window.clearFlags(KEEP)
            return
        }
        window.addFlags(KEEP)
        if (active == DirectorMode.IDLE) {
            idleTimeout =
                scope.launch {
                    delay(IDLE_MS)
                    window.clearFlags(KEEP)
                }
        }
    }

    override fun close() {
        idleTimeout?.cancel()
        idleTimeout = null
        previous = null
        window.clearFlags(KEEP)
    }
}

private const val KEEP = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
private const val IDLE_MS = 120_000L
private const val NORMAL = 1f
private const val STOPPED = 0f

/** Read once in the graph after first frame. Never create a graphics context just to identify a GPU. */
public class DeviceInfo private constructor(
    context: Context,
) {
    public val totalRamBytes: Long
    public val ramClassMb: Int
    public val refreshRates: List<Float>
    public val tier: DeviceTier
    public val sdk: Int = Build.VERSION.SDK_INT
    public val gpu: String? = currentRenderer()
    public val reduceMotion: Boolean =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, NORMAL) <= STOPPED

    init {
        val manager = checkNotNull(context.getSystemService(ActivityManager::class.java))
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        totalRamBytes = memory.totalMem
        ramClassMb = manager.memoryClass
        val displays = context.getSystemService(DisplayManager::class.java)
        val display = displays?.getDisplay(Display.DEFAULT_DISPLAY)
        val rates =
            display
                ?.supportedModes
                .orEmpty()
                .map { it.refreshRate }
                .filter { it.isFinite() && it > STOPPED }
                .distinct()
                .sorted()
        refreshRates = Collections.unmodifiableList(rates)
        tier = DeviceTierProbe.probe(manager, display?.refreshRate ?: STOPPED)
    }

    public companion object {
        public fun read(context: Context): DeviceInfo = DeviceInfo(context.applicationContext)

        private fun currentRenderer(): String? =
            try {
                val active = EGL14.eglGetCurrentContext()
                if (active == null || active == EGL14.EGL_NO_CONTEXT) null else GLES20.glGetString(GLES20.GL_RENDERER)
            } catch (_: LinkageError) {
                null
            } catch (_: RuntimeException) {
                null
            }
    }
}
