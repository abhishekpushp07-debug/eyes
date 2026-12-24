package studio.apps.evidence

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.objectviewer.ObjectStill
import studio.apps.evidence.objectviewer.resolveHeldObject
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectBindingTest {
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
