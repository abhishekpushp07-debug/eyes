package studio.script.compiler.check

import studio.script.compiler.Evening
import studio.script.compiler.FeedTitle
import studio.script.model.ir.Nothing
import kotlin.test.Test
import kotlin.test.assertEquals

/** Decision 141: a question that takes silence for an answer has a clock, a button, or is refused at its line. */
internal class SilenceCheckTest {
    private fun title(vararg rows: String) =
        FeedTitle(
            Evening(
                "@ Bruno\n23:12 Bruno: Is that yours?\n? What do you show him?\n" +
                    "- [ok] Nothing => Bruno: \"Good.\"\n- [x] His words => Bruno: \"No.\"",
                "[[choice]]\nat = \"What do you show\"\n${rows.joinToString("\n")}\n",
            ),
        )

    private fun option(
        at: String,
        vararg more: String,
    ) = "[[choice.option]]\nat = \"$at\"\n${more.joinToString("\n")}"

    private val silent = option("Nothing", "targets = ['nothing()']")
    private val words = option("His words", "targets = ['message(bruno, \"Is that yours\")']")
    private val search = "present = \"tool\"\ntool = \"search\""
    private val said = "e1.bind.toml:1 Nobody can say nothing here once the clock is off. Ask it as a card"
    private val clock = "resolve = \"commit\"\ndeadline = 10"

    private fun faults(vararg rows: String) =
        title(*rows).faults.filter { "say nothing" in it || "nothing()" in it || "saying nothing" in it.lowercase() }

    @Test
    fun aLineOverThePhoneOrACardHasAButtonForIt() {
        val ways = listOf(search, "present = \"action\"", "present = \"card\"", "present = \"dialog\"")
        for (way in ways) assertEquals(emptyList(), title(way, silent, words).faults, way)
    }

    /** Whoever listens to the screen plays without a clock. A clock alone would leave him no way to say it. */
    @Test
    fun whoIsAskedInARoomOrInASceneHasNoButtonForIt() {
        val rooms = listOf("exhibit", "chain", "plea", "envelope").map { "present = \"tool\"\ntool = \"$it\"" }
        val scene = listOf(search, "present = \"action\"").map { "$it\nroute = \"scene\"" }
        val ways = (rooms + scene + "present = \"proof\"").flatMap { listOf(it, "$it\n$clock") }
        val heard = ways.associateWith { faults(it, silent, words) }
        assertEquals(emptySet(), heard.filterValues { it.isEmpty() }.keys, "nobody warns the writer")
        assertEquals(setOf(listOf(said)), heard.values.toSet())
        assertEquals(emptyList(), faults("present = \"card\"\nroute = \"scene\"", silent, words))
    }

    /** An objection has a button of its own to let it pass, and only while its breath lasts. */
    @Test
    fun anObjectionNeedsItsBreath() {
        val breath = "present = \"tool\"\ntool = \"objection\""
        assertEquals(listOf(said), faults(breath, silent, words))
        assertEquals(emptyList(), faults(breath, clock, silent, words))
    }

    /** The writer names the silence once. The pack holds it as what comes when the time is over. */
    @Test
    fun theClockSaysIt() {
        val title = title(search, clock, silent, words)
        assertEquals(emptyList(), title.faults)
        val pack =
            title.season.episodes
                .single()
                .pack
        val fields = pack.direction.values.single { "deadline" in it }
        assertEquals("0", fields["onTimeout"].toString())
        val options = pack.interactions.single().options
        assertEquals(listOf(true, false), options.map { Nothing in it.targets })
        val marked = title(search, clock, option("Nothing", "targets = ['nothing()']", "onTimeout = true"), words)
        assertEquals(emptyList(), marked.faults)
        assertEquals(emptyList(), title(search, clock, option("Nothing", "targets = ['nothing( )']"), words).faults)
    }

    @Test
    fun onlyOneOptionIsSilence() {
        val other = option("His words", "targets = ['message(bruno, \"Is that yours\")']", "onTimeout = true")
        val belongs = "e1.bind.toml:1 When the time is over he has said nothing, so onTimeout = true belongs to"
        assertEquals(listOf("$belongs the option with nothing()"), faults(search, clock, silent, other))
        val twice = title(search, silent, option("His words", "targets = ['nothing()']")).faults
        assertEquals(listOf("e1.bind.toml:8 Two options share a target"), twice)
    }
}
