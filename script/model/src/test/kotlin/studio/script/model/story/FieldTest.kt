package studio.script.model.story

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.kernel.AssetId
import studio.script.model.CanonicalJson
import studio.script.model.ir.ClaimId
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
                listOf(FieldBrief.Unit("one", "Unit 1", TWO, mapOf("front" to NEAR, "back" to FAR))),
            ),
            FieldTruth.Raid(listOf(FieldTruth.Runner("the man inside", TWO, listOf("back", "front"), NEAR))),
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

    /** The writer calls a door as he likes. The brief and the order have to mean the same one. */
    @Test
    fun `a door and a unit keep their letters`() {
        val order = Order(listOf(Order.Move("Gate A", "Unit 1"), Order.Move("gate a", "unit 1")))
        assertEquals(order, Order.of(order.target()))
        assertEquals("Unit 1", Order.of(order.target())?.get("Gate A"))
    }

    @Test
    fun `an answer that is no order is refused whole`() {
        val order = Order(listOf(Order.Move("front", "one"))).target()
        assertNull(Order.of(Target.Pick(NEAR)))
        assertNull(Order.of(Target.Sequence(order.items + Target.Pick(NEAR))))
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
                FieldBrief.Watch(AssetId("gate-view"), FAR, listOf(FieldBrief.Sight(SEEN, "A van stops."))),
                FieldTruth.Watch(listOf(FieldTruth.Window(OPENS, CLOSES, Degree.CLEAN))),
            )
        val follow =
            FieldScene(
                FieldBrief.Follow("lane", listOf(FieldBrief.Corner("shop", "He slows down.", mapOf("left" to "Left")))),
                FieldTruth.Follow(listOf(FieldTruth.Turn("left", crowded = true)), sight = TWO, patience = TWO),
            )
        for (scene in listOf(raid, watch, follow)) {
            val table = FieldTable(mapOf(QUESTION to scene))
            val bytes = CanonicalJson.encode(FieldTable.serializer(), table).decodeToString()
            assertEquals(table, Json.decodeFromString(FieldTable.serializer(), bytes))
        }
        assertFailsWith<IllegalArgumentException> {
            Json.decodeFromString(FieldScene.serializer(), """{"brief":{"type":"raid"},"truth":{"type":"raid"}}""")
        }
    }

    @Test
    fun `a post with something else than a word spoils the whole order`() {
        val good = Order(listOf(Order.Move("front", "one"))).target()
        val other = Target.Against(ClaimId("back"), Target.Pick(NEAR))
        assertNull(Order.of(Target.Sequence(good.items + other)))
    }

    @Test
    fun `the last word counts when a post was given twice`() {
        assertEquals("two", Order(listOf(Order.Move("front", "one"), Order.Move("front", "two")))["front"])
    }

    @Test
    fun `what a title may leave out survives the pack where it stands`() {
        val sight = FieldBrief.Sight(SEEN, "A van stops.", still = AssetId("van"))
        val turn = FieldTruth.Turn("left", crowded = false, eyes = "the seller")
        val helper = FieldTruth.Runner("a helper", TWO, listOf("back"), NEAR, matters = false)
        val call = RadioCall("held.back", "Unit 1", "We have him.", voice = AssetId("have-him"))
        for (truth in listOf(FieldTruth.Follow(listOf(turn), TWO, TWO), FieldTruth.Raid(listOf(helper)))) {
            val scene = FieldScene(FieldBrief.Watch(AssetId("gate-view"), FAR, listOf(sight)), truth, listOf(call))
            val bytes = CanonicalJson.encode(FieldScene.serializer(), scene).decodeToString()
            assertEquals(scene, Json.decodeFromString(FieldScene.serializer(), bytes))
        }
    }

    @Test
    fun `a step names the way and the distance`() {
        assertEquals("left.near", FieldBrief.step("left", near = true))
        assertEquals("left.far", FieldBrief.step("left", near = false))
    }

    private companion object {
        const val NEAR = 1
        const val TWO = 2
        const val FAR = 3
        const val QUESTION = 7
        const val OPENS = 10
        const val SEEN = 12
        const val CLOSES = 14
    }
}
