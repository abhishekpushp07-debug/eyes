package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.Problem
import studio.script.compiler.assets.Extensions
import studio.script.compiler.assets.GlbInspector
import studio.script.compiler.assets.Inspection
import studio.script.compiler.assets.PlaceBudget
import studio.script.compiler.assets.TextureInfo
import studio.script.compiler.bind.CameraBinding
import studio.script.compiler.bind.ModelBinding
import studio.script.compiler.bind.ModelIssue
import studio.script.compiler.bind.ModelSource
import studio.script.compiler.bind.validate
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.RoomPoint
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandPictures
import studio.script.model.scene.StandingPoint
import studio.testkit.Fixtures
import java.nio.file.Files

@Suppress("MagicNumber") // Sizes of one made up room.
internal class PlaceBudgetTest {
    private fun asset(name: String) = requireNotNull(AssetId.of(name).getOrNull())

    private val pictures = StandPictures(StandPicture(asset("cell-a")), StandPicture(asset("cell-a-round")))
    private val stand = StandingPoint("a", "A", RoomPoint("ground", PlanPoint(10, 10), 160), 0, pictures)
    private val place =
        PlaceRef(
            asset("cell"),
            "Cell",
            listOf(FloorPlan("ground", PlanFrame(400, 300, 0, 0, 250), emptyList())),
            listOf(stand),
        )

    private val glb = placeBytes()
    private val model = GlbInspector.inspect(glb) as Inspection.Model
    private val texture = TextureInfo(PlaceBudget.TEXTURE_SIDE, PlaceBudget.TEXTURE_SIDE, "image/ktx2")

    private fun inside(change: (Inspection.Model) -> Inspection) = PlaceBudget.inside(place, change(model))

    @Test
    fun aFullPlacePassesAndOneMoreOfAnythingIsNamed() {
        assertEquals(1, model.mesh.draws)
        val full =
            model.copy(
                mesh = model.mesh.copy(triangles = PlaceBudget.TRIANGLES, draws = PlaceBudget.DRAWS),
                surface = model.surface.copy(materials = PlaceBudget.MATERIALS, textures = listOf(texture)),
            )
        assertEquals(emptyList<String>(), PlaceBudget.inside(place, full))
        val over =
            mapOf(
                "60001 of 60000 triangles" to full.copy(mesh = full.mesh.copy(triangles = 60_001)),
                "41 of 40 draws" to full.copy(mesh = full.mesh.copy(draws = 41)),
                "5 of 4 materials" to full.copy(surface = full.surface.copy(materials = 5)),
            )
        for ((sentence, broken) in over) {
            val said = PlaceBudget.inside(place, broken).single()
            assertTrue(said, said.startsWith("cell.glb has $sentence. "))
        }
        val wide = inside { it.copy(surface = it.surface.copy(textures = listOf(texture.copy(width = 4096)))) }
        assertEquals(listOf("4096 of 2048 pixels", "44739242 of 24000000 bytes"), wide.map { it.counted() })
        val two = inside { it.copy(surface = it.surface.copy(textures = listOf(texture, texture))) }
        assertEquals(listOf("2 of 1 textures", "44739242 of 24000000 bytes"), two.map { it.counted() })
    }

    @Test
    fun whatTheAppCannotReadIsRefused() {
        val unread = setOf("KHR_draco_mesh_compression")
        val foreign = inside { it.copy(extensions = Extensions(unread, unread)) }
        assertEquals(listOf("cell.glb needs KHR_draco_mesh_compression. Export without it"), foreign)
        for (names in listOf(listOf("box", null), listOf("level.ground", "box", "level.ground"))) {
            val said = inside { it.copy(nodes = it.nodes.copy(names = names)) }.single()
            assertEquals("cell.glb needs one node each for level.ground. Keep the names of the template", said)
        }
        val plain =
            inside { it.copy(surface = it.surface.copy(textures = listOf(texture.copy(mimeType = "image/png")))) }
        assertEquals("cell.glb needs its texture as KTX2 with Basis inside", plain.single())
        assertTrue(
            PlaceBudget.inside(place, GlbInspector.inspect(byteArrayOf())).single().startsWith("cell.glb is broken"),
        )
    }

