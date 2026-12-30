package studio.script.compiler

import org.junit.Test
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.check.open
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.Need
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What the writer says in the evening about things nobody has built, and what a release waits for. The story has three of
 * them, two of one kind.
 */
class WaitsForTest {
    /** Everything the compiler says about needs, `file:line: words`, for the rows of `book/needs.toml`. */
    private fun told(
        rows: String?,
        release: Boolean = false,
        story: SmallTitle = story(),
    ): List<String> =
        compiled(rows, release, story).compilation.problems.filter { it.code.name.startsWith("STORY_NEED_") }.map {
            val stops = if (it.severity == Severity.ERROR) "STOP " else ""
            "$stops${it.ref?.file}:${it.ref?.line}: ${it.message}".replace("seasons/s1/", "")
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
        val others = made.compilation.problems.filter { !it.code.name.startsWith("STORY_NEED_") }
        assertEquals(emptyList(), others.filter { it.severity == Severity.ERROR })
        return made
    }

    private fun story(targets: String = "") =
        SmallTitle(STORY.trimIndent()).bind(FIRST, "${QUESTION.trimIndent()}\n${targets.trimIndent()}\n")

    @Test
    fun whatNobodyBuiltIsNamedOnceTonightAndStopsARelease() {
        val way = "choose the way a word is told. It plays as plain text"
        val van = "prompt RADAR. It plays as plain text"
        val quiet = "Only a release waits for it. Quiet until then: met = \"later\" in book/needs.toml"
        assertEquals(
            listOf(
                "e1.story:4: Phase 53 brings this: $way, at 1 more place too. $quiet",
                "e1.story:13: Nobody builds this yet: $van. $quiet",
            ),
            told(null),
        )
        assertEquals(
            listOf(
                "STOP e1.story:4: Phase 53 brings this: $way. $FOR_GOOD",
                "STOP e1.story:10: Phase 53 brings this: $way. $FOR_GOOD",
                "STOP e1.story:13: Nobody builds this yet: $van. $FOR_GOOD",
            ),
            told(null, true),
        )
    }

