package studio.engine

import studio.engine.vm.Dump
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class DumpTest {
    @Test
    fun firstRightTranscriptMatchesOnlyTheRedactedGolden() {
        val (title, pack) = sample()
        val world = playFirstRight(pack, World.start(title, pack)).world
        assertEquals(Status.ENDED, world.status)
        val expected = Fixtures.read("engine/src/test/resources/mini-first-right.txt").trimEnd('\n')
        assertEquals(expected, Dump.transcript(world, redact = true))
        val first =
            world.threads.values
                .flatMap { it.items }
                .filterIsInstance<Item.Bubble>()
                .minBy { it.seq }
        assertTrue(
            Dump.transcript(world).contains(assertIs<Body.Text>(first.body).text),
            "First fixture bubble is absent",
        )
        assertTrue(Dump.world(world).contains("ENDED"))
    }
}
