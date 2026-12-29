package studio.script.model.story

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.kernel.AssetId
import studio.script.model.CanonicalJson
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FieldTest {
    private val raid =
        FieldScene(
            FieldBrief.Raid(
                "yard",
                mapOf("front" to "Front door", "back" to "Back door"),
                listOf(FieldBrief.Unit("one", "Unit 1", 2, mapOf("front" to 1, "back" to 3))),
            ),
            FieldTruth.Raid(listOf(FieldTruth.Runner("the man inside", 2, listOf("back", "front"), 1))),
            listOf(RadioCall("held.back", "Unit 1", "We have him.")),
        )

    @Test
    fun `an order survives the way through an answer`() {
        val order = Order(listOf(Order.Move("front", "one"), Order.Move("back", "two")))
        assertEquals(order, Order.of(order.target()))
        assertEquals("two", order["back"])
        assertNull(order["roof"])
        assertEquals(Order(emptyList()), Order.of(Target.Sequence(emptyList())))
    }

    @Test
    fun `an answer that is no order is refused whole`() {
        val order = Order(listOf(Order.Move("front", "one"))).target()
        assertNull(Order.of(Target.Pick(3)))
        assertNull(Order.of(Target.Sequence(order.items + Target.Pick(3))))
        assertNull(Order.of(Target.Sequence(order.items, openTail = true)))
    }

    @Test
    fun `a scene is as good as its worst part`() {
        assertEquals(Degree.CLEAN, Degree.CLEAN and Degree.CLEAN)
        assertEquals(Degree.COSTLY, Degree.COSTLY and Degree.CLEAN)
        assertEquals(Degree.LOST, Degree.COSTLY and Degree.LOST)
    }

    @Test
    fun `every kind of scene keeps its data in the pack`() {
        val watch =
            FieldScene(
                FieldBrief.Watch(AssetId("gate-view"), 3, listOf(FieldBrief.Sight(12, "A van stops."))),
                FieldTruth.Watch(listOf(FieldTruth.Window(10, 14, Degree.CLEAN))),
            )
        val follow =
            FieldScene(
                FieldBrief.Follow("lane", listOf(FieldBrief.Corner("shop", "He slows down.", mapOf("left" to "Left")))),
                FieldTruth.Follow(listOf(FieldTruth.Turn("left", crowded = true)), sight = 2, patience = 2),
            )
        for (scene in listOf(raid, watch, follow)) {
            val table = FieldTable(mapOf(7 to scene))
            val bytes = CanonicalJson.encode(FieldTable.serializer(), table).decodeToString()
            assertEquals(table, Json.decodeFromString(FieldTable.serializer(), bytes))
        }
        assertFailsWith<IllegalArgumentException> {
            Json.decodeFromString(FieldScene.serializer(), """{"brief":{"type":"raid"},"truth":{"type":"raid"}}""")
        }
    }

    @Test
    fun `a step names the way and the distance`() {
        assertEquals("left.near", FieldBrief.step("left", near = true))
        assertEquals("left.far", FieldBrief.step("left", near = false))
    }
}
