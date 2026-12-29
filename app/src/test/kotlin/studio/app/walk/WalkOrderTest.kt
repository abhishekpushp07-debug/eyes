package studio.app.walk

import org.junit.Test
import studio.sim.walk.Road
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@Suppress("MagicNumber") // Numbers of an order, as somebody types them.
internal class WalkOrderTest {
    @Test fun `an order is read word by word`() {
        assertNull(WalkOrder.read(emptyMap()))
        val order = checkNotNull(read("episode" to "2", "roads" to "wrong,seed=7"))
        assertEquals(listOf(Road.WrongFirst, Road.Seeded(7L)), order.roads)
        assertEquals(2, order.episode)
        assertNull(read("roads" to "cover")?.roads)
        assertFailsWith<IllegalStateException> { read("roads" to "scenic") }
    }

    private fun read(vararg order: Pair<String, String>): WalkOrder? =
        WalkOrder.read(
            mapOf("STUDIO_WALK_TITLE" to "mini") +
                order.map { (key, value) -> "STUDIO_WALK_${key.uppercase()}" to value },
        )
}
