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
        val source = playFirstRight(pack, World.start(title, pack).copy(showActions = false)).world
        assertEquals(expected, Dump.transcript(source, redact = true))
        val rows = Dump.transcript(world, redact = true).lines()
        val (actions, story) = rows.partition { " | action | " in it }
        assertEquals(expected, story.joinToString("\n"))
        assertTrue(actions.isNotEmpty())
        assertTrue(actions.all { it.substringAfter(" | action | ").matches(Regex("[0-9]+:[a-f0-9]+")) })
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
