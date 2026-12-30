package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.check.FairPlay
import studio.script.compiler.check.SeasonInput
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
            if (films == null) return checked.problems.filter { it.code == CODE }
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
