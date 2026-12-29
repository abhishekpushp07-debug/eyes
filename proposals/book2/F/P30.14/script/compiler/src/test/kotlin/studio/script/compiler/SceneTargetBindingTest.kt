package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.SceneBinding
import studio.script.compiler.bind.SceneTargetBinding
import studio.script.model.PlaceDef
import studio.script.model.ir.Target.Hotspot

class SceneTargetBindingTest {
    private val ref = SourceRef("sample", 8)
    private val main = AssetId("wide")
    private val detail = AssetId("detail")
    private val place = PlaceDef(PlaceId("room"), "Room", main)
    private val scene = SceneBinding(0, null, place.id, null, "in-hand", "free", "none", ref)
    private val labels = listOf("right", "left", "centre")
    private val picks = labels.map { Hotspot(main, it) }

    private fun bind(
        block: SceneBinding = scene,
        asset: AssetId? = null,
        targets: List<Hotspot> = picks,
        art: Set<AssetId> = emptySet(),
        threads: Map<Int, ThreadId> = emptyMap(),
        declared: List<String> = labels,
    ) = SceneTargetBinding.bind(
        SceneBinding.bind(
            listOf(Item.Choice("?", emptyList(), ref)), mapOf(place.id to place), listOf(block), threads,
        ) { null }.getOrNull()!!.single(),
        0, place, asset, targets, mapOf(main to declared, detail to listOf("right")), art, ref,
    )

    @Test fun missingArtRetainsOptionZeroAndAllRows() {
        val expected = mapOf("right" to 0, "left" to 1, "centre" to 2)
        assertEquals(SceneTargetBinding.Bound(expected, true), bind().getOrNull())
        assertEquals(SceneTargetBinding.Bound(expected, false), bind(art = setOf(main)).getOrNull())
    }

    @Test fun overrideReplacesBothPictureAndRegionTable() {
        assertEquals("BIND_SCENE_HOTSPOT_ASSET", bind(asset = detail).problemsOrEmpty().single().message)
        val result = bind(asset = detail, targets = listOf(Hotspot(detail, "right")), art = setOf(main))
        assertEquals(SceneTargetBinding.Bound(mapOf("right" to 0), true), result.getOrNull())
        val wrong = bind(asset = detail, targets = listOf(Hotspot(detail, "left")))
        assertEquals("BIND_SCENE_HOTSPOT_REGION", wrong.problemsOrEmpty().single().message)
    }

    @Test fun awayAndReroutedChoicesAreIneligible() {
        assertEquals("BIND_SCENE_AWAY_TARGETS", bind(scene.copy(phone = "away")).problemsOrEmpty().single().message)
        val chat = bind(threads = mapOf(0 to ThreadId("chat")))
        assertEquals("BIND_SCENE_TARGET_CONTEXT", chat.problemsOrEmpty().single().message)
    }

    @Test fun aRegionMustResolveExactlyOnceEvenWithoutPixels() {
        for (table in listOf(labels.drop(1), labels + "right")) {
            assertEquals("BIND_SCENE_HOTSPOT_REGION", bind(declared = table).problemsOrEmpty().single().message)
        }
        assertEquals("BIND_TARGET_SHARED", bind(targets = picks + picks.first()).problemsOrEmpty().single().message)
    }
}
