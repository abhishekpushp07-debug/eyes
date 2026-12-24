package studio.render.scene3d.fixture

import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.apps.evidence.objectviewer.ObjectDescription
import studio.apps.evidence.objectviewer.ObjectPin
import studio.apps.evidence.objectviewer.ObjectStill
import studio.apps.evidence.objectviewer.ObjectViewer
import studio.kernel.AssetId
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.filament.FilamentScene3d
import studio.render.scene3d.filament.FrameHistory
import studio.script.model.ir.PictureMetadata
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton

private const val NO_FRAME = 0L
private const val FIRST_OPEN = 0
private const val MISSING = -1L
private const val LOG = "ViewerMetrics"
private const val MODEL = "box"
private const val OPEN = "Open pin"
private const val DESCRIPTION = "Benchmark object"
private const val TITLE = "Painted box"

/** The benchmark variant exercises the production screen and renderer, with no hooks in shipping builds. */
public class ViewerActivity : ComponentActivity() {
    private val scope = MainScope()
    private val reference get() = intent.getBooleanExtra("reference", false)
    private val native by lazy {
        FilamentScene3d(
            this,
            readModel = { asset -> assets.open("${asset.value}.glb").use { it.readBytes() } },
            reference = reference,
        )
    }
    private var baseline = MISSING
    private var tapped = NO_FRAME
    private var index = FIRST_OPEN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra("model") ?: MODEL
        require(id in assets.list("").orEmpty().map { it.removeSuffix(".glb") })
        val pin =
            ObjectPin(
                ObjectDescription(TITLE, DESCRIPTION),
                ModelRef(AssetId(id)),
                listOf("front", "back").map { still("$id-$it") },
                measuredScene(),
            )
        setContent {
            StudioTheme {
                var selected by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (selected) {
                        ObjectViewer({ pin }, eligibleTier = true)
                    } else {
                        PrimaryButton(OPEN, {
                            baseline = Debug.getPss()
                            selected = true
                        })
                    }
                }
            }
        }
    }

    private fun still(path: String): ObjectStill {
        val bitmap = assets.open("$path.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }
        return ObjectStill(AssetId(path), bitmap.asImageBitmap(), PictureMetadata(null, emptyList()))
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) tapped = event.eventTime
        return super.dispatchTouchEvent(event)
    }

    private fun measuredScene(): Scene3d =
        object : Scene3d by native {
            override fun open(model: ModelRef): Viewer3d {
                val start = tapped
                val run = intent.getStringExtra("run")
                val token = "$run ${index++}"
                val viewer = native.open(model)
                scope.launch {
                    val state = viewer.state.first { it !is ViewerState.Loading }
                    check(state == ViewerState.Showing) { state }
                    Log.i(LOG, "ready $token ${SystemClock.uptimeMillis() - start}")
                }
                return FrameProbe(viewer, token, baseline, reference)
            }
        }

    override fun onDestroy() {
        scope.cancel()
        native.close()
        super.onDestroy()
    }
}

/** Collect submitted orbit work only. During rest there are no frame callbacks. */
private class FrameProbe(
    private val viewer: Viewer3d,
    private val token: String,
    private val baseline: Long,
    reference: Boolean,
) : Viewer3d by viewer,
    Choreographer.FrameCallback {
    private val clock = Choreographer.getInstance()
    private val timer = Handler(Looper.getMainLooper())
    private val budget = if (reference) REFERENCE_BUDGET else MID_BUDGET
    private var history: FrameHistory? = null
    private var moving = false
    private var pinchedOpen = false

    override fun orbit(
        dx: Float,
        dy: Float,
    ) {
        if (history == null) {
            moving = true
            history = FrameHistory(viewer)
            clock.postFrameCallback(this)
        }
        viewer.orbit(dx, dy)
    }

    override fun doFrame(now: Long) {
        history?.poll() ?: return
        clock.postFrameCallback(this)
    }

    override fun zoom(factor: Float) {
        val orbit = checkNotNull(history)
        if (moving) {
            moving = false
            orbit.stop()
        }
        viewer.zoom(factor)
        if (factor < UNITY) pinchedOpen = true
        timer.removeCallbacksAndMessages(null)
        if (!pinchedOpen || factor <= UNITY) return
        timer.postDelayed({
            clock.removeFrameCallback(this)
            val sample = orbit.finish().sorted()
            val rest = viewer.frameCount
            timer.postDelayed({
                val added = Debug.getPss() - baseline
                val idle = viewer.frameCount - rest
                val p95 = sample.getOrNull(sample.lastIndex - sample.size / TWENTIETH) ?: MISSING
                val slow = sample.count { it > budget }
                Log.i(LOG, "end $token $idle $added $p95 $slow ${sample.size} ${orbit.skipped}")
            }, REST_MS)
        }, SETTLE_MS)
    }

    override fun close() {
        history = null
        timer.removeCallbacksAndMessages(null)
        clock.removeFrameCallback(this)
        viewer.close()
    }

    private companion object {
        const val UNITY = 1f
        const val TWENTIETH = 20
        const val REFERENCE_BUDGET = 8_300_000L
        const val MID_BUDGET = 16_700_000L
        const val REST_MS = 3_000L
        const val SETTLE_MS = 250L
    }
}
