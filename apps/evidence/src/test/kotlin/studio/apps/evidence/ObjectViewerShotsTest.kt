package studio.apps.evidence

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.evidence.objectviewer.CameraStep
import studio.apps.evidence.objectviewer.ObjectPage
import studio.apps.evidence.objectviewer.objectPin
import studio.render.scene3d.api.Availability
import studio.render.scene3d.fake.FakeScene3d
import studio.render.scene3d.host.viewerGestures
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PictureMetadata
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectViewerShotsTest {
    @Test
    fun theAcquiredGrantSuppliesItsOwnModelAndOrderedPhotos() {
        val images = boxImages()
        val scene = FakeScene3d()
        val pack = boxPack(images)
        val pixels = images.associate { it.asset to it.image }
        val resolved = assertNotNull(pack.objectPin(FRONT, scene, pixels))
        assertEquals("A cube", resolved.alt)
        assertEquals(listOf("front", "back"), resolved.stills.map { it.asset.value })
        assertEquals(mapOf("front" to "Front"), resolved.parts)
        assertEquals(
            "front",
            resolved.stills
                .first()
                .metadata.regions
                .single()
                .id,
        )
        assertNull(pack.objectPin(BACK, scene, pixels))
        assertNull(pack.objectPin(FRONT, scene, pixels - images.last().asset))
        assertNull(scene.lastViewer)
    }

    @Test
    fun stillCoversTheFrameUntilPresentationAndAnswerFollowsSelection() {
        val sample = SampleObject(images = boxImages())
        sample.state.question(sample.question)
        capture("loading", sample)
        sample.present()
        repeat(HALF_TURN) { sample.opening.move(CameraStep.RIGHT) }
        capture("showing", sample)
        sample.opening.options.choose(BACK)
        capture("answer", sample)
        sample.state.dispose()
    }

    private fun capture(
        name: String,
        sample: SampleObject,
    ) {
        val frame =
            sample.pin.stills
                .last()
                .image
        Shot.capture("ObjectViewer-$name", ShotConfig.PhoneSmall.copy(dark = true)) {
            StudioTheme {
                ObjectPage({ sample.opening }, {}, { sample.state.stillAlpha(AFTER) }) {
                    Image(frame, null, Modifier.fillMaxSize())
                }
            }
        }
    }

    @Test
    fun unavailableOpensStillsAndMapsTheZoomedBackViewToTheModel() {
        val sample = SampleObject(Availability.Unavailable("test"), boxImages())
        sample.state.question(sample.question)
        val photos = sample.opening.photos
        photos.viewport = IntSize(WIDTH, HEIGHT)
        photos.page(BACK)
        photos.transform(Offset(PAN, ZERO), ZOOM)
        photos.tap(FRONT, Offset(CENTER + PAN, MID_HEIGHT))
        assertNull(sample.state.answer)
        photos.tap(BACK, Offset(CENTER + PAN, MID_HEIGHT))
        assertEquals("back", sample.state.answer)
        sample.state.confirm()
        assertEquals(listOf(sample.back), sample.sent)
    }

    @Test
    fun aTapPassesOverRegionsThatTheQuestionNeverOffered() {
        fun region(
            id: String,
            radius: Double,
        ) = ImageRegion(id, "circle", listOf(INTERIOR, INTERIOR, radius), id)
        val images = boxImages().toMutableList()
        val regions = listOf(region("label", RADIUS / HALF), region("back", RADIUS))
        images[FRONT] = images[FRONT].copy(metadata = PictureMetadata("Front", regions))
        images[BACK] = images[BACK].copy(metadata = PictureMetadata("Back", regions.take(BACK)))
        val sample = SampleObject(Availability.Unavailable("test"), images)
        sample.state.question(sample.question)
        val photos = sample.opening.photos
        photos.viewport = IntSize(WIDTH, WIDTH)
        val middle = (WIDTH * INTERIOR).toFloat()
        photos.tap(FRONT, Offset(middle, middle))
        // A wrong part of the object is an answer all the same.
        assertEquals("back", sample.state.answer)
        photos.page(BACK)
        photos.tap(BACK, Offset(middle, middle))
        assertNull(sample.state.answer)
    }

    @Test
    fun aPannedRegionStaysVisibleAfterLeavingTheCameraAndRotating() {
        val images = boxImages().toMutableList()
        val corner = ImageRegion("front", "circle", listOf(INTERIOR, INTERIOR, RADIUS), "Front")
        images[FRONT] = images[FRONT].copy(metadata = PictureMetadata("Front", listOf(corner)))
        val sample = SampleObject(images = images)
        sample.present()
        sample.state.question(sample.question)
        sample.opening.move(CameraStep.RIGHT)
        sample.state.showStills()
        val photos = sample.opening.photos
        photos.viewport = IntSize(WIDTH, WIDTH)
        photos.transform(Offset(CENTER / HALF, CENTER / HALF), ZOOM)
        photos.tap(FRONT, Offset(CENTER, CENTER))
        assertEquals("front", sample.state.answer)
        sample.state.dismissAnswer()

        // Shrinking the frame must preserve the image point under its centre.
        val side = WIDTH / SHRINK
        val middle = side.toFloat() / HALF
        photos.viewport = IntSize(side, side)
        photos.tap(FRONT, Offset(middle, middle))
        assertEquals("front", sample.state.answer)
        sample.state.dismissAnswer()

        // When the whole width fits, the horizontal translation must be zero.
        photos.viewport = IntSize(WIDTH, side)
        photos.tap(FRONT, Offset(CENTER - middle / HALF, middle))
        sample.state.confirm()
        assertEquals(listOf(sample.front), sample.sent)
    }

    @Test
    fun sixtyPointerMovesAtReducedResolutionDoNotRecomposeTheViewer() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val sample = SampleObject()
            sample.present()
            val renderer = assertNotNull(sample.scene.lastViewer)
            renderer.attach(WIDTH / HALF, HEIGHT / HALF)
            var compositions = FRONT
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                SideEffect { compositions++ }
                Box(Modifier.fillMaxSize().viewerGestures(renderer, true, sample.opening::pick))
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(FRONT, FRONT, WIDTH, HEIGHT)
            val before = compositions
            view.drag()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(-MOVES.toDouble(), renderer.yaw, EPSILON)
            assertEquals(before, compositions)
            sample.state.dispose()
        }
    }

    private fun ComposeView.drag() {
        val start = SystemClock.uptimeMillis()

        fun send(
            action: Int,
            step: Int,
        ) {
            val x = CENTER + step * HALF
            val event = MotionEvent.obtain(start, start + step, action, x, MID_HEIGHT, FRONT)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        send(MotionEvent.ACTION_DOWN, FRONT)
        repeat(MOVES) { send(MotionEvent.ACTION_MOVE, it.inc()) }
        send(MotionEvent.ACTION_UP, MOVES)
    }

    @Test
    fun identicalPartsAndCameraSemanticsInBothModes() {
        val available = semantics(true)
        assertEquals(available, semantics(false))
        assertEquals(CameraStep.entries.size, available.first.size)
        assertEquals(listOf("Front face", "Back face", "Somewhere else"), available.second)
    }

    private fun semantics(enabled: Boolean): Pair<List<String>, List<String>> =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val sample = SampleObject(images = boxImages(), enabled = enabled)
            if (enabled) sample.present()
            sample.state.question(sample.question)
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent { ObjectPage({ sample.opening }, {}, { ZERO }) {} }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(FRONT, FRONT, WIDTH, HEIGHT)
            val root = view.getChildAt(FRONT) as RootForTest
            root.measureAndLayoutForTest()
            val nodes = root.semanticsOwner.getAllSemanticsNodes(false)
            val descriptions =
                nodes.associate { node ->
                    node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull() to
                        node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
                }
            val camera = descriptions.getValue("Painted box, A cube with six coloured faces")
            val options = descriptions.getValue("Parts you can choose")
            assertTrue(options[BACK].action())
            assertEquals("back", sample.state.answer)
            sample.state.dispose()
            camera.map { it.label } to options.map { it.label }
        }

    private companion object {
        const val SHRINK = 4
        const val INTERIOR = 0.375
        const val RADIUS = 0.05
        const val MOVES = 60
        const val HALF = 2
        const val EPSILON = 0.0001
        const val AFTER = 900L
        const val HALF_TURN = 12
        const val FRONT = 0
        const val BACK = 1
        const val WIDTH = 360
        const val HEIGHT = 640
        const val CENTER = 180f
        const val MID_HEIGHT = 320f
        const val PAN = 95f
        const val ZOOM = 2f
        const val ZERO = 0f
    }
}
