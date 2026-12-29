package studio.apps.evidence

import studio.apps.evidence.clip.ClipViewer
import studio.apps.evidence.clip.ClipZoom
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakeVideoEngine
import studio.ui.phone.media.ImagePoint
import kotlin.test.Test
import kotlin.test.assertEquals

class ClipZoomTest {
    private val viewport = ImagePoint(400f, 300f)
    private val center = viewport * 0.5f
    private val zero = ImagePoint.Origin

    @Test
    fun pinchKeepsTheSamePointUnderTheFingersWhilePlayingAndPaused() {
        var now = 0L
        val viewer = ClipViewer(FakeVideoEngine { now }, ClipRef(AssetId("sample"), true, false, 240, 24))
        val zoom = ClipZoom(viewport * 4f, viewport)
        val finger = ImagePoint(260f, 100f)
        val point = finger - center
        viewer.drawFrame(0)
        viewer.togglePlay()
        for (i in 1..10) {
            now = i * 100L
            zoom.onGesture(finger, zero, 1.1f)
            val underFinger = center + zoom.offset + point * zoom.scale
            assertEquals(finger.x, underFinger.x, 0.001f)
            assertEquals(finger.y, underFinger.y, 0.001f)
            assertEquals(i * 24 / 10, viewer.drawFrame())
        }
        viewer.togglePlay()
        now += 1_000
        zoom.onGesture(finger, zero, 0.75f)
        assertEquals(24, viewer.drawFrame())
        assertEquals(finger.x, (center + zoom.offset + point * zoom.scale).x, 0.001f)
        viewer.close()
    }

    @Test
    fun stopsAtNativePixelsOrThreeAndNeverUpscalesTinySource() {
        for (ratio in listOf(0.5f, 1f, 1.5f, 4f)) {
            val zoom = ClipZoom(viewport * ratio, viewport)
            zoom.onGesture(center, zero, 8f)
            assertEquals(minOf(3f, ratio), zoom.scale)
            zoom.onGesture(center, zero, Float.NaN)
            assertEquals(minOf(3f, ratio), zoom.scale)
        }
        assertEquals(0f, ClipZoom(zero, viewport).scale)
    }

    @Test
    fun panClampsToVisibleEdgesAndFitNeverDismisses() {
        val zoom = ClipZoom(ImagePoint(1_600f, 800f), viewport)
        val far = ImagePoint(2_000f, -2_000f)
        zoom.onGesture(center, far, 1f)
        assertEquals(zero, zoom.offset)
        zoom.onGesture(center, zero, 2f)
        zoom.onGesture(center, far, 1f)
        assertEquals(ImagePoint(200f, -50f), zoom.offset)
        zoom.onGesture(center, far, 0.25f)
        assertEquals(zero, zoom.offset)
    }
}
