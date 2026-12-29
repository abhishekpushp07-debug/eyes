package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.SeasonId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
class EditTableTest {
    @Test
    fun theRowsComeBackEqualAndDamagedOnesAreAbsent() {
        fun at(pc: Int) = StoryLine(SeasonId("winter"), 1, pc)
        val table = EditTable(listOf(Edit(at(2), at(1)), Edit(at(3), at(1))))
        assertEquals(table, EditTable.TABLE.decode(EditTable.TABLE.encode(table)))
        assertNull(EditTable.TABLE.decode(JsonObject(mapOf("edit" to JsonPrimitive(1)))))
    }
}
