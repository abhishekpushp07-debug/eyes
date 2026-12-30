package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.Laters
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** From what the writer types to the message that sends itself. */
@Suppress("MagicNumber")
internal class LaterBindingTest {
    private fun bind(rows: String): Outcome<List<Op>> =
        FeedTitle(Evening(EVENING, rows)).read { source ->
            source.packs(StoryTables.all).single().map {
                assertEquals(emptySet(), it.tables.keys, "The message says it. The pack needs no table")
                it.ops
            }
        }

    private fun TitleSource.packs(tables: StoryTables): List<Outcome<EpisodePack>> =
        Binder.bind(this, storyTree(this), tables).run {
            episodes.map { episode -> Lowering.lower(this@packs, this, episode).map { it.pack } }
        }

    private fun later(
        words: String,
        set: String,
    ) = "[[later]]\nat = 'message(bruno, \"$words\")'\nset = \"$set\"\n"

    private fun ops(rows: String): List<Op> =
        bind(rows).let {
            assertNotNull(it.getOrNull(), it.problemsOrEmpty().toString())
        }

    /** When each message was set, for those that were. */
    private fun set(rows: String): List<StoryInstant> =
        ops(rows).filterIsInstance<Op.Say>().mapNotNull { it.meta.setAt }

    private fun faults(rows: String): List<String> =
        bind(rows).problemsOrEmpty().map { "${it.ref?.line} ${it.message}" }

    private fun at(
        day: Int,
        clock: String,
    ) = StoryInstant(StoryDate(2031, 3, day), assertNotNull(StoryClock.parse(clock).getOrNull()))

    @Test
    fun theExampleOfThePageIsSetTheSameDayAndNothingElseChanges() {
        val example = FeedTitle.example("later")
        assertEquals(listOf(at(7, "14:10")), set(example))
        assertEquals(emptyList(), set(""))
        val changed = ops("").zip(ops(example)).filter { (old, new) -> old != new }
        assertContains(changed.single().first.toString(), "Look under the mat")
    }

    @Test
    fun aClockAloneIsTheLastOneBeforeTheMessageGoes() {
        assertEquals(listOf(at(7, "00:01")), set(later("Look under", "00.01")), "early the same day")
        assertEquals(listOf(at(7, "22:10")), set(later("Good night", "22.10")), "the evening before midnight")
        assertEquals(listOf(at(7, "12:05")), set(later("Good night", "12.05")), "twelve hours before")
        assertEquals(listOf(at(8, "00:04")), set(later("Good night", "00.04")), "a minute before")
    }

    @Test
    fun aDayBeforeIsWrittenWithItsDate() {
        assertEquals(listOf(at(6, "14:10")), set(later("Look under", "6 Mar 2031, 14.10")))
        assertEquals(listOf(at(6, "23:55")), set(later("Look under", "6 Mar 2031, 23:55")))
    }

    @Test
    fun allMessagesOfOneLineGoTogether() {
        assertEquals(List(2) { at(7, "9:00") }, set(later("[photo] [location", "9.00")))
    }

    @Test
    fun nothingIsSetAfterItWent() {
        fun late(
            line: Int,
            goes: String,
        ) = listOf("3 Line $line goes at $goes and must be set before that. For another day write its date too")
        assertEquals(late(3, "7 Mar 2031, 23:52"), faults(later("Look under", "23.52")))
        assertEquals(late(3, "7 Mar 2031, 23:52"), faults(later("Look under", "7 Mar 2031, 23.53")))
        assertEquals(late(7, "8 Mar 2031, 00:05"), faults(later("Good night", "12.04")), "more than twelve hours")
        assertEquals(
            listOf("3 \"noon\" is not a time. Write \"14.10\", or with its day \"7 Mar 2031, 14.10\""),
            faults(later("Look under", "noon")),
        )
    }

    @Test
    fun onlyAMessageWithAMinuteCanWait() {
        val clock = "has no clock, so nobody can tell when it goes. Write its minute in the script"
        assertEquals(listOf("2 Line 6 $clock"), faults(later("An older one", "14.10")))
        assertEquals(
            listOf("2 Line 5 is not a message. Only what somebody writes can be set for later"),
            faults(later("x", "14.10").replace("message(bruno, \"x\")", "event(\"The lamp\")")),
        )
        assertEquals(
            listOf("5 Line 3 is set for later already. Keep one block for it"),
            faults(later("Look under", "14.10") + later("Look under", "14.20")),
        )
    }

    @Test
    fun nobodyTypesWhatSendsItself() {
        fun stage(typing: String) =
            "[[stage]]\nat = 'message(bruno, \"Look under\")'\ntyping = $typing\n" + later("Look under", "14.10")
        assertEquals(
            listOf("5 Line 3 goes by itself, so nobody types it. Take typing out of its [[stage]] block"),
            faults(stage("2.0")),
        )
        assertEquals(listOf(at(7, "14:10")), set(stage("\"none\"")))
    }

    /** The four lines in the way of every episode change nothing for a title that sets nothing for later. */
    @Test
    fun everyOtherTitleIsWhatItWasBefore() {
        val before = StoryTables(StoryTables.all.episode.filter { it.table !== Laters }, StoryTables.all.title)
        for (name in listOf("_fixtures/mini", "_fixtures/three", "demo-two", "tareekh")) {
            val source =
                assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/$name")).getOrNull(), name)
            val packs =
                source
                    .packs(
                        StoryTables.all,
                    ).map { assertNotNull(it.getOrNull(), it.problemsOrEmpty().toString()) }
            assertTrue(packs.isNotEmpty(), name)
            assertEquals(source.packs(before).map { it.getOrNull() }, packs, name)
        }
    }

    private companion object {
        const val EVENING = """
            @ Bruno
            23:52 Bruno: Look under the mat.
            23:55 Orla: [photo] [location pin] Here.
            * The lamp flickers.
            2 Mar 2031 Bruno: An older one.
            00:05 Bruno: Good night.
        """
    }
}
