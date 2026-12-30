package studio.render.scene3d

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.filament.Accounting
import studio.render.scene3d.filament.ModelPreflight
import studio.render.scene3d.filament.PlacePreflight
import studio.render.scene3d.filament.Resources
import studio.render.scene3d.filament.SceneFault
import studio.render.scene3d.filament.TextureCaps
import studio.render.scene3d.filament.node
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val BASIS = "KHR_texture_basisu"

@Suppress("MagicNumber") // Bytes, triangles and sides around the limits of a place.
internal class PlacePreflightTest {
    private val caps = TextureCaps(astc = false, etc2 = true, maxAnisotropy = 1)
    private val preflight = PlacePreflight(caps, false, room.levels)

    /** The parts of a file that a limit speaks of. One draw for each level is the least. */
    private data class House(
        val nodes: List<String> = room.levels.map { it.node },
        val file: Sizes = Sizes(),
        val needs: List<String> = listOf(BASIS, "KHR_materials_unlit"),
        val atlases: Int = 1,
        val mode: Int = 4,
    )

    private data class Sizes(
        val draws: Int = 1,
        val triangles: Int = 30_000,
        val materials: Int = 1,
        val side: Int = 2048,
        val bytes: Int = 0,
    )

    private fun refused(house: House): SceneFault {
        assertThrows(IllegalArgumentException::class.java) { preflight.inspect(house.glb()) }
        return preflight.failure
    }

    @Test
    fun aPlaceMayBeAsLargeAsItsBudgetAndNotOneStepLarger() {
        val largest = Sizes(draws = 20, triangles = 1500, materials = 4, bytes = 3_000_000)
        assertEquals(5_592_432L, preflight.inspect(House(file = largest).glb()).bytes)
        val tooLarge =
            listOf(
                largest.copy(bytes = 3_000_004),
                largest.copy(draws = 21, triangles = 100),
                largest.copy(triangles = 1501),
                largest.copy(materials = 5),
            )
        for (file in tooLarge) assertEquals("$file", SceneFault.MODEL, refused(House(file = file)))
        assertEquals(SceneFault.TEXTURE_BUDGET, refused(House(file = largest.copy(side = 4096))))
        assertEquals(SceneFault.EXTENSION, refused(House(needs = listOf(BASIS, "KHR_lights_punctual"))))
    }

    /** Each of these is small enough alone. A phone holds all of them at once. */
    @Test
    fun allPicturesTogetherStayInsideTheirBudget() {
        assertEquals(4 * 5_592_432L, preflight.inspect(House(atlases = 4).glb()).bytes)
        assertEquals(SceneFault.TEXTURE_BUDGET, refused(House(atlases = 5)))
    }

    /** A strip draws far more triangles than its indices tell. */
    @Test
    fun trianglesAreCountedOnlyWhereTheyAreListed() {
        for (mode in listOf(5, 6)) assertEquals(SceneFault.MODEL, refused(House(mode = mode)))
    }

    @Test
    fun everyLevelHasItsOwnNode() {
        assertEquals("level.low", PlaceLevel("low", 0.0, 2.5).node)
        assertEquals(SceneFault.MODEL, refused(House(listOf("level.low"))))
        val light = Sizes(triangles = 100)
        assertEquals(SceneFault.MODEL, refused(House(listOf("level.low", "level.high", "level.low"), light)))
        assertEquals(SceneFault.MODEL, refused(House(listOf("low", "high"))))
    }

    @Test
    fun anObjectKeepsItsOwnSmallerLimits() {
        val inHand = ModelPreflight(caps, false)
        val size = Sizes(side = 1024, bytes = 700_000)
        val thing = House(file = size, needs = listOf(BASIS))
        val largest = thing.glb()
        inHand.inspect(largest)
        val oneMore = largest + 0
        ByteBuffer.wrap(oneMore).order(ByteOrder.LITTLE_ENDIAN).putInt(8, oneMore.size)
        assertEquals(700_001, oneMore.size)
        for (file in listOf(
            oneMore,
            thing.copy(file = size.copy(side = 2048)).glb(),
            thing.copy(needs = House().needs).glb(),
        )) {
            assertThrows(IllegalArgumentException::class.java) { inHand.inspect(file) }
        }
    }

