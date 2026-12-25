package studio.apps.evidence

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardClue
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.objectviewer.ObjectEntry
import studio.apps.evidence.objectviewer.ObjectStill
import studio.apps.evidence.objectviewer.ViewerPhase
import studio.apps.evidence.objectviewer.resolveHeldObject
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.PinDef
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectBindingTest {
    @Test
    fun closingBeforeTheFirstFrameForgetsTheViewerBeforeTheNextComposition() {
        val photos = boxImages()
        val pack = boxPack(photos)
        val pixels = photos.associate { it.asset to it.image }
        val scene = FakeScene3d()
        val pin = assertNotNull(pack.resolveHeldObject(pack.pins.single().id, scene, pixels))
        val held = sampleInventory(BACK).single().copy(player = false)
        val saved = BoardClue(held) { "active" }
        saved.preview("box", "front", false, FRONT)
        val board = BoardState(listOf(held))
        val clue = assertNotNull(BoardClue.restore(saved.save(), board) { "active" })
        val entry = ObjectEntry(pin, clue)
        entry.restore(true, SampleObject.FULL)
        val loading = assertNotNull(entry.opening)
        assertEquals(ViewerPhase.LOADING, loading.state.phase)
        entry.dismiss(loading, SampleObject.FRAME)
        assertEquals(listOf(held.key), clue.save())
        assertEquals(ViewerPhase.CLOSED, loading.state.phase)
        entry.closed()
        entry.open(false, SampleObject.FULL)
        entry.bind(assertNotNull(entry.opening), null)
        val next = clue.save()
        entry.dismiss(loading, SampleObject.FRAME)
        assertEquals(next, clue.save())
        entry.dispose()
    }

    @Test
    fun restoredPageHonoursFreshPolicyAndNeverReopensAClosedOrDifferentModel() {
        val images = boxImages()
        val pack = boxPack(images)
        val scene = FakeScene3d()
        val pixels = images.associate { it.asset to it.image }
        val pin = assertNotNull(pack.resolveHeldObject(pack.pins.single().id, scene, pixels))
        val held = sampleInventory(BACK).single().copy(player = false)
        val board = BoardState(listOf(held))
        val saved = BoardClue(held) { "active" }

        fun recover(allow: Boolean): ObjectEntry {
            val clue = assertNotNull(BoardClue.restore(saved.save(), board) { "active" })
            return ObjectEntry(pin, clue).apply { restore(allow, SampleObject.FULL) }
        }

        saved.preview("box", "front", false, FRONT)
        val disabled = recover(false)
        val first = assertNotNull(disabled.opening)
        disabled.bind(first, null)
        assertEquals(ViewerPhase.STILLS, first.state.phase)
        assertNull(first.state.answer)
        disabled.dispose()
        saved.preview("box", null, true, BACK)
        val stills = recover(true)
        assertEquals(BACK, assertNotNull(stills.opening).photos.index)
        stills.dispose()
        saved.preview("other", null, false, FRONT)
        assertNull(recover(true).opening)
        saved.closeViewer()
        assertNull(recover(true).opening)
        assertNull(scene.lastViewer)
    }

    @Test
    fun losingTheSurfaceKeepsThePendingPartButRetiresTheOldConfirmation() {
        val sample = SampleObject(images = boxImages())
        sample.present()
        sample.state.question(sample.question)
        sample.state.select("back")
        val oldConfirm = sample.state.answerAction(sample.state::confirm)
        val viewer = assertNotNull(sample.scene.lastViewer)
        viewer.detach()
        viewer.fail("SURFACE_TIMEOUT")
        sample.opening.update(viewer.state.value, SampleObject.FRAME)
        assertEquals(ViewerPhase.STILLS, sample.state.phase)
        assertTrue(viewer.closed)
        oldConfirm()
        assertTrue(sample.sent.isEmpty())
        assertEquals("back", sample.state.answer)
        assertEquals(BACK, sample.opening.photos.index)
        val newConfirm = sample.state.answerAction(sample.state::confirm)
        sample.opening.update(viewer.state.value, SampleObject.FRAME)
        newConfirm()
        assertEquals(listOf(sample.back), sample.sent)
        sample.state.dispose()
    }

    @Test
    fun aLateFailureCannotRearmAnExpiredAnswer() {
        val images = boxImages()

        fun verify(expire: (SampleObject) -> Unit) {
            val sample = SampleObject(images = images)
            sample.present()
            sample.state.question(sample.question)
            sample.state.select("back")
            val failure = ViewerState.Failed(sample.pin.model.asset, "SURFACE_TIMEOUT")
            expire(sample)
            sample.opening.update(failure, SampleObject.FRAME)
            assertNull(sample.state.answer)
            assertEquals(FRONT, sample.opening.photos.index)
            assertTrue(sample.sent.isEmpty())
            sample.state.dispose()
        }
        verify { it.state.dismissAnswer() }
        verify { it.state.question(null) }
        verify { it.state.beginPick() }
        verify { it.state.showStills() }
        verify { it.state.dispose() }
    }

    @Test
    fun aHeldPinNeedsItsOwnGrantAndEveryPhoto() {
        val photos = boxImages()
        val pixels = photos.associate { it.asset to it.image }
        val scene = FakeScene3d()
        val pack = boxPack(photos)
        val held = pack.pins.single().id
        val resolved = assertNotNull(pack.resolveHeldObject(held, scene, pixels))
        assertEquals("box", resolved.model.asset.value)
        assertNull(pack.resolveHeldObject(PinId("other"), scene, pixels, grantPc = FRONT))
        assertNull(pack.resolveHeldObject(held, scene, pixels, grantPc = BACK))
        assertNull(pack.resolveHeldObject(held, scene, pixels - photos.last().asset))
        assertNull(scene.lastViewer)
    }

    @Test
    fun repeatedGrantsNeverBorrowTheOtherBranchModel() {
        val photos = boxImages()
        val pixels = photos.associate { it.asset to it.image }
        val scene = FakeScene3d()
        val pack = boxPack(photos)
        val held = pack.pins.single().id
        val repeated =
            EpisodePack(
                pack.header,
                listOf(Op.Grant(held), Op.Grant(held)),
                pins = pack.pins,
                direction = pack.direction,
            )
        assertNull(repeated.resolveHeldObject(held, scene, pixels))
        assertNull(repeated.resolveHeldObject(held, scene, pixels, grantPc = BACK))
        assertNotNull(repeated.resolveHeldObject(held, scene, pixels, grantPc = FRONT))
        assertNull(scene.lastViewer)
    }
}

