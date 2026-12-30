package studio.script.compiler

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Abilities
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What the writer says in the evening about things nobody has built. The story has three of them, two of one kind. */
class WaitsForTest {
    /** Everything the compiler says about needs, `file:line: words`, for the rows of `book/needs.toml`. */
    private fun told(
        rows: String?,
        release: Boolean = false,
        story: SmallTitle = story(),
    ): List<String> =
        compiled(rows, release, story).compilation.problems.filter { it.code.name == "STORY_NEED_OPEN" }.map {
            assertEquals(Severity.WARNING, it.severity)
            "${it.ref?.file}:${it.ref?.line}: ${it.message}".replace("seasons/s1/", "")
        }

    private fun compiled(
        rows: String?,
        release: Boolean,
        story: SmallTitle,
    ): PreparedTitle {
        val root = story.source.titleDir
        rows?.let {
            Files.writeString(
                Files.createDirectories(root.resolve("book")).resolve("needs.toml"),
                it.trimIndent(),
            )
        }
        val made =
            Emitter.prepare(
                assertNotNull(ManifestReader.read(root).getOrNull()),
                CompileOptions(release = release),
            )
        assertEquals(emptyList(), made.compilation.problems.filter { it.severity == Severity.ERROR })
        return made
    }

    private fun story(targets: String = "") =
        SmallTitle(STORY.trimIndent()).bind(FIRST, "${QUESTION.trimIndent()}\n${targets.trimIndent()}\n")

    @Test
    fun whatNobodyBuiltCostsNothingUntilARelease() {
        assertEquals(emptyList(), told(null))
        val later = "Phase 53 brings this: choose the way a word is told. It plays as plain text. $FOR_GOOD"
        val new = "Nobody builds this yet: prompt RADAR. It plays as plain text. $FOR_GOOD"
        assertEquals(listOf("e1.story:4: $later", "e1.story:10: $later", "e1.story:13: $new"), told(null, true))
    }

    @Test
    fun aRowSaysHowItIsMet() {
        val rows =
            """
            [[need]]
            what = "Choose the way a word is told"
            met = "later"
            [[need]]
            what = "choose the way a word is told"
            at = "e1 SEND · How does the first"
            met = "text"
            [[need]]
            what = "prompt `RADAR`"
            met = "text"
            """
        assertEquals(emptyList(), told(rows))
        // The one at its line stays text for good. The other one still waits.
        assertEquals(listOf("e1.story:10"), told(rows, true).map { it.substringBefore(": ") })
    }

    private fun row(
        what: String,
        met: String,
        at: String? = null,
    ) = "[[need]]\nwhat = \"$what\"\nmet = \"$met\"\n" + at?.let { "at = \"e1 $it\"\n" }.orEmpty()

    @Test
    fun aWrongRowSaysWhatToWrite() {
        val way = "choose the way a word is told"
        val twice = row(way, "later") + row("prompt RADAR", "later") + row(way, "text")
        assertEquals(
            listOf("book/needs.toml:7: Line 1 says already how this is met. Take one of the two out"),
            told(twice),
        )
        val near = "Did you mean \"$way\"?"
        val name = "book/needs.toml:1: The story asks for nothing of this name. $near"
        assertEquals(listOf(name), told(row("choose the way a word is said", "later")))
        val place = "book/needs.toml:1: That line does not ask for it. Name another line, or leave out at"
        assertEquals(listOf(place), told(row(way, "later", "RADAR")))
        val none = "book/needs.toml:1: Nothing says how it plays at e1.story:4. Write its binding, or met = \"later\""
        assertEquals(listOf(none), told(row(way, "binding")))
        val here = "book/needs.toml:1: Its phase is here. Write its binding, or met = \"text\" if it stays plain text"
        assertEquals(listOf(here), told(row("a question on a card", "later")))
        val spare = row("prompt RADAR", "later") + row("prompt RADAR", "text", "RADAR")
        val out = "book/needs.toml:1: Every place has a row of its own. Take this one out"
        assertEquals(listOf(out), told(spare))
        val quiet = row("a question on a card", "text") + row(way, "later")
        assertEquals(emptyList(), told(quiet))
    }

    @Test
    fun aBindingForAThingThatWaitsIsNamedAtTheRow() {
        val targets = WAYS.trimIndent()
        val way = "choose the way a word is told"
        val both =
            "e1.bind.toml:1 says already how it plays. Take that out, or write met = \"binding\""
        for (met in listOf("later", "text")) {
            assertEquals(listOf("book/needs.toml:1: $both"), told(row(way, met), false, story(targets)))
        }
        val split = row(way, "binding", "SEND · How does the first") + row(way, "later")
        assertEquals(emptyList(), told(split, false, story(targets)))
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
        assertContains(Files.readString(page), "[[need]]")
    }

    private companion object {
        const val FIRST = 1
        const val FOR_GOOD = "For good? Then met = \"text\" in book/needs.toml"
        const val STORY = """
            @ Tove
            06:05 Tove: The key is gone
            ? SEND · How does the first word go out?
            - [ok] By phone => {HERE}
            - [ok] To the face => Tove: "Fine."
            % IF HERE | Here
            06:06 ME: It is under the pot.
            % END
            ? SEND · How does the second word go out?
            - [ok] By hand => Tove: "Fine."
            - [ok] To her door => Tove: "Fine."
            ? RADAR · Where is the van?
            - [ok] North => Tove: "Fine."
            ? What now
            - [ok] Wait => Tove: "Fine."
        """
        const val WAYS = """

            [[choice.option]]
            at = "By phone"
            targets = ['thread(tove)']
            [[choice.option]]
            at = "To the face"
            targets = ['contact(tove)']
        """
        const val QUESTION = """
            [[choice]]
            at = "SEND · How does the first"
            tool = "channel"
        """
    }
}
