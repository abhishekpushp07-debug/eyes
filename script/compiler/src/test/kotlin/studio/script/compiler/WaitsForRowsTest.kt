package studio.script.compiler

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.check.open
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Abilities
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The rows of `book/needs.toml`: what each may say, and what a wrong one is told. */
internal class WaitsForRowsTest : WaitsForSample() {
    @Test
    fun aRowSaysHowItIsMet() {
        val rows =
            """
            [[need]]
            what = "A paper to sign or to refuse"
            met = "later"
            by = "S14"
            [[need]]
            what = "a paper to sign or to refuse"
            at = "e1 SEND · How does the first"
            met = "text"
            why = "The list says the same"
            by = "writer"
            [[need]]
            what = "prompt `RADAR`"
            met = "text"
            why = "Nobody misses the van"
            by = "writer"
            """
        assertEquals(emptyList(), told(rows))
        // The one at its line stays text for good. The other one still waits, and the row says for whom.
        assertEquals(
            listOf("STOP e1.story:10: Phase 70 brings this (S14)"),
            told(rows, true).map { it.substringBeforeLast(": ") },
        )
    }

    /** A reason without a name, or a name without a reason, is nobody's decision. */
    @Test
    fun aRowThatStaysTextWithoutAReasonIsNamedAtItsLine() {
        val van = "[[need]]\nwhat = \"prompt RADAR\"\nmet = \"text\"\n"
        val later = row("a paper to sign or to refuse", "later")
        val why = "book/needs.toml:4: Say in three words or more why this stays plain text: why = \"...\""
        val somebody = "Say who decided that this stays plain text, a part in the work or initials"
        val who = "book/needs.toml:4: $somebody: by = \"writer\""
        for ((reason, said) in listOf(
            "" to why,
            "by = \"writer\"" to why,
            "why = \"not  needed \"\nby = \"writer\"" to why,
            "why = \"Nobody misses the van\"" to who,
            "why = \"Nobody misses the van\"\nby = \" \"" to who,
        )) {
            assertEquals(listOf(said), told(later + van + reason))
            // The van itself is not named beside it: one thing to mend, one line.
            assertEquals(listOf("STOP $said"), told(later + van + reason, true).filterNot { "e1.story" in it })
            assertEquals(emptyList(), told(later + van + reason, true).filter { "RADAR" in it })
        }
    }

    /** A line of the second season is not a line of the first one. */
    @Test
    fun aRowOfAnotherSeasonSaysNothingOfThisOne() {
        val story = SmallTitle("@ Tove\n06:05 Tove: The key is gone\n# DRAFT: D01\n@ Rask")
        val root = story.source.titleDir
        root.resolve("seasons/s1").toFile().copyRecursively(root.resolve("seasons/s2").toFile())
        val title = root.resolve("title.toml")
        val one = Files.readString(title)
        val season = "[[seasons]]" + one.substringAfter("[[seasons]]").substringBefore("[vocab]")
        val later = season.replace("\"s1\"", "\"s2\"").replace("{id=\"", "{id=\"late-")
        Files.writeString(title, one.replace(season, season + later))
        val row = row("a draft kept on one phone", "text") + "at = 's2 e1 message(tove, 06:05, \"The key\")'\n"
        assertEquals(
            listOf("book/needs.toml:1", "STOP e1.story:4", "STOP seasons/s2/e1.story:4"),
            told(row, true, story).map { it.substringBefore(": ") },
        )
    }

    /** No `at` can name a change of place, so the first line under it stands for it. */
    @Test
    fun aRowReachesANoteAboveAChangeOfPlace() {
        fun draft() = SmallTitle("@ Tove\n06:05 Tove: The key is gone\n# DRAFT: D01\n@ Rask\n06:06 Rask: Come in")
        val waits = "Phase 52 brings this: a draft kept on one phone. It plays as plain text"
        assertEquals(listOf("STOP e1.story:4: $waits. $FOR_GOOD"), told(null, true, draft()))
        val row = "[[need]]\nat = 'e1 message(rask, 06:06, \"Come\")'\nmet = \"text\"\n$SIGNED"
        assertEquals(emptyList(), told(row, true, draft()))
    }

