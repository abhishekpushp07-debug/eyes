package studio.script.compiler

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import studio.kernel.SourceRef
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.Need
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.compiler.report.NeedsTable
import studio.script.compiler.report.unsaid
import studio.script.compiler.sem.EventKinds
import studio.script.model.story.StoryTable
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively
import kotlin.io.path.deleteRecursively
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class NeedsTableTest {
    /** Counted by hand in the two scripts of `mini`, line by line. */
    @Test
    fun aSmallTitleAsksForExactlyWhatWasCountedByHand() {
        val needs = needs(storySource("_fixtures/mini"))
        assertEquals(
            mapOf(
                "EVENT" to
                    "app.notice banners call.dialing call.ended call.missed=2 card draft.deleted email group.added " +
                    "group.created group.joined group.left group.removed ledger.synced msg.delayed msg.deleted " +
                    "msg.media=2 msg.private narration notification=2 presence.online presence.seen reminder " +
                    "typing.start typing.stop",
                "PAPER" to "ledger pin=3",
                "PROMPT" to "card clock compare proof reply search",
                "SCREEN" to "chat=3 files ledger messages=2 scene",
            ),
            counted(needs.filter { it.episode == FIRST }),
        )
        assertEquals(
            mapOf(
                "EVENT" to
                    "notification perm.request recorder.off recorder.on ride.shared ride.update typing.start",
                "PAPER" to "pin",
                "PROMPT" to "cross proof",
                "SCREEN" to "chat scene",
            ),
            counted(needs.filter { it.episode == SECOND }),
        )
        assertEquals(setOf<NeedState>(NeedState.Ready), needs.mapTo(mutableSetOf()) { it.state })
        assertEquals(
            listOf("1 pin 7", "1 pin 23", "1 clock 24", "1 compare 50", "1 search 53", "2 cross 21"),
            needs.filter { it.bound }.map { "${it.episode} ${it.name} ${it.ref.line}" },
        )
    }

    @Test
    fun theLargeEpisodeAsksForEveryKindOfNoteAndSaysWhatWaits() {
        val needs = needs(storySource("_fixtures/big"))
        val counts = counted(needs)
        assertEquals("away=4 change=15 same=16", counts["PHONE"])
        assertEquals("answer video", counts["FILM"])
        assertEquals("pin=30", counts["PAPER"])
        assertEquals("action=4 card=9 clock=5 compare=4 cross=4 dialog=4 proof=5 reply=5 search=5", counts["PROMPT"])
        assertEquals(emptyList(), needs.filter { it.state == NeedState.New })
        assertEquals("how.channel how.search how.search.exact", counted(needs.filter { it.bound })["NOTE"])
        assertEquals(emptyList(), needs.filter { it.bound && it.state != NeedState.Ready })
        assertEquals(NeedState.Planned(TICKS), needs.first { it.name == "ticks" }.state)
        val page = NeedsTable.markdown(needs)
        assertTrue("| a film with its length |  | 1 | 0 | e1.story: " in page, page)
        assertTrue(page.indexOf("play as plain text until then") < page.indexOf("## These play"))
    }

    @Test
    fun theFirstTitleAsksForNothingUnknown() {
        val needs = needs(storySource())
        assertEquals(emptyList(), needs.filter { it.state == NeedState.New }.map { it.kind to it.name }.distinct())
        val both = (needs + needs(storySource("_fixtures/big"))).groupBy({ it.kind }, { it.name })
        // A table that waits for its phase stands in no fixture. It has a test of its own below.
        assertEquals(NeedKind.entries.toSet() - NeedKind.TABLE, both.keys)
        assertTrue(both.getValue(NeedKind.PROMPT).distinct().size >= PROMPTS)
        assertTrue(both.getValue(NeedKind.SCREEN).distinct().size >= SCREENS)
    }

    @Test
    fun aToolNobodyKnowsIsNewAtItsLine() =
        copy { folder ->
            val script = folder.resolve("seasons/s1/e2.story")
            Files.writeString(
                script,
                "? RADAR · Where is the van?\n- [ok] North => It turns.\n",
                StandardOpenOption.APPEND,
            )
            val new = needs(read(folder)).single { it.state == NeedState.New }
            assertEquals(NeedKind.PROMPT to "RADAR", new.kind to new.name)
            assertEquals(script.readLines().size.dec(), new.ref.line)
            assertTrue("## Nobody knows these yet" in NeedsTable.markdown(listOf(new)))
        }

    /** Bound as a card it is a card, whatever word it begins with. Nobody has to build anything for it. */
    @Test
    fun aWordThatIsBoundAsACardIsNoToolThatIsMissing() =
        copy { folder ->
            val season = folder.resolve("seasons/s1")
            val question = "? RADAR · Where is the van?\n- [ok] North => It turns.\n"
            Files.writeString(season.resolve("e2.story"), question, StandardOpenOption.APPEND)
            val card = "\n[[choice]]\nat = \"RADAR\"\npresent = \"card\"\n"
            Files.writeString(season.resolve("e2.bind.toml"), card, StandardOpenOption.APPEND)
            assertEquals("card", needs(read(folder)).last { it.kind == NeedKind.PROMPT }.name)
        }

    @Test
    fun anObjectToTurnStandsOnThePageWithItsLine() =
        copy { folder ->
            val file = folder.resolve("seasons/s1/e1.bind.toml")
            val line = file.readLines().size.inc()
            Files.writeString(file, "[[model]]\npin = \"P01\"\nasset = \"box\"\n", StandardOpenOption.APPEND)
            val page = NeedsTable.markdown(needs(read(folder)))
            assertTrue("| an object to turn |  | 1 | 1 | e1.bind.toml: $line |" in page, page)
        }

    /** Whoever goes through the story from its top wants the notes and the lines in one order. */
    @Test
    fun theNeedsOfAChapterStandInItsOrder() {
        val lines = needs(storySource("_fixtures/big")).filter { it.ref.file.endsWith(".story") }.map { it.ref.line }
        assertTrue(lines.size > TICKS)
        assertEquals(lines.sorted(), lines)
    }

    /** A line of the chat plays from its words alone, so nobody reads that it waits for a binding. */
    @Test
    fun whatNeedsNoBindingIsNotSaidToLackOne() {
        val small = SmallTitle("@ Tove\n06:05 Tove: Look [photo]\n? Who?\n- [ok] Tove => Yes.")
        assertEquals(emptyList(), needs(small.source).filter { it.unsaid }.map { it.name })
    }

    /** The maker looks the lines up one by one, and one that stands there twice looks like a slip. */
    @Test
    fun twoPicturesOfOneLineNameItOnce() {
        val here = SourceRef("e1.story", SECOND)
        val photo = Need(NeedKind.PICTURE, "photo", FIRST, here, NeedState.Ready, false)
        val page = NeedsTable.markdown(listOf(photo, photo, photo.copy(ref = here.copy(line = TICKS))))
        assertTrue("| a photograph |  | 3 | 0 | e1.story: $SECOND, $TICKS |" in page, page)
    }

    @Test
    fun aMediaNoteIsBoundWhereItsPictureIs() =
        copy { folder ->
            val script = folder.resolve("seasons/s1/e1.story")
            val lines = script.readLines().toMutableList()
            for (start in listOf("+ P03 ", "+ P01 ")) {
                lines.add(lines.indexOfFirst { it.startsWith(start) }, "# MEDIA: P0101")
            }
            Files.write(script, lines)
            val notes = needs(read(folder)).filter { it.kind == NeedKind.NOTE }
            assertEquals(listOf("media", "media"), notes.map { it.name })
            assertEquals(listOf(true, false), notes.map { it.bound })
        }

    @Test
    fun aTableOfALaterPhaseIsANeedAtItsLine() =
        copy { folder ->
            val file = folder.resolve("seasons/s1/e2.bind.toml")
            val line = file.readLines().size.inc()
            Files.writeString(file, "[made]\nfirst = \"one\"\n", StandardOpenOption.APPEND)
            val made = StoryTable("made", MapSerializer(String.serializer(), String.serializer()))
            val source = read(folder)
            val tree = Binder.bind(source, storyTree(source), StoryTables(listOf(WriterTable(made)), emptyList()))
            val table = NeedsTable.of(source, tree).single { it.kind == NeedKind.TABLE }
            assertEquals(
                Need(NeedKind.TABLE, "made", SECOND, SourceRef("e2.bind.toml", line), NeedState.Ready, true),
                table,
            )
        }

    @Test
    fun theListNamesEveryEventOnceAndInOrder() {
        val rows = Abilities.rows.map { it.kind to it.name }
        assertEquals(rows.sortedWith(compareBy({ it.first }, { it.second })), rows)
        assertEquals(rows.distinct(), rows)
        val events = EventKinds::class.java.fields.mapNotNull { it.get(null) as? String }
        val screens = setOf(EventKinds.LOCATION, EventKinds.LEDGER_OPEN)
        assertEquals(
            emptyList(),
            events - screens - rows.filter { it.first == NeedKind.EVENT }.map { it.second }.toSet(),
        )
    }

    @OptIn(ExperimentalPathApi::class)
    private fun copy(use: (Path) -> Unit) {
        val folder = Files.createTempDirectory("needs")
        try {
            val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
            mini.copyToRecursively(folder, followLinks = false, overwrite = true)
            use(folder)
        } finally {
            folder.deleteRecursively()
        }
    }

    private fun read(folder: Path): TitleSource = assertNotNull(ManifestReader.read(folder).getOrNull())

    private fun needs(source: TitleSource): List<Need> = NeedsTable.of(source, Binder.bind(source, storyTree(source)))

    /** `name=times` in the order of the alphabet, a single one without its number. */
    private fun counted(needs: List<Need>): Map<String, String> =
        needs.groupBy { it.kind.name }.mapValues { (_, rows) ->
            val names = rows.groupingBy { it.name }.eachCount().toSortedMap()
            names.entries.joinToString(" ") { (name, times) -> if (times == ONCE) name else "$name=$times" }
        }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val ONCE = 1
        const val TICKS = 29
        const val PROMPTS = 5
        const val SCREENS = 6
    }
}
