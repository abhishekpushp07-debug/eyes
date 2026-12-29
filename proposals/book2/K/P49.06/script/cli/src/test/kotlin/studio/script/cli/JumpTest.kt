package studio.script.cli

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.app.dev.JumpLink
import studio.sim.route.FlagSite
import studio.sim.route.GuardCheck

class JumpTest {
    private val closed = Past(listOf("r1"), emptySet())
    private val near = Past(listOf("r2"), setOf("A"))
    private val far = Past(listOf("r3"), setOf("A", "B"))
    private val notes = mutableListOf<String>()
    private val command = listOf("play", "--at", "e2:21")
    private val link = "studio://title/demo?episode=2&line=21"

    private fun fixture(campaign: List<Past> = listOf(closed, far, far, near), limit: Int = 128) =
        Jump(
            "demo", 2, campaign, listOf(FlagSite("A", 1, 11)),
            start = { past -> Step(0 to past.flags, listOf(4, 2)) },
            moves = { if (it.first < 2) listOf("ok") else emptyList() },
            advance = { state, _ ->
                val flags = state.second
                when {
                    state.first == 0 -> Step(1 to flags, listOf(10))
                    "A" in flags -> Step(2 to flags, listOf(30, 21, 21, 22))
                    else -> Step(2 to flags, listOf(24), mapOf(21 to GuardCheck(mapOf("A" to true), flags)))
                }
            },
            maxFrames = limit,
        )

    @Test fun secondDayStopsInsideAnOrderedBatch() {
        val slot = checkNotNull(fixture().play(command, null, notes::add))
        assertEquals(far, slot.carry)
        assertEquals(2, slot.episode)
        assertEquals(listOf("ok", "ok"), slot.journal)
        assertEquals(listOf(4, 2, 10, 30), slot.visible)
        assertEquals(listOf(21, 21, 22), slot.pending)
        assertTrue(notes.isEmpty())
    }

    @Test fun openingAndSingleItemStepsHaveExactPositions() {
        for ((line, before) in listOf(4 to emptyList(), 2 to listOf(4), 10 to listOf(4, 2))) {
            val slot = checkNotNull(fixture().at(2, line, near, notes::add))
            assertEquals(before, slot.visible)
            assertEquals(line, slot.pending.first())
            assertEquals(if (line == 10) 1 else 0, slot.journal.size)
        }
    }

    @Test fun blockedReportsSetterAndOffersClosestWithoutReplacingPast() {
        val jump = fixture()
        assertNull(jump.play(command, closed, notes::add))
        assertEquals(listOf("A", "Check A at e1:11.", "Try campaign past 4."), notes)
        assertEquals(near, jump.play(command, near, notes::add)?.carry)
    }

    @Test fun limitsAndMissingResultsPreserveThePast() {
        assertNull(fixture(limit = 2).play(command, closed, notes::add))
        assertTrue(notes.single().contains("unknown"))
        val incomplete = Past(emptyList(), setOf("A"))
        assertNull(fixture(listOf(incomplete)).play(command, null, notes::add))
        assertNull(fixture().play(command, incomplete, notes::add))
        assertNull(fixture(listOf(closed)).play(command, closed, notes::add))
        assertFalse(notes.any { it.startsWith("Try") })
    }

    @Test fun divergingReplayCannotMakeASave() {
        var starts = 0
        val jump = Jump(
            "demo", 1, listOf(Past(emptyList(), emptySet())), emptyList(),
            start = { Step(0, listOf(++starts)) },
            moves = { emptyList() },
            advance = { _, _ -> error("Unexpected move") },
        )
        assertNull(jump.at(1, 1, null, notes::add))
        assertTrue(notes.single().contains("Replay"))
    }

    @Test fun allThreeEffectsRefuseBeforeCallingTheirProbe() {
        val rehearsal = checkNotNull(fixture().play(command, null, notes::add))
        val calls = mutableListOf<Effect>()
        for (effect in Effect.entries) assertFalse(effect.attempt(rehearsal, calls::add))
        assertTrue(calls.isEmpty())
        for (effect in Effect.entries) assertTrue(effect.attempt(LocalSlot.Ordinary, calls::add))
        assertEquals(listOf(Effect.SYNC, Effect.MAP_EVENT, Effect.QUEUE_ACHIEVEMENT), calls)
    }

    @Test fun explicitLinkAndCliUseTheSameRoute() {
        val jump = fixture()
        fun open(raw: String, explicit: Boolean) = JumpLink.open(raw, explicit, jump.title) { day, line ->
            jump.at(day, line, near, notes::add)
        }
        val cli = checkNotNull(jump.play(command, near, notes::add))
        val app = checkNotNull(open(link, true))
        assertEquals(cli.carry, app.carry)
        assertEquals(cli.journal, app.journal)
        assertEquals(cli.visible, app.visible)
        assertEquals(cli.pending, app.pending)
        assertNull(open(link, false))
        val badLinks = listOf(
            link + "#", link + "&line=1", link + "0".repeat(12), link.replace("demo", "other"),
            link.replace("&", "%26"), link.replace("=2&", "=02&"), link.replace("studio", "https"),
        )
        for (bad in badLinks) assertNull(open(bad, true))
    }

    @Test fun strictCommandRejectsMalformedOrMismatchedTargets() {
        for (bad in listOf("e0:1", "e2:0", "e2:+21", "e2:021", "e3:21", "e2:2147483648", "e2:21\n")) {
            assertNull(fixture().play(command.take(2) + bad, null, notes::add))
        }
        assertNull(fixture().play(command + "extra", null, notes::add))
    }

    @Test fun handlerIsExcludedFromDefaultReleaseSourceRoots() {
        val src = File(System.getProperty("jump.app.src"))
        assertTrue(src.resolve("dev/kotlin/studio/app/dev/JumpLink.kt").isFile)
        for (root in listOf("main", "release", "beta")) {
            val files = src.resolve(root).walkTopDown().filter { it.isFile }
            assertFalse(files.any { "JumpLink" in it.readText() || "&line=" in it.readText() })
        }
    }
}