    /** What cannot be read has a line to mend already, and half a story would accuse the other half. */
    @Test
    fun aBrokenTableOfNeedsSaysOnlyWhatIsBrokenInIt() {
        val root = story().source.titleDir
        val file = Files.createDirectories(root.resolve("book")).resolve("needs.toml")
        Files.writeString(file, "[[need]]\nmet = \"never\"")
        val title = assertNotNull(ManifestReader.read(root).getOrNull())
        val problems = Emitter.prepare(title, CompileOptions(release = true)).compilation.problems
        val stops = problems.filter { it.severity == Severity.ERROR }.map { "${it.ref?.file}:${it.ref?.line}" }
        assertEquals(listOf("book/needs.toml:2"), stops)
        assertEquals(emptyList(), problems.filter { it.code.name.startsWith("STORY_NEED_") })
    }

    private fun row(
        what: String,
        met: String,
        at: String? = null,
    ) = "[[need]]\nwhat = \"$what\"\nmet = \"$met\"\n" + at?.let { "at = \"e1 $it\"\n" }.orEmpty() +
        if (met == "text") SIGNED else ""

    /** Without the lines of the story that no row speaks of. */
    private fun rowsOnly(
        rows: String,
        story: SmallTitle = story(),
    ) = told(rows, story = story).filter { it.startsWith("book/") }

    @Test
    fun aWrongRowSaysWhatToWrite() {
        val way = "a paper to sign or to refuse"
        val twice = row(way, "later") + row("prompt RADAR", "later") + row(way, "text")
        assertEquals(
            listOf("book/needs.toml:7: Line 1 says already how this is met. Take one of the two out"),
            rowsOnly(twice),
        )
        val near = "Did you mean \"$way\"?"
        val name = "book/needs.toml:1: The story asks for nothing of this name. $near"
        assertEquals(listOf(name), rowsOnly(row("a paper to sign or to return", "later")))
        val place = "book/needs.toml:1: That line does not ask for it. Name another line, or leave out at"
        assertEquals(listOf(place), rowsOnly(row(way, "later", "RADAR")))
        val none = "book/needs.toml:1: Nothing says how it plays at e1.story:4. Write its binding, or met = \"later\""
        assertEquals(listOf(none), rowsOnly(row(way, "binding")))
        val done = "book/needs.toml:1: This plays by now, and nothing is missing. Take the row out"
        for (met in listOf("later", "text")) {
            assertEquals(listOf(done), rowsOnly(row("a question on a card", met)))
        }
        val here = "Its phase is here. Write its binding, or met = \"text\" with why and by if it stays plain text"
        val found = told(row("search the phone", "later"), story = search())
        assertEquals(listOf("book/needs.toml:1: $here"), found)
        val empty = "Say what this row is about: what = \"...\", a line of the script in at, or both"
        assertEquals(listOf("book/needs.toml:1: $empty"), rowsOnly("[[need]]\nmet = \"later\""))
        val spare = row("prompt RADAR", "later") + row("prompt RADAR", "text", "RADAR")
        val out = "book/needs.toml:1: Every place has a row of its own. Take this one out"
        assertEquals(listOf(out), rowsOnly(spare))
        assertEquals(emptyList(), told(row("prompt RADAR", "text") + row(way, "later")))
    }

    @Test
    fun aBindingForAThingThatWaitsIsNamedAtTheRow() {
        val targets = WAYS.trimIndent()
        val way = "a paper to sign or to refuse"
        val both =
            "e1.bind.toml:1 says already how it plays. Take that out, or write met = \"binding\""
        for (met in listOf("later", "text")) {
            assertEquals(listOf("book/needs.toml:1: $both"), rowsOnly(row(way, met), story(targets)))
        }
        val split = row(way, "binding", "SEND · How does the first") + row(way, "later")
        assertEquals(emptyList(), rowsOnly(split, story(targets)))
        // Nobody can use the tool before its phase, so its answers are open from the start.
        val pack =
            compiled(null, false, story(targets))
                .seasons
                .single()
                .episodes
                .single()
                .pack
        val ask = pack.ops.indexOfFirst { it is Op.Ask }
        assertContains("${pack.direction.getValue("choice.$ask")}", "\"optionPolicy\":\"always\"")
    }

    @Test
    fun theColumnOfThePageIsAName() {
        assertEquals(Abilities.rows.size, Abilities.rows.distinctBy { it.words.lowercase() }.size)
        val page: Path = Fixtures.repoRoot().resolve("docs/bindings/needs.md")
        val text = Files.readString(page)
        assertContains(text, "[[need]]")
        // The page of the intake sends her here to read what she has to type.
        for (row in Abilities.rows.filter { it.how != null }) assertContains(text.replace("`", ""), "| ${row.words} | ${row.how} |")
    }
}
