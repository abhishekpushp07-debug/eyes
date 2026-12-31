package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.check.FairPlay
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import java.nio.file.Files
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Two questions make four roads. What answers a third question comes on some of them. */
@Suppress("MagicNumber")
internal class FairPlayTest {
    @Test
    fun anAnswerThatComesTooLateOnOneRoadOfFourIsFoundOnThatRoadOnly() {
        val roads = listOf("A", "-A+B", "-A-B").mapIndexed(::van)
        assertEquals(emptyList(), find(roads.flatten() + FIND))
        val found = find(roads.take(2).flatten() + FIND + roads.last()).single()
        assertEquals(ASKED, found.ref?.line)
        assertTrue("On IF -A-B this" in found.message, found.message)
        assertTrue("the message of line 11, 14, 20 comes later" in found.message, found.message)
        assertEquals(Severity.WARNING, found.severity)
    }

    @Test
    fun aRoadIsSaidWithNoMoreWordsThanItNeeds() {
        assertTrue("On every road " in find(FIND + VAN).single().message)
        val onA = van(0, "A")
        assertTrue("On IF -A this" in find(onA + FIND).single().message)
        val twice = onA + van(1, "B")
        assertTrue("On IF -A-B this" in find(twice + FIND).single().message)
        // The question itself stands on the road where the van has come.
        assertEquals(emptyList(), find(onA + "% IF A | ask" + FIND + "% END"))
    }

    @Test
    fun onePaperOfSeveralIsEnoughAndAnOfferCounts() {
        val proof =
            listOf("? What shows it?", "- [pin P01/P02] The slip => Guest: \"Yes.\"", "- [pin P03 x] The key => No.")
        val slips =
            listOf(
                "% IF A | one",
                "+ P01 | Slip | A slip.",
                "% END",
                "% IF -A | two",
                "+ P02 | Stub | A stub.",
                "% END",
            )
        val key = "+ P03 | Key | A key."
        assertEquals(emptyList(), find(slips + key + proof))
        val found = find(slips + key + proof.map { it.replace("P01/P02", "P02") }).single()
        assertTrue(
            "On IF A this question can come before its answer: pin P02 comes later or not at all." in found.message,
            found.message,
        )
    }

    /** The phone takes a message by its words as they stand. A vowel sign or a full stop makes other words there. */
    @Test
    fun aMessageThatThePhoneWouldNotTakeIsNoAnswer() {
        for ((early, answer) in listOf("I know nothing." to "No.", "वह मिल गया।" to "मेल गया।")) {
            val bind = BIND.replace(MESSAGE, """message(guest,10:05,"$answer")""")
            val found = find(listOf("10:02 Guest: $early") + FIND + "10:05 Guest: $answer", bind)
            assertEquals(1, found.size, "\"$early\" is not \"$answer\"")
        }
        // Capitals it levels, so the same words said louder before are taken.
        assertEquals(emptyList(), find(listOf("10:02 Guest: THE VAN IS GREY.") + FIND + VAN))
    }

    /** The script itself cannot name a paper before it comes. A binding can. */
    @Test
    fun aPaperThatComesLaterInTheSameEpisodeIsTooLate() {
        val paper = "+ P01 | Slip | A slip."
        val bind = BIND.replace(MESSAGE, "pin(P01)")
        assertEquals(emptyList(), find(listOf(paper) + FIND, bind))
        val late = find(FIND + paper, bind).single()
        assertTrue(
            "On every road this question can come before its answer: pin P01 comes later" in late.message,
            late.message,
        )
        val offered =
            listOf("? Look at the slip?", "- [ok] Look. => There it is.", "- [x] Leave it. => It will keep.", paper)
        val skipped = find(offered + FIND, bind + OFFER).single()
        assertTrue("pin P01 comes only with the right answer to line 10." in skipped.message, skipped.message)
    }