    @Test
    fun aRowSaysHowItIsMet() {
        val rows =
            """
            [[need]]
            what = "Choose the way a word is told"
            met = "later"
            by = "S03"
            [[need]]
            what = "choose the way a word is told"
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
            listOf("STOP e1.story:10: Phase 53 brings this (S03)"),
            told(rows, true).map { it.substringBeforeLast(": ") },
        )
    }

    /** A reason without a name, or a name without a reason, is nobody's decision. */
    @Test
    fun aRowThatStaysTextWithoutAReasonIsNamedAtItsLine() {
        val van = "[[need]]\nwhat = \"prompt RADAR\"\nmet = \"text\"\n"
        val later = row("choose the way a word is told", "later")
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

    /** The phase is here and nobody has bound the question, so the player reads a list where he should search. */
    @Test
    fun aBeatThatNobodyBoundStopsAReleaseAtItsLine() {
        val list = "Nothing says yet how this plays: search the phone. It plays as plain text"
        val tonight = "e1.story:4: $list. Only a release waits for it. Write its binding."
        assertEquals(listOf(tonight), told(null, story = search()))
        val stop = "$list. Write its binding. $FOR_GOOD"
        assertEquals(listOf("STOP e1.story:4: $stop"), told(null, true, search()))
        assertEquals(emptyList(), told(null, true, search(bind = WHERE)))
        // A note says more than the question it stands above, and one binding mends both. So only the note is named.
        val note = "# HOW: search \"key\"\n"
        val how = stop.replace("search the phone", "an answer by searching")
        assertEquals(listOf("STOP e1.story:4: $how"), told(null, true, search(note)))
        assertEquals(emptyList(), told(null, true, search(note, WHERE)))
        // A block that names the tool alone is not enough: there is nothing to find.
        val begun = stop.replace("Write its binding.", NO_TARGETS)
        assertEquals(listOf("STOP e1.story:5: $begun"), told(null, true, search(note, FIND)))
        // One row without `what` speaks of everything on its line.
        val all = "[[need]]\nat = \"e1 FIND\"\nmet = \"text\"\n$SIGNED"
        assertEquals(emptyList(), told(all, true, search(note)))
        assertEquals(emptyList(), told(all, true, search()))
        val done = "book/needs.toml:1: This plays by now, and nothing is missing. Take the row out"
        val word = "what = \"a question on a card\"\nmet = \"text\"\n$SIGNED"
        assertEquals(listOf(done), told("[[need]]\n$word", true).filterNot { "e1.story" in it })
    }

    /** The player is told to do it with his own hand, and nothing on the phone answers to it. */
    @Test
    fun anActionWithNothingToTouchStopsARelease() {
        fun desk(targets: String = "") =
            SmallTitle("@ Tove\n06:05 Tove: The key is gone\n$DESK").bind(FIRST, "$ACT$targets")
        val list = "Nothing says yet how this plays: a button on the thing itself. It plays as plain text"
        val tonight = "e1.story:4: $list. Only a release waits for it. $NO_TARGETS"
        assertEquals(listOf(tonight), told(null, story = desk()))
        assertEquals(listOf("STOP e1.story:4: $list. $NO_TARGETS $FOR_GOOD"), told(null, true, desk()))
        assertEquals(emptyList(), told(row("a button on the thing itself", "text", "The slip"), true, desk()))
        // One answer that can be touched is enough: to leave a thing alone is an answer too.
        val one = "[[choice.option]]\nat = \"Take it\"\ntargets = ['thread(tove)']\n"
        assertEquals(emptyList(), told(null, true, desk(one)))
    }

    /** The question is bound and well. Only the note above it waits, and the row for the line is about that. */
    @Test
    fun aRowForAWholeLineLeavesAloneWhatPlays() {
        val fuse = "# FUSE: 8\n# IF NO ANSWER: 2\n"
        val later = "[[need]]\nat = \"e1 FIND\"\nmet = \"later\"\n"
        assertEquals(emptyList(), told(later, story = search(fuse, WHERE)))
        val stops = told(later, true, search(fuse, WHERE)).map { it.substringBefore(": Phase") }
        assertEquals(listOf("STOP e1.story:4", "STOP e1.story:5"), stops)
        // The other way round the first row takes one thing of the line, and the second one the rest.
        val one = "[[need]]\nat = \"e1 FIND\"\nwhat = \"what silence means\"\nmet = \"text\"\n$SIGNED"
        assertEquals(emptyList(), told(one + later, story = search(fuse, WHERE)))
        assertEquals(1, told(one + later, true, search(fuse, WHERE)).size)
    }

    /** What a crew sets to `ready` must be able to be ready: some notes have no binding that anybody could write. */
    @Test
    fun aNoteWaitsForABindingOnlyWhenThereIsOne() {
        fun open(
            name: String,
            state: NeedState = NeedState.Ready,
        ) = Need(NeedKind.NOTE, name, FIRST, SourceRef("e1.story", FIRST), state, false).open(emptySet())
        val alone = Abilities.rows.filter { it.kind == NeedKind.NOTE && !open(it.name) }.map { it.name }
        assertEquals(listOf("draft", "locked", "realtime", "seen", "ticks"), alone)
        assertTrue(alone.all { open(it, NeedState.Planned(LATER)) })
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

    /** A story whose title has the word for searching. */
    private fun search(
        note: String = "",
        bind: String = "",
    ): SmallTitle {
        val story = SmallTitle("@ Tove\n06:05 Tove: The key is gone\n$note$LOST").bind(FIRST, bind)
        val file = story.source.titleDir.resolve("title.toml")
        Files.writeString(file, Files.readString(file).replace("tools = { ", "tools = { FIND=\"search\", "))
        return story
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
        val way = "choose the way a word is told"
        val twice = row(way, "later") + row("prompt RADAR", "later") + row(way, "text")
        assertEquals(
            listOf("book/needs.toml:7: Line 1 says already how this is met. Take one of the two out"),
            rowsOnly(twice),
        )
        val near = "Did you mean \"$way\"?"
        val name = "book/needs.toml:1: The story asks for nothing of this name. $near"
        assertEquals(listOf(name), rowsOnly(row("choose the way a word is said", "later")))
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
        val way = "choose the way a word is told"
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
        assertContains(Files.readString(page), "[[need]]")
    }

    private companion object {
        const val FIRST = 1
        const val FOR_GOOD = "For good? Then met = \"text\", with why and by, in book/needs.toml"
        const val NO_TARGETS = "Its binding names nothing to touch or find: give its answers targets."
        const val LATER = 99
        const val DESK = "? The slip is still on the desk\n- [ok] Take it => Yes.\n- [x] Leave it => No."
        const val ACT = "[[choice]]\nat = \"The slip\"\npresent = \"action\"\n"
        const val SIGNED = "why = \"The list says the same\"\nby = \"writer\"\n"
        const val LOST = "? FIND · What is gone?\n- [ok] The key => Yes.\n- [x] A cup => No."
        const val FIND = "[[choice]]\nat = \"FIND\"\ntool = \"search\"\n"
        const val WHERE = """$FIND
[[choice.option]]
at = "The key"
targets = ['message(tove, 06:05, "The key")']
[[choice.option]]
at = "A cup"
targets = ['text("cup")']
"""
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
