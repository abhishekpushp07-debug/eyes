package studio.script.compiler.bind

import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import org.junit.Test
import studio.script.model.PhoneProfile
import studio.testkit.Fixtures
import kotlin.io.path.readText
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What stands on his phone under a condition tells him as much as a line does. Whatever beside the script can ask for a flag
 * is asked here, so that no envelope is read through the paper it lies in.
 */
internal class SealReadersTest {
    /** What a writer may put beside the script, and how he is told that it gives a sealed answer away. */
    private val telling =
        mapOf(
            "a device" to (watch(DEVICE) to "$DEVICES at once."),
            "a device that comes too early" to
                (watch("$DEVICE\nfrom = '$EARLY'") to "$DEVICES at e3 line 15, before it opens. $READS"),
            "a device that was there before the question" to (
                watch(
                    "$DEVICE\nfrom = '$BEFORE'",
                ) to "$DEVICES at once."
            ),
            "somebody who reads along" to (watch("$READER\ngiven = \"SAID_T\"") to "$DEVICES at once."),
            "a paper that is true in one world" to
                (ledger("$PAPER\ngiven = \"SAID_T\"") to LEDGER),
            "a hold" to (ledger("$HOLD\ngiven = \"SAID_T\"") to LEDGER),
        )

    @Test
    fun whateverReadsASealedAnswerTooEarlyIsRefused() {
        val found = telling.mapValues { (_, case) -> case.first.leaks().joinToString() }
        assertEquals(telling.mapValues { (_, case) -> "case.toml:3 ${case.second}" }, found)
    }

    /** The outcome of a hearing is chosen when it closes. Behind the opening it may say what it likes. */
    @Test
    fun theOutcomeOfAHearingMayNotSayIt() {
        val does = "chooses the outcome of the hearing \"room\" at e3 line 31, before it opens."
        val fault = "case.toml:3 $SAID, $does $READS"
        assertEquals(listOf(fault), hearing(THIRD).leaks())
        assertEquals(emptyList(), hearing(LAST).leaks())
    }

    /** By which end he has he would know what his answer was worth, though the envelope lies there unopened. */
    @Test
    fun theEndMayNotSayIt() {
        val shut = "case.toml:4 On the road -QUIET it never opens."
        for ((row, who) in mapOf(
            "ASKED" to "ASKED, $SOME,",
            "chose e2 Reply · Say: \"Where is it?\"" to "His answer",
        )) {
            val fault = "case.toml:3 $who decides which end he has at e4 line 38, before it opens. $READS"
            assertEquals(listOf(shut, fault), ended(sealedReply(AT_WROTE to NOT_ALWAYS), row).leaks(), row)
            assertEquals(emptyList(), ended(sealedReply(), row).leaks(), row)
        }
    }

    /** The question of a night stands in the script by now, and there it is found. */
    @Test
    fun aNightMayNotSayIt() {
        val title =
            WrittenTitle().change(
                "book/suspects.toml",
                "'e1 message(floor, 08:42, \"Not me\")'" to "\"flag SAID_T\"",
            )
        val faults = title.faults().filter { it.startsWith("case.toml:3 $SAID, is read at e2 line") }
        assertTrue(faults.isNotEmpty(), "${title.faults()}")
    }

    @Test
    fun whatComesWithTheOpeningOrBehindItIsFair() {
        val fair =
            listOf(OPENING, BEHIND).map { watch("$DEVICE\nfrom = '$it'") } +
                watch("[[device]]\nid = \"tablet\"\nname = \"SM-T510\"\ngiven = \"QUIET\"")
        assertEquals(fair.map { emptyList() }, fair.map { it.faults() })
    }

    /** Whoever adds a field that asks for flags comes by here: does it speak at once, or only from some line on? */
    @Test
    fun everyFieldThatAsksForAFlagIsKnown() {
        val tables = (StoryTables.all.episode + StoryTables.all.title).map { it.table }
        val found =
            tables.flatMap { it.format.descriptor.asking(it.name) } +
                PhoneProfile.serializer().descriptor.asking("phone")
        assertEquals(
            setOf(
                "ledger.held.given",
                "ledger.paper.given",
                "phone.indicators.condition",
                "phone.widgets.condition",
                "phones.phone.profile.indicators.condition",
                "phones.phone.profile.widgets.condition",
                "sittings.degrees.when",
                "suspects.suspect.from",
                "suspects.suspect.until",
                "threads.thread.kept",
                "threads.thread.made",
                "watch.device.given",
                "watch.watch.given",
            ),
            found.toSet(),
        )
    }

