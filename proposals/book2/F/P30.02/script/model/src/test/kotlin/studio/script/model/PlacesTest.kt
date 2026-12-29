package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import studio.kernel.PlaceId

class PlacesTest {
    @Test
    fun snapshotSpotsAtConstruction() {
        val source = mutableListOf(SpotDef("entry", "Entry"))
        val def = PlaceDef(PlaceId("room-2"), "Room 2", spots = source)
        source.clear()
        assertEquals("Entry", def.spots.single().name)
        assertFailsWith<UnsupportedOperationException> { (def.spots as MutableList).clear() }
    }

    @Test
    fun displayFieldsOnly() {
        fun fields(type: Class<*>) = type.declaredFields.filterNot {
            java.lang.reflect.Modifier.isStatic(it.modifiers)
        }.map { it.name }.toSet()
        assertEquals(setOf("id", "name", "backdrop", "depth", "ambient", "grade", "spots"), fields(PlaceDef::class.java))
        assertEquals(setOf("id", "name"), fields(SpotDef::class.java))
    }
}
