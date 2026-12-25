package studio.app

import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.MotionEvent
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import studio.apps.chat.proof.ProofSwipe
import studio.apps.evidence.picker.PickerInventory
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.script.model.ir.AssetRef
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot

/** Isolated synthetic activity. No title, session or persisted user state is opened. */
internal class PickerBenchmarkActivity : ComponentActivity() {
    private var released = NO_RELEASE
    private var committed = Long.MAX_VALUE
    private var frames = NONE
    private var jank = NONE
    private var missed = NONE
    private var sample by mutableStateOf("")

    private val observer =
        Window.OnFrameMetricsAvailableListener { _, frame, dropped ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && released != NO_RELEASE) record(frame, dropped)
        }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun record(
        frame: FrameMetrics,
        dropped: Int,
    ) {
        val vsync = frame.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) / NANOS_PER_MS
        if (vsync !in released..committed) return
        frames++
        missed += dropped
        if (frame.getMetric(FrameMetrics.TOTAL_DURATION) > frame.getMetric(FrameMetrics.DEADLINE)) jank++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            finish()
            return
        }
        window.addOnFrameMetricsAvailableListener(observer, Handler(Looper.getMainLooper()))
        setContent { StudioTheme { SyntheticConversation() } }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) window.removeOnFrameMetricsAvailableListener(observer)
        super.onDestroy()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP && released == NO_RELEASE) released = event.eventTime
        return super.dispatchTouchEvent(event)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun opened() {
        val root = window.decorView
        root.viewTreeObserver.registerFrameCommitCallback {
            committed = SystemClock.uptimeMillis()
            // Drain frame reports after the timestamp is fixed. Never charge the polling delay to the draw.
            root.postDelayed({
                sample = "picker/${committed - released}/$frames/$jank/$missed"
            }, REPORT_DELAY)
        }
        root.invalidate()
    }

    @RequiresApi(Build.VERSION_CODES.S)
    @Composable
    private fun SyntheticConversation() {
        var open by remember { mutableStateOf(false) }
        var sent by remember { mutableStateOf<ProofPin?>(null) }
        val picker =
            remember {
                val pins =
                    List(COUNT) { index ->
                        val name = if (index == MAP) "Map" else "Ticket $index"
                        val key = index.toString()
                        ProofPin(key, name, "Station")
                    }
                val inventory = PickerInventory(pins, emptyList(), SyntheticPhotos()) { AssetRef(it, "image", false) }
                ProofPicker(inventory, emptySet(), { open }) { id ->
                    sent = pins.single { it.key == id }
                    open = false
                }
            }
        picker.Layer(
            open = open,
            dismiss = { open = false },
            quote = { Text("Station", Modifier.semantics { contentDescription = sample }) },
            onOpened = ::opened,
        ) {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0), contentAlignment = Alignment.Center) {
                val pin = sent
                if (pin != null) {
                    pin.Row()
                } else {
                    ProofSwipe(false, { false }, {}, { open = true }) {
                        Text("Sample conversation", Modifier.padding(Studio.dimens.space24))
                    }
                }
            }
        }
    }

    private companion object {
        const val REPORT_DELAY = 120L
        const val NANOS_PER_MS = 1_000_000L
        const val COUNT = 60
        const val MAP = 0
    }
}

private class SyntheticPhotos : PhotoSlot {
    private val thumbnail =
        Bitmap
            .createBitmap(BUCKET, BUCKET, Bitmap.Config.ARGB_8888)
            .apply {
                eraseColor(android.graphics.Color.DKGRAY)
                val ink = android.graphics.Paint().apply { color = android.graphics.Color.LTGRAY }
                android.graphics.Canvas(this).drawCircle(CENTER, CENTER, RADIUS, ink)
            }.asImageBitmap()

    override fun thumbnailSize(bounds: IntSize): IntSize = IntSize(BUCKET, BUCKET)

    @Composable
    override fun Image(
        asset: PhoneImage,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    ) {
        Image(thumbnail, contentDescription, modifier)
    }

    override fun viewerSize(
        window: IntSize,
        source: IntSize,
    ): IntSize? = null

    override fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    ) = Unit

    override suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    ) = Unit

    private companion object {
        const val BUCKET = 64
        const val CENTER = 32f
        const val RADIUS = 20f
    }
}

private const val NONE = 0
private const val NO_RELEASE = 0L