    /** Tonight it is a warning, and a release waits for it, for a message and for a paper. The writer's word ends it. */
    @Test
    fun aRoadWithoutTheAnswerStopsAReleaseUnlessItIsMeant() {
        val paper = "% IF A | a paper\n+ P01 | Slip | A slip.\n% END".lines() + FIND
        for ((lines, bind) in listOf(van(0, "A") + FIND to BIND, paper to BIND.replace(MESSAGE, "pin(P01)"))) {
            assertEquals(Severity.WARNING, find(lines, bind).single().severity)
            val stop = find(lines, bind, release = true).single()
            assertEquals(Severity.ERROR to asked(lines), stop.severity to stop.ref?.line)
            assertTrue(stop.message.endsWith("If it is meant, write '# MEANT: why' above it."), stop.message)
            val meant = lines.take(lines.indexOf(FIND.first())) + "# MEANT: he finds out later" + FIND
            assertEquals(emptyList(), find(meant, bind, release = true))
            // Above another question it says nothing about this one.
            assertEquals(1, find(listOf("# MEANT: he lies") + lines, bind, release = true).size)
        }
    }

    /** Fifteen flags decide whether the van came. Nobody follows so many, and nobody is told that all is well. */
    @Test
    fun aQuestionOnTooManyFlagsIsNeverPassedOverInSilence() {
        val flags = ('C'..'Q').toList()
        val questions =
            flags.flatMap { listOf("? Is $it true?", "- [ok] Yes => It is. {$it}", "- [ok] No => It is not.") }
        val again = VAN.replace("05", "09")
        val late = questions + van(0, flags.joinToString("+")) + FIND + again
        val found = find(late, code = UNCHECKED).single()
        assertEquals(Severity.WARNING to asked(late), found.severity to found.ref?.line)
        val many = "Not checked: this question hangs on 15 flags, more than the studio can follow."
        assertTrue(many in found.message, found.message)
        assertTrue("the message of line" in found.message, found.message)
        assertEquals(emptyList(), find(late))
        assertEquals(Severity.ERROR, find(late, release = true, code = UNCHECKED).single().severity)
        val meant = questions + van(0, flags.joinToString("+")) + "# MEANT: I walked them all" + FIND + again
        assertEquals(emptyList(), find(meant, release = true, code = UNCHECKED))
        // With one flag less than the limit it is told exactly.
        val few = questions + van(0, flags.take(12).joinToString("+")) + FIND + again
        assertEquals(1 to 0, find(few).size to find(few, code = UNCHECKED).size)
        // The first two flags alone prove this one fair, whatever the others do.
        val fair = questions + van(0, "C") + van(1, "-C") + van(2, flags.joinToString("+")) + FIND
        assertEquals(0 to 0, find(fair).size to find(fair, code = UNCHECKED).size)
    }

    private fun asked(lines: List<String>) = START.lines().size + lines.indexOf(FIND.first()).inc()

    /** The first film may be skipped. So it is as if nobody had said it, until the story says it too. */
    @Test
    fun whatOnlyTheOpeningFilmSaysIsNotKnown() {
        val said = listOf("? What did she lose?", "- [ok] Her grey bag => Guest: \"Right.\"", "- [x] A key => No.")
        val message = opening(said).single().message
        assertTrue("'Her grey bag' comes only in the opening film, which a player may skip." in message, message)
        assertEquals(emptyList(), opening(listOf("10:05 Guest: I lost her grey bag.") + said))
        assertEquals(emptyList(), opening(said.map { it.replace("grey", "green") }))
        assertEquals(emptyList(), opening(said.map { it.replace("[x]", "[ok]") }))
        val typed = BIND.replace(MESSAGE, """text("grey bag")""")
        assertEquals(1, opening(FIND, typed).size)
        val shown = opening(FIND, BIND.replace(MESSAGE, "moment(first-night,20)")).single().message
        assertTrue("the film first-night comes only in the opening film" in shown, shown)
        assertEquals(emptyList(), opening(FIND, BIND.replace(MESSAGE, "moment(second-night,20)")))
    }

    private fun opening(
        lines: List<String>,
        bind: String = BIND,
    ): List<Problem> {
        val strip = FilmStrip(AssetId("first-strip"), 5, 5)
        val words = FilmWords(heard = listOf(HeardLine(10, 20, "Where is her grey bag?")))
        val stills = FilmStills(AssetId("first-poster"), strip)
        val film = FilmDef(AssetId("first-night"), FilmSize(100, 25, 360, 640), stills, words)
        return find(lines, bind, FilmTable(listOf(film), film.id))
    }