    @Test
    fun theStoreRoomPasses() {
        val folder = File("../../titles/_fixtures/p68/assets/place")
        val floors = Json.parseToJsonElement(folder.resolve("storeroom.json").readText()).jsonObject.getValue("floors")
        val levels =
            floors.jsonArray.map(JsonElement::jsonObject).map { floor ->
                val frame = floor.getValue("frame").jsonObject
                val (base, height) = listOf("base", "height").map { frame.getValue(it).jsonPrimitive.double / 100 }
                PlaceLevel(floor.getValue("id").jsonPrimitive.content, base, height)
            }
        val known = listOf(PlaceLevel("ground", 0.0, 2.5), PlaceLevel("loft", 2.65, 2.0))
        assertEquals("PlaceLifecycleTest has these numbers too", known, levels)
        val plan = PlacePreflight(caps, false, levels).inspect(folder.resolve("storeroom.glb").readBytes())
        assertTrue(plan.bytes in 1L..24_000_000L)
    }

    @Test
    fun aPlaceIsAccountedWithoutALightAndGivesEverythingBack() {
        val counts = Accounting()
        val released = mutableListOf<String>()
        val live = Resources(assets = 1, textures = 1, materials = 1, entities = 26, textureBytes = 5_592_432)
        val viewer = counts.track(null, live) { released += "place" }
        assertEquals(live, counts.live)
        repeat(2) { viewer.close() }
        assertEquals(Resources(), counts.live)
        assertTrue(counts.releaseIdle { released += "engine" })
        assertEquals(listOf("place", "engine"), released)
    }

    private fun House.glb(): ByteArray {
        val textures = List(atlases) { """{"extensions":{"$BASIS":{"source":0}}}""" }
        val names = nodes.joinToString { """{"name":"$it","mesh":0}""" }
        val parts = List(file.draws) { """{"indices":0,"material":0,"mode":$mode}""" }
        val needed = needs.joinToString { "\"$it\"" }
        val json =
            """
            {"asset":{"version":"2.0"},"buffers":[{"byteLength":$BINARY}],"accessors":[{"count":${file.triangles * 3}}],
             "bufferViews":[{"buffer":0,"byteLength":$BINARY}],"images":[{"bufferView":0,"mimeType":"image/ktx2"}],
             "textures":$textures,"materials":${List(file.materials) { "{}" }},
             "meshes":[{"primitives":$parts}],"nodes":[$names],"extensionsRequired":[$needed]}
            """.trimIndent()
        val padded = maxOf((json.length + 3) / 4 * 4, file.bytes - OVERHEAD - BINARY)
        val text = json.padEnd(padded).encodeToByteArray()
        val out = ByteBuffer.allocate(OVERHEAD + text.size + BINARY).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(0x46546c67).putInt(2).putInt(out.capacity())
        out.putInt(text.size).putInt(0x4e4f534a).put(text)
        out.putInt(BINARY).putInt(0x004e4942).put(atlas(file.side))
        return out.array()
    }

    /** The head of a KTX2 file with all its smaller pictures, in UASTC without a second compression. */
    private fun atlas(side: Int): ByteArray {
        val out = ByteBuffer.allocate(BINARY).order(ByteOrder.LITTLE_ENDIAN)
        out.putLong(-0x44cfcddfa7abb455L).putInt(0x0a1a0a0d)
        val levels = Int.SIZE_BITS - side.countLeadingZeroBits()
        for (word in listOf(0, 1, side, side, 0, 0, 1, levels, 0, DESCRIPTOR, 16)) out.putInt(word)
        out.put(DESCRIPTOR + 12, 166.toByte()).put(DESCRIPTOR + 14, 2.toByte())
        return out.array()
    }

    private companion object {
        const val OVERHEAD = 28
        const val BINARY = 512
        const val DESCRIPTOR = 400
    }
}