    private fun SerialDescriptor.asking(
        path: String,
        above: Set<String> = emptySet(),
    ): List<String> {
        val name = serialName.removeSuffix("?")
        if (name in ASKS) return listOf(path)
        if (name in above) return emptyList()
        // A list and a map have numbers for names, and may hold themselves.
        val seen = if (kind == StructureKind.CLASS) above + name else above
        return elementNames.flatMapIndexed { index, key ->
            val at = if (key.toIntOrNull() == null) "$path.$key" else path
            if (key == CONDITION) listOf(at) else getElementDescriptor(index).asking(at, seen)
        }
    }

    /** What is said of the envelopes, without the road it is shown on. */
    private fun WrittenTitle.leaks() =
        faults().filter { it.startsWith("case.toml") }.map { it.substringBefore(" For example: ") }

    private fun watch(row: String) = WrittenTitle().write("book/watch.toml", "$row\n")

    private fun ledger(row: String) = WrittenTitle().write("book/ledger.toml", "$row\n")

    /** The same small room [at] some hour of some evening. */
    private fun hearing(at: Room): WrittenTitle {
        val (episode, from, until) = at
        val file = "seasons/s1/$episode.bind.toml"
        val before = if (episode == "e3") "titles/_fixtures/p72/$file" else null
        val rows = before?.let { Fixtures.repoRoot().resolve(it).readText() }.orEmpty()
        return WrittenTitle().write(
            file,
            """
            |$rows
            |[sittings.room]
            |kind = "hearing"
            |name = "The room"
            |from = '$from'
            |until = '$until'
            |seats = [{ who = "olm", role = "Chair", side = "bench" }]
            |moves = []
            |degrees = [{ id = "yes", words = "Yes", when = "SAID_T" }, { id = "no", words = "No" }]
            |
            """.trimMargin(),
        )
    }

    /** The season ends one way for whoever answered so, and another way for everybody else. */
    private fun ended(
        title: WrittenTitle,
        row: String,
    ) = title.write(
        "book/endings.toml",
        """
        |after = 4
        |[[ending]]
        |id = "one"
        |name = "One"
        |when = ['$row']
        |[[ending]]
        |id = "other"
        |name = "Other"
        |when = ["otherwise"]
        |
        """.trimMargin(),
    )

    private data class Room(
        val episode: String,
        val from: String,
        val until: String,
    )

    private companion object {
        const val SOME = "which only some of the options set"
        const val SAID = "SAID_T, $SOME"
        const val READS = "What stands there tells him."
        const val DEVICES = "$SAID, changes the page of his devices"
        const val DEVICE = "[[device]]\nid = \"tablet\"\nname = \"SM-T510\"\ngiven = \"SAID_T\""
        const val READER =
            "[[watch]]\nid = \"tablet\"\nreader = \"tarn\"\nthrough = \"ash\"\nway = \"linked\"\n" +
                "over = [\"app:chat\"]\nname = \"SM-T510\""
        const val PAPER = "[[paper]]\nfile = \"porter\"\nplace = \"desk\"\nby = \"olm\"\ncovers = 60"
        const val HOLD = "[[held]]\nthing = \"key\"\nby = \"olm\"\nfrom = \"3 Mar 2031, 09.00\""
        const val LEDGER = "$SAID, changes what book/ledger.toml says at once."
        const val EARLY = "e3 message(tarn, 08:36, \"The porter\")"
        const val BEFORE = "e1 message(floor, 08:42, \"Not me\")"
        const val OPENING = "e4 message(olm, 08:41, \"Here is what you wrote\")"
        const val BEHIND = "e4 message(olm, 08:43, \"And this is\")"
        const val NOT_ALWAYS = "'e4 message(floor, 08:50, \"Nobody told you\")'"
        val THIRD = Room("e3", "message(olm, 08:45, \"Give me\")", "message(olm, 08:55, \"Tomorrow\")")
        val LAST = Room("e4", "message(olm, 08:40, \"You wanted\")", "message(olm, 08:43, \"And this is\")")
        val ASKS = setOf("studio.kernel.FlagExpr", "studio.story.Moment")
        const val CONDITION = "condition"
    }
}
