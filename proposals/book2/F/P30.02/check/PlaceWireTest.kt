package studio.script.compiler

import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import studio.kernel.PlaceId
import studio.kernel.SourceRef
import studio.script.compiler.bind.PlacesBinding
import studio.script.model.PlaceDef

class PlaceWireTest {
    private val registry = (1..7).associate { PlaceId("room-$it") to "Room $it" }
    private val ref = SourceRef("private-input", 3)
    private val table = mapOf(
        "id" to "room-3", "name" to "Room 3", "backdrop" to "wall", "depth" to "map",
        "ambient" to "rain", "grade" to "night",
        "spots" to listOf(mapOf("id" to "door", "name" to "Door")),
    )

    @Test
    fun sparseRegistryRoundTripsOnlyDisplayDataAndReferences() {
        val places = PlacesBinding.bind(registry, listOf(ref to table)).getOrNull()!!
        val codec = ListSerializer(PlaceDef.serializer())
        val wire = Json.encodeToString(codec, places)
        val rows = Json.parseToJsonElement(wire).jsonArray
        assertEquals(7, rows.size)
        assertFalse("private-input" in wire)
        assertEquals(setOf("id", "name", "backdrop", "depth", "ambient", "grade", "spots"), rows[2].jsonObject.keys)
        val spot = rows[2].jsonObject.getValue("spots").jsonArray.single()
        assertEquals(setOf("id", "name"), spot.jsonObject.keys)
        val decoded = Json.decodeFromString(codec, wire)
        assertEquals(registry.keys.toList(), decoded.map { it.id })
        assertEquals(places, decoded)
        assertFailsWith<UnsupportedOperationException> { (decoded[2].spots as MutableList).clear() }
    }

    @Test
    fun strictDecoderRefusesSpotBriefAndUnregisteredFields() {
        val place = PlacesBinding.bind(registry, listOf(ref to table)).getOrNull()!![2]
        val codec = PlaceDef.serializer()
        val wire = Json.encodeToString(codec, place)
        for (id in listOf("door", "room-3")) {
            val field = """"id":"$id""""
            val extra = wire.replace(field, """$field,"description":"private"""")
            assertFalse(extra == wire)
            assertFailsWith<SerializationException> { Json.decodeFromString(codec, extra) }
        }
    }
}
