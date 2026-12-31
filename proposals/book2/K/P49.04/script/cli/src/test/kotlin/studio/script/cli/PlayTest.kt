package studio.script.cli

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.cli.PlayDraft.Arrival
import studio.script.cli.PlayDraft.Frame
import studio.script.cli.PlayDraft.Move
import studio.script.cli.PlayDraft.Revision
import studio.script.compiler.incremental.CompileCache
import studio.script.compiler.incremental.CompiledEpisode
import studio.script.compiler.incremental.EpisodeSource
import studio.script.compiler.incremental.EpisodeSummary
import studio.script.compiler.incremental.InputHashes
import studio.script.compiler.incremental.OrderedWitness
import studio.script.compiler.incremental.SourceNames

class PlayTest {
    @get:Rule val temp = TemporaryFolder()

    private val revision = Revision("1".repeat(64), "2".repeat(64), (10..13).toList())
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
        if (n == tokens.size) return Frame(revision, emptyList(), 3)
        return Frame(
            revision, listOf(Arrival("00:0$n", "S$n", "item$n")), n,
            setOf("z", "a"), setOf("q$n"), "prompt$n",
            listOf(Move("skip", "rejected"), Move("move$n", tokens[n], forms[n])),
        )
    }

    private fun play(
        vararg commands: String,
        draft: PlayDraft = PlayDraft(
            { _, _ -> revision },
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
        val first = Frame(revision, emptyList(), null, moves = moves)
        moves.clear()
        val draft = PlayDraft(
            { _, _ -> revision },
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
        val draft = PlayDraft({ _, _ -> revision }, ::fixture, { shared }, { _, lines ->
            shared.clear()
            (lines as MutableList).clear()
            true
        })
        play(":load r", ":save r", ":route", draft = draft)
        assertEquals(tokens.take(2), output.takeLast(2))
    }

    @Test fun invalidArgumentsAndUnavailableEpisodeFailBeforeReading() {
        val draft = PlayDraft({ _, _ -> revision }, { _, _, _ -> null }, { null }, { _, _ -> false })
        fun result(args: List<String>) = draft.run(args, { error("read") }, { error("write") })
        for (bad in listOf(emptyList(), listOf(" "), listOf(" ", "1"), listOf("x", "0"), args + "extra")) {
            assertEquals(2, result(bad))
        }
        assertEquals(1, result(args))
    }

    @Test fun movedLineWithIdenticalPackRejectsTheOldFrameAndReplaysTheSavedInputs() {
        val source = EpisodeSource("1", temp.newFile(), temp.newFile(), sourceNames = SourceNames("s", "b"))
        val manifest = temp.newFile()
        val cast = temp.newFile()
        val cache = CompileCache(temp.newFolder(), "test-play")
        var lowered = 0
        fun build() = cache.buildWithWitness(manifest, cast, listOf(source), { row, key ->
            lowered++
            val lines = row.script.bytes().decodeToString().lines().withIndex().filter { it.value != "#" }
            val pack = lines.joinToString("") { it.value }.encodeToByteArray()
            val map = lines.map { (it.index + 1).toByte() }.toByteArray()
            val witness = OrderedWitness(key, InputHashes.sha256(pack).toHexString(), map)
            CompiledEpisode(pack, EpisodeSummary(), witness)
        }, {}).getValue("1")

        source.script.writeText("A\nB\n#")
        val size = source.script.length()
        val stamp = source.script.lastModified()
        val old = build()
        fun OrderedWitness.selection() = Revision(generation, packDigest, bytes().map(Byte::toInt))
        val original = old.witness.selection()
        var current = original
        val stale = Frame(original, emptyList(), 1, prompt = "obsolete")
        var cached: Frame? = null
        val draft = PlayDraft(
            { _, _ ->
                current.takeIf {
                    cache.matchesPlan(
                        manifest, cast, listOf(source), listOf("1" to it.generation), mapOf("1" to EpisodeSummary()),
                    )
                }
            },
            { _, _, inputs ->
                when (inputs) {
                    emptyList<String>() -> Frame(current, emptyList(), null, moves = listOf(Move("a", "a")))
                    listOf("a") -> Frame(current, emptyList(), 0, moves = listOf(Move("b", "b")))
                    listOf("a", "b") -> cached ?: Frame(current, emptyList(), 1)
                    else -> null
                }
            },
            { files[it]?.lines() },
            { name, lines -> files[name] = lines.joinToString("\n"); true },
        )
        play("1", "1", ":save r", ":where", draft = draft)
        assertEquals("Line 2", output.last())
        assertEquals("a\nb", files["r"])
        output.clear()
        source.script.writeText("A\n#\nB")
        assertTrue(source.script.setLastModified(stamp))
        assertEquals(size, source.script.length())
        assertEquals(stamp, source.script.lastModified())
        assertEquals(1, draft.run(args, { error("read") }, { error("write") }))
        val moved = build()
        val warm = build()
        assertEquals(2, lowered)
        assertArrayEquals(old.pack, warm.pack)
        assertEquals(old.witness.packDigest, warm.witness.packDigest)
        assertNotEquals(old.witness.generation, warm.witness.generation)
        assertEquals(moved.witness.generation, warm.witness.generation)
        assertArrayEquals(moved.witness.bytes(), warm.witness.bytes())
        current = warm.witness.selection()
        cached = stale
        play("1", ":load r", ":where", ":route", ":save prefix", draft = draft)
        assertTrue(output.any { it.endsWith("unchanged.") })
        assertEquals(listOf("Line 1", "a"), output.takeLast(2))
        assertEquals("a", files["prefix"])
        cached = null
        play(":load r", ":where", ":route", ":save copy", draft = draft)
        assertEquals(listOf("Line 3", "a", "b"), output.takeLast(3))
        assertEquals(files["r"], files["copy"])
        assertFalse("Line 2" in output || "obsolete" in output)
    }

    @Test fun equalInputsAfterWithdrawalDoNotReviveAnEarlierOccurrence() {
        val other = Revision(revision.generation, revision.packDigest, (10..13).toList())
        for (stage in listOf("open", "show", "read", "load", "replay", "save")) {
            var current = revision
            fun withdraw(at: String) {
                if (stage == at) current = other
            }
            val draft = PlayDraft(
                { _, _ -> current },
                { title, episode, route ->
                    withdraw(if (route.isEmpty()) "open" else "replay")
                    fixture(title, episode, route)
                },
                { withdraw("load"); tokens.take(1) },
                { _, _ -> withdraw("save"); false },
            )
            seen.clear()
            output.clear()
            val commands = ArrayDeque(listOf(if (stage == "save") ":save r" else ":load r", ":where"))
            val exit = draft.run(args, { withdraw("read"); commands.removeFirstOrNull() }, {
                output.add(it)
                withdraw("show")
            })
            assertEquals(stage, 1, exit)
            assertEquals(stage, if (stage == "replay") 2 else 1, seen.size)
            val count = when (stage) {
                "open" -> 0
                "show" -> 1
                else -> 4
            }
            assertEquals(stage, count, output.size)
        }
        val draft = PlayDraft({ _, _ -> other }, ::fixture, { null }, { _, _ -> false })
        assertEquals(1, draft.run(args, { error("read") }, { error("write") }))
    }

    @Test fun onlyCheckedIdentitiesAndPositiveMappedLinesReachWhere() {
        val lines = mutableListOf(8, 0, -1, null)
        val current = Revision(revision.generation, revision.packDigest, lines)
        lines[0] = 9
        for (index in listOf(0, 1, 2, 3, 4, -1, null)) {
            val draft = PlayDraft({ _, _ -> current }, { _, _, _ -> Frame(current, emptyList(), index) },
                { null }, { _, _ -> false })
            play(":where", draft = draft)
            assertEquals(if (index == 0) "Line 8" else "No mapped item", output.last())
        }
        for (bad in listOf(Revision("", current.packDigest, lines), Revision(current.generation, "x", lines))) {
            val draft = PlayDraft({ _, _ -> bad }, { _, _, _ -> error("replay") }, { null }, { _, _ -> false })
            assertEquals(1, draft.run(args, { error("read") }, { error("write") }))
        }
    }
}
