package studio.ui.testkit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Resumed
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import java.io.File
import kotlin.math.roundToInt

/** One screen in virtual time, drawn by Skia into memory. */
@OptIn(InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
public class Desk(
    config: ShotConfig,
    public val density: Float = (System.getProperty("studio.look.density") ?: "2").toFloat(),
) : AutoCloseable {
    private val scheduler = TestCoroutineScheduler()
    private val dispatcher = StandardTestDispatcher(scheduler)
    private val owners = mutableListOf<SemanticsOwner>()
    private val size = IntSize((config.widthDp * density).roundToInt(), (config.heightDp * density).roundToInt())
    private val surface = Surface.makeRasterN32Premul(size.width, size.height)
    private val platform =
        object : PlatformContext by PlatformContext.Empty {
            override val semanticsOwnerListener =
                object : PlatformContext.SemanticsOwnerListener {
                    override fun onSemanticsOwnerAppended(semanticsOwner: SemanticsOwner) {
                        owners += semanticsOwner
                    }

                    override fun onSemanticsOwnerRemoved(semanticsOwner: SemanticsOwner) {
                        owners -= semanticsOwner
                    }

                    override fun onSemanticsChange(semanticsOwner: SemanticsOwner) = Unit

                    override fun onLayoutChange(semanticsOwner: SemanticsOwner, semanticsNodeId: Int) = Unit
                }
        }
    private val scene by lazy {
        CanvasLayersComposeScene(
            density = Density(density, config.fontScale),
            size = size,
            coroutineContext = dispatcher,
            platformContext = platform,
        )
    }

    /** Milliseconds since the first frame. */
    public var time: Long = 0L
        private set

    init {
        Dispatchers.setMain(dispatcher)
    }

    public fun show(content: @Composable () -> Unit) {
        scene.setContent { CompositionLocalProvider(LocalLifecycleOwner provides Resumed, content = content) }
        draw()
    }

    public fun advance(durationMs: Long) {
        val end = time + durationMs
        while (time < end) {
            val step = minOf(FRAME, end - time)
            scheduler.advanceTimeBy(step)
            time += step
            draw()
        }
    }

    /** Several passes at the same moment, until nobody has anything left to do. */
    private fun draw() {
        repeat(PASSES) {
            scheduler.runCurrent()
            Snapshot.sendApplyNotifications()
            scheduler.runCurrent()
            surface.canvas.clear(0)
            scene.render(surface.canvas.asComposeCanvas(), time * NANOS)
        }
    }

    public fun nodes(merged: Boolean = true): List<SemanticsNode> = owners.flatMap { it.getAllSemanticsNodes(mergingEnabled = merged) }

    /** In dp from the upper left corner. */
    public fun touch(type: PointerEventType, x: Float, y: Float) {
        scene.sendPointerEvent(type, Offset(x * density, y * density), timeMillis = time, type = androidx.compose.ui.input.pointer.PointerType.Touch)
        draw()
    }

    public fun save(file: File): File {
        file.parentFile.mkdirs()
        val image = surface.makeImageSnapshot()
        file.writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
        return file
    }

    override fun close() {
        scene.close()
        scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    private companion object {
        const val FRAME = 16L
        const val PASSES = 3
        const val NANOS = 1_000_000L
    }
}
