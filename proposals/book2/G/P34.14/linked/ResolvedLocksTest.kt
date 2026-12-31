package studio.script.compiler

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.StageSleep
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.LockBoundary
import studio.script.compiler.bind.LockStageBinding
import studio.script.compiler.bind.resolve
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult

class ResolvedLocksTest {
    private fun ref(line: Int) = SourceRef("e6", line)
    private fun option(line: Int, text: String) =
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "label", text, emptyList(), ref(line))

    private val event = Item.Event("alpha beat", ref(176))
    private val choice = Item.Choice("pick", listOf(option(180, "left"), option(181, "right")), ref(179))
    private val items = listOf(event, choice, Item.Notif("end", ref(182)))
    private val clear = listOf(176, 180, 181).associate { ref(it) to LockBoundary.CLEAR }

    private fun resolve(
        vararg selectors: String,
        episode: List<Item> = items,
        bounds: Map<SourceRef, LockBoundary> = clear,
    ): LockStageBinding.Result<SourceRef> {
        val path = Files.createTempFile("lock", ".toml")
        try {
            Files.writeString(path, selectors.joinToString("\n") { "[[stage]]\nat = '$it'\nlock = true\nsettle = 0.1" })
            val file = requireNotNull(BindingFile.readWithStageLocks(path).getOrNull())
            return LockStageBinding.resolve(episode, file, bounds) { if (it == event.text) "narration" else "card" }
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test fun selectedOutcomeOnly() {
        val result = resolve("outcome(\"rig\")")
        assertEquals(mapOf(ref(181) to 100L), result.locks)
        val sleep = StageSleep(result.locks)
        assertNull(sleep.afterItem(choice.ref))
        assertNull(sleep.afterItem(ref(180)))
        val opening = requireNotNull(sleep.afterItem(ref(181)))
        assertTrue(sleep.dark(opening, 90))
        assertFalse(sleep.wake(opening, 189))
        assertFalse(sleep.canReveal)
        assertTrue(sleep.wake(opening, 190))
    }

    @Test fun failedSecondSelectorDropsEveryLock() {
        for (bad in listOf("pick", "outcome(\"none\")", "event(\"\")", "event(\"alpha\"", "outcome(\"ri\")x")) {
            val result = resolve("event(\"alpha\")", bad)
            assertTrue(result.locks.isEmpty())
            assertEquals("BIND_ANCHOR_NOT_FOUND", result.error)
            assertEquals(5, result.at?.line)
        }
    }

    @Test fun matchBeforeClassificationAndRejectAliasedAddresses() {
        val second = Item.Event("alpha system", ref(177))
        val episode = listOf(event, second) + items.drop(1)
        assertEquals("BIND_ANCHOR_AMBIGUOUS", resolve("event(\"alpha\")", episode = episode).error)
        val alias = choice.copy(options = listOf(option(179, "bad")))
        assertEquals("BIND_ANCHOR_AMBIGUOUS", resolve("outcome(\"bad\")", episode = listOf(alias) + items).error)
        assertEquals("BIND_LOCK_KIND", resolve("event(\"alpha sys\")", episode = episode).error)
    }

    @Test fun enforcePostItemFactsAndParentBounds() {
        val target = "outcome(\"right\")"
        for (span in listOf(LockBoundary.DEADLINE, LockBoundary.REAL_TIME)) {
            assertEquals("BIND_LOCK_SPAN", resolve(target, bounds = mapOf(ref(181) to span)).error)
        }
        assertNotNull(resolve(target, bounds = emptyMap()).error)
        val tail = listOf(Item.Note("x", false, ref(182)), Item.BranchClose(ref(183)), Item.ThreadSwitch("y", ref(184)))
        assertEquals("BIND_LOCK_LAST", resolve(target, episode = listOf(choice) + tail).error)
        assertEquals("BIND_LOCK_LAST", resolve(target, bounds = mapOf(ref(181) to LockBoundary.TERMINAL)).error)
    }

    @Test fun distinctOptionsCountTowardOneEpisodeLimit() {
        val pair = arrayOf("outcome(\"l\")", "outcome(\"r\")")
        assertEquals(3, resolve("event(\"alpha\")", *pair).locks.size)
        val fourth = choice.copy(options = choice.options + option(178, "four"))
        val result = resolve("event(\"alpha\")", *pair, "outcome(\"four\")",
            episode = listOf(event, fourth, items[2]), bounds = clear + (ref(178) to LockBoundary.CLEAR))
        assertEquals("BIND_LOCK_TOO_MANY", result.error)
        assertTrue(result.locks.isEmpty())
    }
}
