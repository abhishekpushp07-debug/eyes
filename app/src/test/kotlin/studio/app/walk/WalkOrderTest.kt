package studio.app.walk

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.engine.vm.Input
import studio.sim.walk.Road
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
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

    /** The file is written as the robot writes it: which run it was, then one answer in each line. */
    @Test fun `a run that has failed can be walked`() {
        val answers = listOf(Input.Send, Input.Choose(1, 0), Input.Timeout(2))
        val lines = answers.map { Json.encodeToString(Input.serializer(), it) }
        val file = Files.createTempFile("failure", ".journal")
        try {
            Files.write(file, listOf("""{"episode":1,"run":4,"seed":9,"earlier":[]}""") + lines)
            val road = checkNotNull(read("roads" to "journal=$file")).roads?.single()
            assertEquals(answers, assertIs<Road.Given>(road).answers)
        } finally {
            Files.delete(file)
        }
    }

    private fun read(vararg order: Pair<String, String>): WalkOrder? =
        WalkOrder.read(
            mapOf("STUDIO_WALK_TITLE" to "mini") +
                order.map { (key, value) -> "STUDIO_WALK_${key.uppercase()}" to value },
        )
}