internal fun boxImages(): List<ObjectStill> =
    listOf("front", "back").map { side ->
        val file = Fixtures.repoRoot().resolve("titles/_fixtures/mini/assets/models/box-$side.webp")
        val image = requireNotNull(BitmapFactory.decodeFile(file.toString()))
        val region = ImageRegion(side, "circle", listOf(MIDDLE, MIDDLE, RADIUS), side)
        ObjectStill(AssetId(side), image.asImageBitmap(), PictureMetadata(side, listOf(region)))
    }

internal fun boxPack(images: List<ObjectStill>): EpisodePack {
    val refs =
        images.map { AssetRef(it.asset.value, "image", false, op = FRONT) } +
            AssetRef("box", "model", false, op = FRONT)
    val header =
        PackHeader(
            TitleId("sample"),
            SeasonId("s1"),
            EPISODE,
            "Sample",
            StoryDate(YEAR, MONTH, DAY),
            "",
            assetRefs = refs,
        )
    val pin = PinDef(PinId("sample"), "Painted box", "A cube")
    return EpisodePack(
        header,
        listOf(Op.Grant(pin.id)),
        pins = listOf(pin),
        direction = mapOf("model.0" to Json.parseToJsonElement(MODEL).jsonObject),
    )
}

private const val EPISODE = 1
private const val MONTH = 1
private const val DAY = 1
private const val YEAR = 2026
private const val MODEL = """{
  "asset":"box","distance":3.6,"nearest":1.2,"farthest":12,
  "hotspots":[{"node":"front","region":"front","radiusMm":30,"altLabel":"Front"}],
  "stills":[
    {"asset":"front","regions":[{"id":"front","shape":"circle","coords":[0.5,0.5,0.1]}]},
    {"asset":"back"}
  ]
}"""
private const val MIDDLE = 0.5
private const val RADIUS = 0.1
private const val FRONT = 0
private const val BACK = 1
