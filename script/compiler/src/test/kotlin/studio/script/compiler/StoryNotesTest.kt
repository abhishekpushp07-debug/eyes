package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.MediaTags
import studio.script.compiler.resolve.NoteBinder
import studio.script.compiler.sem.DayPhrase
import studio.script.compiler.sem.DayWord
import studio.script.compiler.sem.NoteReader
import studio.script.compiler.sem.NoteWord
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes
import studio.script.compiler.sem.Way
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class StoryNotesTest {
    @Test
    fun everyFormReadsIntoValues() {
        val forms =
            mapOf(
                "PHONE: Asha, from 09:05, the same morning again" to
                    StoryNote.Phone("Asha", clock("09:05"), AT, DayPhrase(DayWord.AGAIN, "morning")),
                "PHONE: Asha, from 09:05, the next day, late" to
                    StoryNote.Phone("Asha", clock("09:05"), AT, DayPhrase(DayWord.NEXT, "day")),
                "PHONE: Asha, from 23:55, later the same day" to
                    StoryNote.Phone("Asha", clock("23:55"), AT, DayPhrase(DayWord.LATER, "day")),
                "PHONE: Asha, from 09:05, against the wall" to StoryNote.Phone("Asha", clock("09:05"), AT),
                "PHONE: Asha, 9.05" to StoryNote.Phone("Asha", clock("09:05"), AT),
                "PHONE: Asha" to StoryNote.Phone("Asha", null, AT),
                "PHONE: Asha, held by Ravi, from 09:05, the next day" to
                    StoryNote.Phone("Asha", clock("09:05"), AT, DayPhrase(DayWord.NEXT, "day"), holder = "Ravi"),
                "PHONE: Asha, held by Ravi" to StoryNote.Phone("Asha", null, AT, holder = "Ravi"),
                "AWAY: 09:00 to 09:20" to StoryNote.Away(clock("09:00"), clock("09:20"), AT),
                "AWAY: 09:00–09:20, in a drawer" to StoryNote.Away(clock("09:00"), clock("09:20"), AT),
                "AWAY END" to StoryNote.AwayEnd(AT),
                "SAME: M0101" to StoryNote.Same("M0101", AT),
                "SEEN: 11:06 by both" to StoryNote.Seen(clock("11:06"), AT),
                "LOCKED: G0201, opens in chapter 5" to StoryNote.Locked("G0201", FIVE, AT),
                "LOCKED: G0201, nobody knows yet" to StoryNote.Locked("G0201", null, AT),
                "REAL TIME: from 09:10 to 09:14" to StoryNote.RealTime(clock("09:10"), FOUR_MINUTES, AT),
                "REAL TIME: from 23:58 to 00:02, at his pace" to StoryNote.RealTime(clock("23:58"), FOUR_MINUTES, AT),
                "REAL TIME: 4 minutes" to StoryNote.RealTime(null, FOUR_MINUTES, AT),
                "DRAFT: D01" to StoryNote.Draft("D01", AT),
                "FUSE: 8" to StoryNote.Fuse(EIGHT, AT),
                "FUSE: 8 seconds" to StoryNote.Fuse(EIGHT, AT),
                "IF NO ANSWER: 2" to StoryNote.NoAnswer(TWO, AT),
                "MEDIA: P0101, P0102b" to StoryNote.Media(listOf("P0101", "P0102b"), AT),
                "HINT 1: Look." to StoryNote.Hint(ONE, AT),
                "HINT 2: Look again." to StoryNote.Hint(TWO, AT),
                "TICKS: one, then two" to StoryNote.Ticks(AT),
                "THEN: the door closes" to StoryNote.Then(AT),
            )
        for ((text, note) in forms) assertEquals(note, assertNotNull(NoteReader.read(" $text ", AT).note, text))
        assertEquals("the door closes", NoteReader.read("THEN: the door closes", AT).words)
    }

    @Test
    fun howNamesTheWayOrLeavesItToAPerson() {
        val ways =
            mapOf(
                "film V0101, second 9 to 11" to Way.Film("V0101", NINE..ELEVEN),
                "film V0101, second 0.09 to 0.11, slowly" to Way.Film("V0101", NINE..ELEVEN),
                "film V0101, second 1.24" to Way.Film("V0101", CLIP..CLIP),
                "film V0101" to Way.Film("V0101", null),
                "object O0201, turn it over" to Way.Thing("O0201"),
                "search \"blue gate\"" to Way.Search("blue gate", null, null),
                "search \"blue\" in N0201, finds nothing" to Way.Search("blue", "N0201", ZERO),
                "search \"blue\", finds 2" to Way.Search("blue", null, TWO),
                "place a call" to Way.Call,
                "phone or face" to Way.PhoneOrFace,
                "search the drawer" to Way.Other,
            )
        for ((text, way) in ways) assertEquals(StoryNote.How(way, AT), NoteReader.read("HOW: $text", AT).note, text)
    }

    @Test
    fun aKnownWordThatCannotBeReadSaysHowToWriteIt() {
        for (text in BROKEN.lines()) {
            val reading = NoteReader.read(text, AT)
            assertNull(reading.note, text)
            val problem = assertNotNull(reading.problem, text)
            assertEquals(
                listOf(ProblemCode.BIND_INVALID, Severity.ERROR, AT),
                problem.run { listOf(code, severity, ref) },
            )
            val word = reading.word?.text ?: "HINT 1"
            assertTrue("'# $word: " in problem.message, problem.message)
        }
    }

    @Test
    fun aSlipOfTheHandNamesTheNearestWord() {
        val slips =
            mapOf(
                "PHNE: Asha" to NoteWord.PHONE,
                "PHNOE: Asha" to NoteWord.PHONE,
                "OHONE: Asha" to NoteWord.PHONE,
                "Phone : Asha" to NoteWord.PHONE,
                "PHONE Asha, from 09:00" to NoteWord.PHONE,
                "PHONE; Asha" to NoteWord.PHONE,
                "AWAY 09:00 to 09:20" to NoteWord.AWAY,
                "AWAY END." to NoteWord.AWAY_END,
                "away end" to NoteWord.AWAY_END,
                "AWAYEND:" to NoteWord.AWAY_END,
                "SMAE: M0101" to NoteWord.SAME,
                "SEE: 11:06" to NoteWord.SEEN,
                "HWO: place a call" to NoteWord.HOW,
                "REALTIME: 90" to NoteWord.REAL_TIME,
                "REAL TIEM: 90" to NoteWord.REAL_TIME,
                "IF NO ANSWR: 2" to NoteWord.NO_ANSWER,
                "HINT1: Look." to NoteWord.HINT_1,
                "THEN" to NoteWord.THEN,
            )
        for ((text, word) in slips) {
            val problem = assertNotNull(NoteReader.read(text, AT).problem, text)
            assertEquals(Severity.WARNING, problem.severity)
            assertTrue("'# ${word.text}${if (word == NoteWord.AWAY_END) "'" else ":'"}" in problem.message, text)
        }
    }

    @Test
    fun aNoteBetweenPeopleSaysNothing() {
        val plain =
            """
            look at the light here
            WHEN: evening
            NAME: still open
            NOW: rain
            Note: how the door sounds
            Locker: the grey one
            how it was: cold
            then she leaves
            PHONES on the table
            THE DOOR: open
            """.trimIndent().lines()
        for (text in plain) {
            assertEquals(
                listOf(null, null, null),
                NoteReader.read(text, AT).run {
                    listOf(word, note, problem)
                },
            )
        }
    }

    @Test
    fun theWritersExamplePlacesEveryNote() {
        val text = Fixtures.read("script/compiler/src/test/fixtures/loose-example.txt")
        val story = place(text)
        assertEquals(emptyList(), story.problems)
        val lines = text.lines()
        val phones = lines.withIndex().filter { "# PHONE:" in it.value }.map { it.index.inc() }
        assertEquals(
            listOf(
                phones[ZERO]..phones[ONE].dec(),
                phones[ONE]..phones[TWO].dec(),
                phones[TWO]..lines.indexOfLast { it.isNotEmpty() }.inc(),
            ),
            story.notes<StoryNote.Phone>().map { it.lines },
        )
        assertEquals(listOf("Asha", "Ravi", "Asha"), phones.map { story.phoneAt(it.inc())?.note?.who })
        val away = story.notes<StoryNote.Away>().single()
        assertEquals(line(lines, "# AWAY:")..line(lines, "# AWAY END"), away.lines)
        assertEquals("@ Asha", lines[assertNotNull(away.item).line.dec()])
        val hints = story.notes<StoryNote.Hint>()
        assertEquals(listOf(ONE, TWO), hints.map { it.note.step })
        assertEquals(setOf(line(lines, "? ")), hints.map { it.item?.line }.toSet())
    }

    @Test
    fun aPhoneInsideAnIfGivesTheOneBeforeBack() {
        val story =
            place(
                """
                # PHONE: Asha
                * One
                % IF OPEN | she hands it over
                # PHONE: Ravi
                * Two
                % END
                * Three
                """,
            )
        assertEquals(emptyList(), story.problems)
        assertEquals(listOf("Asha", "Ravi", "Asha"), listOf(THREE, SIX, EIGHT).map { story.phoneAt(it)?.note?.who })
        assertNull(story.phoneAt(ONE))
    }

    @Test
    fun notesInTheWrongPlaceAreNamedAtTheirLine() {
        val expected =
            mapOf(
                "# PHONE: Asja" to "Did you mean 'Asha'?",
                "# AWAY: 09:00 to 09:20\n* One" to "AWAY END",
                "# AWAY: 09:00 to 09:20\n* One\n# PHONE: Asha\n# AWAY END" to "AWAY END",
                "# AWAY END" to "above this AWAY END",
                "# SAME: M0101\n* One" to "above its message",
                "# SEEN: 11:06" to "under the message",
                "# FUSE: 8" to "above its question",
                "# HINT 1: Look." to "above its question",
                "# FUSE: 8\n? Open?\n- [ok] Yes" to "IF NO ANSWER",
                "# IF NO ANSWER: 2\n? Open?\n- [ok] Yes" to "only 1 answers",
            )
        for ((text, words) in expected) {
            val problem = place(text).problems.first()
            assertEquals(TWO, problem.ref?.line, text)
            assertTrue(words in problem.message, problem.message)
        }
        val seen = place("09:00 Ravi: Here.\n# SEEN: 09:01\n* One")
        assertEquals(TWO, assertNotNull(seen.notes<StoryNote.Seen>().single().item).line)
        assertEquals(emptyList(), place("# FUSE: 8\n# IF NO ANSWER: 1\n? Open?\n- [ok] Yes").problems)
    }

    private fun place(body: String): StoryNotes {
        val text = body.trimIndent()
        val head = if (text.startsWith("= EP")) "" else "= EP 1 | Practice | 1 Jan 2030 | Short practice\n"
        val episode = assertNotNull(AstFixture.parse(head + text).getOrNull(), text)
        val contexts = episode.items.associate { it.ref to Context.InScene }
        val bound = NoteBinder.bind(episode, contexts, MediaTags.extract(episode).value).value
        assertTrue(bound.notes.size == episode.items.count { it is Item.Note })
        return StoryNotes.read(episode, bound.notes, cast)
    }

    private fun line(
        lines: List<String>,
        start: String,
    ): Int = lines.indexOfFirst { it.startsWith(start) }.inc()

    private fun clock(text: String): StoryClock = checkNotNull(StoryClock.parse(text).getOrNull())

    private companion object {
        val BROKEN =
            """
            PHONE:
            PHONE: Asha, from dawn
            AWAY: 09:00
            AWAY: 09:00 to 25:00
            SAME: the one above
            SEEN: later
            HOW:
            HOW: film, second 9
            HOW: film V0101, second 11 to 9
            HOW: film V0101, second nine
            HOW: object on the table
            HOW: search "blue" twice
            LOCKED: G0201, opens in chapter five
            REAL TIME: from 09:10
            REAL TIME: soon
            REAL TIME: from 09:10 to 09:10
            DRAFT: hers
            FUSE: short
            FUSE: 0
            IF NO ANSWER: he leaves
            MEDIA: P0101 and one more
            HINT 1:
            HINT 3: Look.
            HINT: Look.
            TICKS:
            THEN:
            """.trimIndent()
        val AT = SourceRef("e1.story", EIGHT)
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FIVE = 5
        const val SIX = 6
        const val EIGHT = 8
        const val NINE = 9
        const val ELEVEN = 11
        const val CLIP = 84
        const val FOUR_MINUTES = 240
        val cast =
            Cast(
                listOf("ME", "Asha", "Ravi").map {
                    val id = checkNotNull(ContactId.of(it.lowercase()).getOrNull())
                    Contact(id, it, kind = if (it == "ME") ContactKind.ME else ContactKind.PERSON)
                },
            )
    }
}
