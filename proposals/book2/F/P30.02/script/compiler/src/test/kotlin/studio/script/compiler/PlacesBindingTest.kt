package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.PlaceId
import studio.kernel.Slug
import studio.kernel.SourceRef
import studio.script.compiler.bind.PlacesBinding
import studio.script.model.Grade
import studio.script.model.PlaceDef
import studio.script.model.SpotDef

class PlacesBindingTest {
    private val registry = (1..7).map { "Room $it" }.associateBy { PlaceId(Slug.of(it)) }
    private val row = mapOf("id" to "room-2", "name" to "Room 2")
    private val spot = mapOf("id" to "entry", "name" to "Entry")
    private val ref = SourceRef("places.toml", 4)
    private fun bind(vararg rows: Map<String, Any>) = PlacesBinding.bind(registry, rows.map { ref to it })

    @Test
    fun sparseFilePreservesRegistryOrderAndDefaults() {
        val result = bind(row + mapOf("backdrop" to "wall", "depth" to "height", "ambient" to "air",
            "spots" to listOf(spot), "grade" to "night")).getOrNull()!!
        assertEquals(registry.keys.toList(), result.map { it.id })
        assertEquals(7, result.size)
        assertNull(result.first().backdrop)
        assertEquals(Grade.INTERIOR, result.first().grade)
        assertEquals("wall", result[1].backdrop?.value)
        assertEquals("height", result[1].depth?.value)
        assertEquals("air", result[1].ambient)
        assertEquals(Grade.NIGHT, result[1].grade)
        assertEquals(listOf(SpotDef("entry", "Entry")), result[1].spots)
    }

    @Test
    fun missingFileHasNoArt() {
        assertEquals(registry.map { (id, name) -> PlaceDef(id, name) }, bind().getOrNull())
    }

    @Test
    fun unvisitedPlaceRejectsWholeFileAtSource() {
        val result = bind(row, row + ("id" to "elsewhere"))
        assertNull(result.getOrNull())
        val error = result.problemsOrEmpty().single()
        assertEquals("BIND_PLACE_UNKNOWN", error.message)
        assertEquals(ref, error.ref)
    }

    @Test
    fun rejectsBriefsAndDisplayNameSubstitution() {
        for (field in listOf("description", "name", "ambient", "depth", "backdrop")) {
            assertNull(bind(row + (field to "unrelated prose")).getOrNull())
        }
        assertNull(bind(row + ("spots" to listOf(spot + ("description" to "extra")))).getOrNull())
    }

    @Test
    fun rejectsDuplicatePlacesAndLocalSpots() {
        assertEquals("BIND_PLACE_DUPLICATE", bind(row, row).problemsOrEmpty().single().message)
        val bad = row + ("spots" to listOf(spot, spot))
        assertEquals("BIND_SPOT_DUPLICATE", bind(bad).problemsOrEmpty().single().message)
    }

    @Test
    fun malformedOptionalValuesCannotFallBack() {
        for ((key, value) in mapOf("depth" to 1, "backdrop" to false, "ambient" to "", "grade" to "midday",
            "spots" to listOf(spot, "bad"))) {
            assertNull(bind(row + (key to value)).getOrNull(), key)
        }
    }

}
