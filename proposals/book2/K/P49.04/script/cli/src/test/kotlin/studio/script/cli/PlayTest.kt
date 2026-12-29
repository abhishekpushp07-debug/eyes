package studio.script.cli

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.cli.PlayDraft.Arrival
import studio.script.cli.PlayDraft.Frame
import studio.script.cli.PlayDraft.Move

class PlayTest {
    private val args = listOf("fixture", "1")
    private val files = mutableMapOf<String, String>()
    private val seen = mutableListOf<List<String>>()
    private val output = mutableListOf<String>()
    private val tokens = listOf("in-A", "in-B", "in-C", "in-D")
    private val forms = listOf(null, "pin p1", "search two words", "row 23")

    private fun fixture(title: String, episode: Int, inputs: List<String>): Frame? {
        assertEquals("fixture", title)
        assertEquals(1, episode)
        seen.add(inputs.toList())
        if (inputs != tokens.take(inputs.size)) return null
        val n = inputs.size
        if (n == tokens.size) return Frame(emptyList(), 13)
        return Frame(
            listOf(Arrival("00:0$n", "S$n", "item$n")), 10 + n,
            setOf("z", "a"), setOf("q$n"), "prompt$n",
            listOf(Move("skip", "rejected"), Move("move$n", tokens[n], forms[n])),
        )
    }

    private fun play(
        vararg commands: String,
        draft: PlayDraft = PlayDraft(
            ::fixture,
            { name -> files[name]?.lineSequence()?.filter(String::isNotEmpty)?.toList() },
            { name, lines -> files[name] = lines.joinToString("\n"); true },
        ),
    ) {
        val queue = ArrayDeque(commands.toList())
        assertEquals(0, draft.run(args, queue::removeFirstOrNull, output::add))
    }

    @Test fun revealsOnlyNewArrivalsAndReportsLastItem() {
        play(":where", ":flags", ":open", "2", ":where", ":open", ":quit", "2")
        assertEquals(
            listOf(
                "[00:00] S0: item0", "prompt0", "1. skip", "2. move0", "Line 10", "a, z", "q0",
                "[00:01] S1: item1", "prompt1", "1. skip", "2. move1 (pin p1)", "Line 11", "q1",
            ),
            output,
        )
        assertEquals(2, seen.size)
    }

    @Test fun numberedAndTypedAnswersWriteSameSerializedInputs() {
        play("2", "pin p1", "search two words", "row 23", ":where", ":route")
        assertEquals(listOf("Line 13") + tokens, output.takeLast(5))
        assertEquals((0..4).map(tokens::take), seen)
        play("2", "2", "2", "2")
        assertEquals(tokens, seen.last())
    }

    @Test fun savedLinesReplayAfterRestartAndInFreshSession() {
        play("2", "pin p1", ":save r", ":restart", ":where", ":load r", ":where", ":route")
        assertEquals("in-A\nin-B", files["r"])
        assertTrue(output.contains("Line 10"))
        assertEquals(listOf("Line 12", "in-A", "in-B"), output.takeLast(3))
        play(":load r", "search two words")
        assertEquals(tokens.take(3), seen.last())
    }

    @Test fun missingAndDivergingRoutesLeaveNoAcceptedPrefix() {
        files["bad"] = "in-A\nin-B\nunknown"
        play("2", ":load absent", ":load bad", "1", ":where", ":route", "pin p1")
        assertEquals(3, output.count { it.endsWith("unchanged.") })
        assertEquals(tokens.take(2), seen.last())
        assertEquals("in-A", output[output.indexOf("Line 11") + 1])
    }

    @Test fun invalidChoicesAndUnknownCommandsNeverReachReplay() {
        play("0", "-1", "2147483648", "3", "", ":load", ":save", ":typo", "pin p1", ":flags")
        assertEquals(1, seen.size)
        assertEquals(9, output.count { it.startsWith("Choose") })
        assertTrue(files.isEmpty())
    }

    @Test fun ambiguousTypedAnswerAndMultilineTokensAreRefused() {
        val moves = mutableListOf(Move("x", "A", "pin p"), Move("y", "B", "pin p"), Move("z", "x\ny"))
        val first = Frame(emptyList(), null, moves = moves)
        moves.clear()
        val draft = PlayDraft(
            { _, _, input -> assertTrue(input.isEmpty()); first },
            { listOf("A\rB") },
            { _, _ -> false },
        )
        play("pin p", "3", ":load bad", ":where", ":save r", draft = draft)
        assertEquals("No mapped item", output[output.lastIndex - 1])
        assertEquals("Route was not saved.", output.last())
        assertEquals(2, output.count { it.endsWith("unchanged.") })
    }

    @Test fun callerOwnedBuffersCannotRewriteAnAcceptedJournal() {
        val shared = tokens.take(2).toMutableList()
        val draft = PlayDraft(::fixture, { shared }, { _, lines ->
            shared.clear()
            (lines as MutableList).clear()
            true
        })
        play(":load r", ":save r", ":route", draft = draft)
        assertEquals(tokens.take(2), output.takeLast(2))
    }

    @Test fun invalidArgumentsAndUnavailableEpisodeFailBeforeReading() {
        val draft = PlayDraft({ _, _, _ -> null }, { null }, { _, _ -> false })
        fun result(args: List<String>) = draft.run(args, { error("read") }, { error("write") })
        for (bad in listOf(emptyList(), listOf(" "), listOf(" ", "1"), listOf("x", "0"), args + "extra")) {
            assertEquals(2, result(bad))
        }
        assertEquals(1, result(args))
    }
}