    @Test
    fun everyTitleInTheTreeIsFairOrItsFindingsAreListed() {
        val found =
            TITLES.associateWith { title ->
                val source = storySource(title)
                val problems = source.manifest.seasons.flatMap { checkSeason(source, it).problems }
                problems.filter { it.code == CODE }.map { "${it.ref?.file}:${it.ref?.line}" }
            }
        // A player who does not open the chat at line 106 has no P03, and line 137 asks for it on the road ASKED.
        val known = mapOf(TITLES.first() to listOf("seasons/s1/e1.txt:137"))
        assertEquals(TITLES.associateWith { known[it].orEmpty() }, found)
    }

    /** The same words at another minute each time. */
    private fun van(
        at: Int,
        road: String,
    ) = listOf("% IF $road | a van", VAN.replace("05", "0${at + 5}"), "% END")

    @OptIn(ExperimentalPathApi::class)
    private fun find(
        lines: List<String>,
        bind: String = BIND,
        films: FilmTable? = null,
        release: Boolean = false,
        code: ProblemCode = CODE,
    ): List<Problem> {
        val folder = Files.createTempDirectory("fair")
        try {
            val scripts = folder.resolve("seasons/s1").createDirectories()
            folder.resolve("title.toml").writeText(TITLE)
            folder.resolve("cast.toml").writeText(CAST)
            scripts.resolve("e1.story").writeText((START.lines() + lines + END).joinToString("\n", postfix = "\n"))
            if (lines.containsAll(FIND)) scripts.resolve("e1.bind.toml").writeText(bind)
            val source = assertNotNull(ManifestReader.read(folder).getOrNull())
            val season = source.manifest.seasons.single()
            val checked = checkSeason(source, season)
            assertEquals(emptyList(), checked.problems.filter { it.severity == Severity.ERROR })
            val shipped = if (release) Emitter.prepare(source, CompileOptions(release = true)).compilation else null
            if (films == null) return (shipped?.problems ?: checked.problems).filter { it.code == code }
            // No file holds films yet, so the table is put beside the script here.
            val table = mapOf(FilmTable.TABLE.name to FilmTable.TABLE.encode(films))
            val episodes = checked.episodes.map { it.copy(pack = it.pack.withTables(emptyMap(), table)) }
            return FairPlay.check(SeasonInput(source, checked.tree, episodes))
        } finally {
            folder.deleteRecursively()
        }
    }

    private companion object {
        val CODE = ProblemCode.STORY_ANSWER_ABSENT
        val UNCHECKED = ProblemCode.STORY_ANSWER_UNCHECKED
        val TITLES = listOf("tareekh", "_fixtures/mini", "demo-two", "_fixtures/big")
        const val MESSAGE = """message(guest,10:05,"The van is grey.")"""
        const val ASKED = 16
        const val VAN = "10:05 Guest: The van is grey."
        const val END = "! 23:00 · Guest · See you tomorrow"
        val FIND = listOf("? FIND · What came?", "- [ok] The van => Guest: \"Right.\"", "- [x] A bus => No.")
        const val OFFER = """[[choice]]
at = "Look at the slip?"
present = "action"
resolve = "optional"
[[choice.option]]
at = "Look."
targets = ['thread(guest)']
[[choice.option]]
at = "Leave it."
targets = ['text("Leave it.")']
[[pin]]
id = "P01"
grant = "manual"
source = 'message(guest,10:00,"Hello.")'
"""
        const val BIND = """[[choice]]
at = "FIND"
present = "tool"
tool = "search"
[[choice.option]]
at = "The van"
targets = ['$MESSAGE']
[[choice.option]]
at = "A bus"
targets = ['text("bus")']
"""
        const val TITLE = """id = "fair"
name = "Fair"
version = 1
engineApi = 1
[vocab]
tools = { FIND = "search" }
[[seasons]]
id = "s1"
name = "One"
episodes = [{ id = "e1", number = 1, file = "e1.story" }]
[[apps]]
id = "chat"
kind = "chat"
label = "Chat"
"""
        const val CAST = """[[contacts]]
id = "me"
name = "ME"
kind = "ME"
[[contacts]]
id = "guest"
name = "Guest"
kind = "PERSON"
[[threads]]
id = "guest"
written = "Guest"
title = "Guest"
kind = "CHAT"
host = "chat"
members = ["me", "guest"]
"""
        const val START = """= EP 1 | Fair | 1 Jan 2030 | A short day at the front desk, made up.
@ Guest
10:00 Guest: Hello.
? Is it open?
- [ok] Yes => It is. {A}
- [ok] No => It is not.
? Is it late?
- [ok] Yes => It is. {B}
- [ok] No => It is not."""
    }
}
