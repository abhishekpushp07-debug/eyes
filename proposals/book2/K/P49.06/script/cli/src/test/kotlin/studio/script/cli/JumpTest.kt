package studio.script.cli

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
    private val pin = PlayDraft.Revision("a".repeat(64), "b".repeat(64), listOf(4, 2, 10, 30, 21, 21, 22))

    private fun fixture(campaign: List<Past> = listOf(closed, far, far, near), limit: Int = 128) =
        Jump(
            "demo", 2, campaign, listOf(FlagSite("A", 1, 11)), pin, { pin },
            start = { past -> Step(pin, past, 0 to past.flags, listOf(4, 2)) },
            moves = { if (it.first < 2) listOf("ok") else emptyList() },
            advance = { past, state, _ ->
                val flags = state.second
                when {
                    state.first == 0 -> Step(pin, past, 1 to flags, listOf(10))
                    "A" in flags -> Step(pin, past, 2 to flags, listOf(30, 21, 21, 22))
                    else -> Step(pin, past, 2 to flags, listOf(24), mapOf(21 to GuardCheck(mapOf("A" to true), flags)))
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
            "demo", 1, listOf(Past(emptyList(), emptySet())), emptyList(), pin, { pin },
            start = { Step(pin, it, 0, listOf(++starts)) },
            moves = { emptyList() },
            advance = { _, _, _ -> error("Unexpected move") },
        )
        assertNull(jump.at(1, 1, null, notes::add))
        assertTrue(notes.single().contains("Replay"))
    }

    private fun converging(
        selected: () -> PlayDraft.Revision? = { pin },
        change: (Step<Int>) -> Step<Int> = { it },
    ): Jump<Int> {
        var starts = 0
        return Jump(
            "demo", 2, listOf(closed, near), emptyList(), pin, selected,
            start = {
                if (it == near) starts++
                Step(pin, it, 0, listOf(4))
            },
            moves = { if (it == 0) listOf("left", "right") else emptyList() },
            advance = { past, _, choice ->
                val lines = if (past == near && choice == "right") listOf(30, 21, 21, 22) else listOf(10)
                val step = Step(pin, past, 1, lines)
                if (past == near && starts == 2) change(step) else step
            },
            maxFrames = 6,
        )
    }

    @Test fun equalContinuationsKeepTheWinningCarryAndEdgeAtTheExactBound() {
        val slot = checkNotNull(converging().play(command, null, notes::add))
        assertSame(pin, slot.revision)
        assertEquals(near, slot.carry)
        assertEquals(listOf("right"), slot.journal)
        assertEquals(listOf(4, 30), slot.visible)
        assertEquals(listOf(21, 21, 22), slot.pending)
        assertNull(converging().play(command, closed, notes::add))
        assertEquals("Try campaign past 2.", notes.last())
    }

    @Test fun changedBatchCannotStageOrSuggestEvenWithTheSameTargetAndState() {
        for (lines in listOf(listOf(21, 30, 21, 22), listOf(30, 21, 22), listOf(30, 21, 21, 10))) {
            for (past in listOf(null, near, closed)) {
                notes.clear()
                val jump = converging { it.copy(lines = lines) }
                assertNull(jump.play(command, past, notes::add))
                assertTrue(notes.last().contains("Replay"))
                assertFalse(notes.any { it.startsWith("Try") })
            }
        }
    }

    @Test fun matchingRevealsCannotAuthorizeAnotherCarryOrRevisionOccurrence() {
        val copy = PlayDraft.Revision(pin.generation, pin.packDigest, listOf(4, 2, 10, 30, 21, 21, 22))
        val newMap = PlayDraft.Revision("c".repeat(64), pin.packDigest, listOf(10, 30, 21))
        for (revision in listOf(copy, newMap)) {
            assertNull(converging { it.copy(revision = revision) }.play(command, near, notes::add))
            assertNull(converging(selected = { revision }).play(command, near, notes::add))
        }
        for (past in listOf(near.copy(finished = far.finished), near.copy(flags = far.flags))) {
            assertNull(converging { it.copy(carry = past) }.play(command, near, notes::add))
        }
        var live: PlayDraft.Revision? = pin
        val lost = converging({ live }) {
            live = null
            it
        }
        assertNull(lost.play(command, near, notes::add))
        assertTrue(notes.all { it.contains("Replay") })
    }

    @Test fun snapshotEarlierRevealsBeforeTheAdapterReusesItsBuffer() {
        val lines = mutableListOf(4, 10)
        val jump = Jump(
            "demo", 2, listOf(near), emptyList(), pin, { pin },
            start = { Step(pin, it, 0, emptyList()) },
            moves = { listOf("next") },
            advance = { past, state, _ ->
                if (state == 0) Step(pin, past, 1, lines) else {
                    lines.reverse()
                    Step(pin, past, 2, listOf(21))
                }
            },
        )
        assertNull(jump.play(command, null, notes::add))
        assertTrue(notes.single().contains("Replay"))
    }

    @Test fun aMismatchedOpeningCannotSeedSearchOrSuggestAnotherPast() {
        val sampled = mutableListOf("r1")
        val starts = mutableListOf<Past>()
        val jump = Jump(
            "demo", 2, listOf(Past(sampled, emptySet()), near), emptyList(), pin, { pin },
            start = {
                starts += it
                Step(pin, near, 0, listOf(4))
            },
            moves = { error("Stale opening must stop search") },
            advance = { _, _, _ -> error("Unexpected move") },
        )
        sampled[0] = "r2"
        assertNull(jump.play(command, closed, notes::add))
        assertEquals(listOf(closed), starts)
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
