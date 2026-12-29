package studio.apps.evidence

import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.detail.PinDetail
import studio.apps.evidence.objectviewer.CameraStep
import studio.apps.evidence.objectviewer.HotspotQuestion
import studio.apps.evidence.objectviewer.ObjectDescription
import studio.apps.evidence.objectviewer.ObjectPin
import studio.apps.evidence.objectviewer.ObjectSession
import studio.apps.evidence.objectviewer.ObjectStill
import studio.apps.evidence.objectviewer.ViewerPhase
import studio.apps.evidence.objectviewer.objectSlot
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.ModelHotspot
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SampleObject(
    availability: Availability = Availability.Ready,
    images: List<ObjectStill> = emptyList(),
    enabled: Boolean = true,
    eligible: Boolean = true,
    allowance: Int = FULL,
) {
    val scene = FakeScene3d(availability)
    private val halves = mapOf("front" to "Front face", "back" to "Back face")
    private val hotspots = halves.map { (node, label) -> ModelHotspot(node, RegionId(node), RADIUS, label) }
    private val model = ModelRef(AssetId("box"), hotspots = hotspots)
    val pin = ObjectPin(ObjectDescription("Painted box", "A cube with six coloured faces"), model, images, scene)
    val question = HotspotQuestion(QUESTION, model.asset, halves.keys)
    val sent = mutableListOf<Input.Submit>()
    val opening =
        ObjectSession(pin, enabled, eligible, allowance) { token, id, part ->
            token.submission(question, id, part)?.let(sent::add)
        }
    val state get() = opening.state
    val front = Input.Submit(QUESTION, Target.Hotspot(model.asset, "front"))
    val back = Input.Submit(QUESTION, Target.Hotspot(model.asset, "back"))

    fun present() {
        val viewer = assertNotNull(scene.lastViewer)
        viewer.attach(WIDTH, WIDTH)
        viewer.firstFrame()
        opening.update(viewer.state.value, FRAME)
    }

    companion object {
        const val FRAME = 550L
        const val WIDTH = 400
        const val CENTRE = 200f
        const val QUESTION = 1
        const val FULL = 4
        const val RADIUS = 40.0
    }
}

internal class ObjectViewerTest {
    @Test
    fun firstPresentedFrameReleasesTheStillAndOnlyConfirmedPicksSubmit() =
        runBlocking {
            val sample = SampleObject(Availability.NotProbed)
            val state = sample.state
            val viewer = assertNotNull(sample.scene.lastViewer)
            sample.opening.update(viewer.state.value, START)
            assertEquals(ViewerPhase.LOADING, state.phase)
            assertEquals(OPAQUE, state.stillAlpha(SampleObject.FRAME))
            sample.present()
            assertEquals(OPAQUE, state.stillAlpha(SampleObject.FRAME))
            assertEquals(TRANSPARENT, state.stillAlpha(SampleObject.FRAME + FADE))
            sample.opening.pick(SampleObject.CENTRE, SampleObject.CENTRE)
            state.confirm()
            assertTrue(sample.sent.isEmpty())
            state.question(sample.question)
            sample.opening.pick(SampleObject.CENTRE, SampleObject.CENTRE)
            assertEquals("front", state.answer)
            assertTrue(sample.sent.isEmpty())
            state.confirm()
            state.confirm()
            assertEquals(listOf(sample.front), sample.sent)
            state.dispose()
            assertTrue(viewer.closed)
        }

    @Test
    fun aTapOnTheLoadingStillCannotReplaceTheRestoredPart() =
        runBlocking {
            val sample = SampleObject()
            sample.state.question(sample.question)
            val deferred = sample.opening.pickForQuestion
            sample.present()
            sample.state.select("back")
            deferred(SampleObject.CENTRE, SampleObject.CENTRE)
            assertEquals("back", sample.state.answer)
            assertTrue(sample.sent.isEmpty())
            sample.opening.pickForQuestion(SampleObject.CENTRE, SampleObject.CENTRE)
            assertEquals("front", sample.state.answer)
            sample.state.dispose()
        }

    @Test
    fun cameraStepsAndFailurePreserveTheQuestionWithoutAnotherOpen() {
        val sample = SampleObject()
        val view = assertNotNull(sample.scene.lastViewer)
        sample.present()
        sample.state.question(sample.question)
        sample.opening.move(CameraStep.RIGHT)
        assertEquals(-STEP, view.yaw, EPSILON)
        sample.opening.move(CameraStep.RESET)
        assertEquals(STRAIGHT, view.yaw, EPSILON)
        view.fail("timeout")
        sample.opening.update(view.state.value, SampleObject.FRAME)
        assertEquals(ViewerPhase.STILLS, sample.state.phase)
        assertTrue(sample.state.acceptsParts)
        assertTrue(view.closed)
    }

    @Test
    fun onlyTheDeclaredModelKeyCreatesAViewerSlot() {
        val sample = SampleObject(enabled = false)
        val source = PinSource("row", "Log", null, "day")
        val held = HeldPin("entry", "Object", "Painted box", source, false)

        fun detail(key: String?) = PinDetail(held, "evening", emptyList(), key)
        assertNull(detail(null).objectSlot { error("ordinary detail") })
        assertNull(detail("other").objectSlot { sample.pin })
        assertNotNull(detail("box").objectSlot { sample.pin })
        assertNull(sample.scene.lastViewer)
    }

    @Test
    fun somewhereElseCannotChooseARealPartWithTheSameId() {
        val authored = "__elsewhere__"
        val parts =
            listOf(
                ModelHotspot("front", RegionId(authored), SampleObject.RADIUS, "Front face"),
                ModelHotspot("back", RegionId("${authored}_"), SampleObject.RADIUS, "Back face"),
            )
        val model = ModelRef(AssetId("box"), hotspots = parts)
        val pin = ObjectPin(ObjectDescription("Box", "Cube"), model, emptyList(), FakeScene3d())
        val question = HotspotQuestion(SampleObject.QUESTION, model.asset, pin.parts.keys + pin.miss)
        val submitted = mutableListOf<Input.Submit>()
        val opening =
            ObjectSession(pin, false, true, SampleObject.FULL) { token, asset, region ->
                token.submission(question, asset, region)?.let(submitted::add)
            }
        opening.state.question(question)
        assertTrue(opening.options.choose(opening.options.choices.indices.first))
        opening.state.confirm()
        assertTrue(opening.options.choose(opening.options.choices.lastIndex))
        opening.state.confirm()
        assertTrue(pin.miss !in pin.parts)
        val expected =
            listOf(authored, pin.miss).map { Input.Submit(SampleObject.QUESTION, Target.Hotspot(model.asset, it)) }
        assertEquals(expected, submitted)
        opening.state.dispose()
    }

    @Test
    fun refusalDoesNotTouchTheRenderer() {
        for (sample in listOf(
            SampleObject(Availability.Unavailable("policy")),
            SampleObject(enabled = false),
            SampleObject(eligible = false),
            SampleObject(allowance = OFF),
        )) {
            assertNull(sample.scene.lastViewer)
            assertEquals(ViewerPhase.STILLS, sample.state.phase)
        }
    }

    private companion object {
        const val START = 0L
        const val OFF = 0
        const val FADE = 180L
        const val OPAQUE = 1f
        const val TRANSPARENT = 0f
        const val STEP = 15.0
        const val STRAIGHT = 0.0
        const val EPSILON = 0.0001
    }
}
