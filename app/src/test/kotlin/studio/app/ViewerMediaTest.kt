package studio.app

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.EngineApi
import studio.kernel.Hash
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.pack.TitlePack
import studio.ui.kit.effects.DeviceTier
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class ViewerMediaTest {
    private val titleId = TitleId("sample")
    private val pin = PinId("item")
    private val other = PinId("other")
    private val bytes = "fixture".encodeToByteArray()
    private val hash = Hash.sha256(bytes)
    private val api = EngineApi.CURRENT
    private val title =
        TitlePack(
            TitleManifest(titleId, "Test", EPISODE, api, seasons = emptyList()),
            Cast(emptyList()),
            emptyMap(),
            CatalogEntry(titleId, "Test", EPISODE, "", null, emptyList(), api),
            emptyMap(),
            listOf("box", "front", "back").associateWith { hash.hex },
            true,
        )
    private val media =
        listOf(
            AssetRef("box", "model", false, hash = hash.hex, op = SITE),
            AssetRef("front", "image", false, hash = hash.hex, op = SITE),
            AssetRef("back", "image", false, hash = hash.hex, op = SITE),
        )

    private fun episode(
        refs: List<AssetRef> = media,
        earlier: PinId = other,
        id: TitleId = titleId,
    ): EpisodePack =
        EpisodePack(
            PackHeader(
                id,
                SeasonId("s1"),
                EPISODE,
                "Test",
                StoryDate(YEAR, MONTH, DAY),
                "",
                release = true,
                assetRefs = refs,
            ),
            listOf(Op.Grant(earlier), Op.Grant(pin)),
            pins = listOf(PinDef(pin, "Box", "Cube"), PinDef(other, "Other", "Item")),
            direction = mapOf("model.$SITE" to JsonObject(mapOf("asset" to JsonPrimitive("box")))),
        )

    @Test
    fun readsOnlyTheModelAtTheSelectedSiteWithItsExpectedDigest() {
        val selected = assertNotNull(episode().viewerGrant(title, pin))
        assertEquals(SITE, selected.pc)
        assertEquals(listOf(AssetId("front"), AssetId("back")), selected.photos)
        val data =
            selected.read(AssetId("box")) { id, expected ->
                assertEquals(AssetId("box"), id)
                assertEquals(hash, expected)
                bytes.inputStream()
            }
        assertContentEquals(bytes, data)
        assertFailsWith<IllegalArgumentException> {
            selected.read(AssetId("other")) { _, _ -> error("Wrong model was opened") }
        }
        assertFailsWith<IllegalArgumentException> { selected.read(selected.model) { _, _ -> null } }
        assertFailsWith<IllegalArgumentException> {
            selected.read(selected.model) { _, _ -> ByteArray(OVER_LIMIT).inputStream() }
        }
    }

    @Test
    fun unrelatedAmbiguousOrUnverifiedGrantsStayOrdinary() {
        assertNull(episode().viewerGrant(title, other))
        assertNull(episode(earlier = pin).viewerGrant(title, pin))
        assertNull(episode(id = TitleId("another")).viewerGrant(title, pin))
        assertNull(episode(media.filterNot { it.id == "back" }).viewerGrant(title, pin))
        for (ref in media) {
            val modified = media.map { if (it == ref) it.copy(hash = null) else it }
            assertNull(episode(modified).viewerGrant(title, pin))
            assertNull(episode().viewerGrant(title.copy(assets = title.assets - ref.id), pin))
            val mismatch = title.assets + (ref.id to Hash.sha256(byteArrayOf()).hex)
            assertNull(episode().viewerGrant(title.copy(assets = mismatch), pin))
            val placeholder = media.map { if (it == ref) it.copy(placeholder = true) else it }
            assertNull(episode(placeholder).viewerGrant(title, pin))
        }
    }

    @Test
    fun reusedStillsMustResolveToOneVerifiedImageAcrossEverySite() {
        val still = media.single { it.id == "front" }
        val earlier = still.copy(op = SITE.dec())
        val shared = episode(media + earlier)
        assertNotNull(shared.viewerGrant(title, pin))
        val images = title.comparisonImages(shared)
        assertEquals(assertNotNull(title.resolve(still)), images[still.id])
        assertNull(images["box"])
        assertNull(title.comparisonImages(episode(id = TitleId("another")))[still.id])

        val rejected =
            listOf(
                earlier.copy(kind = "model"),
                earlier.copy(hash = Hash.sha256(byteArrayOf()).hex),
                earlier.copy(hash = null),
                earlier.copy(placeholder = true),
            )
        for (invalid in rejected) {
            for (refs in listOf(media + invalid, listOf(invalid) + media)) {
                val mixed = title.comparisonImages(episode(refs))
                assertNull(mixed[still.id])
                assertNotNull(mixed["back"])
            }
        }
    }

    @Test
    fun switchesTierOnlyAtTheNextOpeningOfTheSameDetail() {
        val created = mutableListOf<DeviceTier>()
        val released = mutableListOf<DeviceTier>()
        var tier = DeviceTier.LOW
        val scene =
            TierScene({ tier }) { selected ->
                created += selected
                object : Scene3d by FakeScene3d(), AutoCloseable {
                    override fun close() {
                        released += selected
                    }
                }
            }
        val model = ModelRef(AssetId("box"))
        tier = DeviceTier.HIGH
        val viewer = scene.open(model)
        assertEquals(DeviceTier.HIGH, created.last())
        val active = scene.availability
        tier = DeviceTier.STANDARD
        assertSame(active, scene.availability)
        assertEquals(listOf(DeviceTier.LOW), released)
        viewer.close()
        scene.open(model).close()
        assertEquals(DeviceTier.STANDARD, created.last())
        scene.open(model).close()
        scene.close()
        scene.close()
        assertEquals(listOf(DeviceTier.LOW, DeviceTier.HIGH, DeviceTier.STANDARD), created)
        assertEquals(created, released)
    }

    /** Whoever forgets to pass this on gets the answer of a scene without rooms, and every phone turns pictures. */
    @Test
    @Suppress("MagicNumber") // Two metres each way.
    fun aRoomOpensInTheSceneOfTheTierToo() {
        val scenes = mutableMapOf<DeviceTier, FakeScene3d>()
        var tier = DeviceTier.LOW
        val scene =
            TierScene({ tier }) { selected ->
                val drawn = FakeScene3d().also { scenes[selected] = it }
                object : Scene3d by drawn, AutoCloseable {
                    override fun close() = Unit
                }
            }
        tier = DeviceTier.HIGH
        val stand = PlaceStand("a", ScenePoint(1.0, 1.0, -1.0), 0.0)
        val levels = listOf(PlaceLevel("low", 0.0, 2.0))
        val room = PlaceScene(AssetId("room"), ScenePoint(2.0, 2.0, 2.0), levels, listOf(stand), emptyList())
        val opened = scene.openPlace(room)
        assertSame<Any?>(opened, scenes.getValue(DeviceTier.HIGH).lastPlace)
        assertNull(scenes.getValue(DeviceTier.LOW).lastPlace)
    }

    private companion object {
        const val OVER_LIMIT = 700_001
        const val EPISODE = 1
        const val SITE = 1
        const val YEAR = 2028
        const val MONTH = 1
        const val DAY = 1
    }
}