    @Test
    fun theFilesAreWeighedOneByOneAndTogether() {
        fun weigh(vararg sizes: Pair<String, Int>): List<String> =
            PlaceBudget.problems(place) { name ->
                if (name ==
                    "cell.glb"
                ) {
                    glb
                } else {
                    sizes.toMap()[name]?.let(::ByteArray)
                }
            }
        val limits = arrayOf("cell-a.webp" to 150_000, "cell-a-round.webp" to 250_000)
        assertEquals(emptyList<String>(), weigh(*limits))
        val heavier = limits.map { (name, size) -> name to size + 1 }.toTypedArray()
        assertEquals(listOf("150001 of 150000 bytes", "250001 of 250000 bytes"), weigh(*heavier).map { it.counted() })
        val whole = weigh("cell-a.webp" to 3_000_000).first()
        assertTrue(whole, whole.startsWith("cell with its pictures has "))
    }

    @Test
    fun anObjectKeepsItsOwnLimit() {
        val pin = requireNotNull(PinId.of("P05").getOrNull())
        val stills = listOf(asset("one"), asset("two"))
        val held = ModelBinding<String>(ModelSource(pin, place.id, "desk"), camera, emptyList(), stills)
        val images = stills.associateWith { emptySet<String>() }

        fun weighed(bytes: Int) =
            held.validate(model.copy(size = model.size.copy(bytes = bytes)), images, PlaceBudget.understood)
        assertEquals(emptySet<ModelIssue>(), weighed(700_000))
        assertEquals(setOf(ModelIssue.ASSET_MODEL_BUDGET), weighed(700_001))
    }

    @Test
    fun theArtistsCheckerReadsTheSameNumbers() {
        val file = Fixtures.repoRoot().resolve("tools/place/budget.json")
        assumeTrue("tools/place/budget.json comes with P68.07", Files.exists(file))
        val numbers =
            mapOf(
                "bytes" to PlaceBudget.BYTES,
                "triangles" to PlaceBudget.TRIANGLES,
                "draws" to PlaceBudget.DRAWS,
                "materials" to PlaceBudget.MATERIALS,
                "textures" to PlaceBudget.TEXTURES,
                "textureSide" to PlaceBudget.TEXTURE_SIDE,
                "textureMemory" to PlaceBudget.TEXTURE_MEMORY,
                "roundBytes" to PlaceBudget.ROUND_BYTES,
                "stillBytes" to PlaceBudget.STILL_BYTES,
            ).mapValues { (_, limit) -> JsonPrimitive(limit) }
        val names = JsonArray(PlaceBudget.understood.sorted().map(::JsonPrimitive))
        assertEquals(
            numbers + ("extensions" to names),
            Json.parseToJsonElement(Files.readString(file)).jsonObject.toMap(),
        )
    }

    @Test
    fun theStoreRoomPasses() {
        val title = Fixtures.repoRoot().resolve("titles/_fixtures/p68")
        assumeTrue("The model comes with P68.07", placeFiles(title)("storeroom.glb") != null)
        assertEquals(emptyList<Problem>(), bindStoreRoom(title).problemsOrEmpty())
    }

    /** From "cell.glb has 5 of 4 materials. Way out" only the count, the limit and the unit. */
    private fun String.counted(): String =
        substringAfter(" has ")
            .split(' ')
            .take(4)
            .joinToString(" ")
            .removeSuffix(".")

    private companion object {
        val camera = CameraBinding(0.0, 0.0, 4.0, 1.0..9.0)
    }
}

/** The fixture model with the one node a place of one floor needs. */
internal fun placeBytes(): ByteArray = modelBytes(layout = ModelLayout(mesh = """0},{"name":"level.ground""""))
