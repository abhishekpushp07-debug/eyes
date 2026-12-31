package studio.script.compiler

import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.NeedKind
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Which block of the binding file answers a note. A release goes out by it, so a block that only looks like one is none. */
internal class NoteNeedsTest : WaitsForSample() {
    /** Whoever types what the message says is done. Whoever has bound the question to something else is told the same again. */
    @Test
    fun whatTheMessageSaysToTypeIsEnough() {
        val hints = WHERE.replace(FIND, "${FIND}hints = [\"Look up.\"]\n")
        val clock =
            WHERE
                .replace("\"search\"", "\"clock\"")
                .replace("message(tove, 06:05, \"The key\")", "time(06:05, 06:06)")
                .replace("text(\"cup\")", "time(06:07, 06:08)")
        for ((note, other, right) in listOf(
            Triple("HINT 1: Who was here?" to "hint", WHERE, hints),
            Triple("HINT 1: Who was here?" to "hint", "[[choice]]\nat = \"FIND\"\npresent = \"card\"\n", hints),
            Triple("HOW: search \"key\"" to "how.search", clock, WHERE),
            Triple("HOW: search \"key\", finds 1" to "how.search.exact", clock, WHERE),
            Triple("HOW: search \"key\" in P01" to "how.search.exact", clock, WHERE),
        )) {
            val how = Abilities.row(NeedKind.NOTE, note.second)?.how
            val says = told(null, true, search("# ${note.first}\n", other)).single()
            assertContains(says, "STOP e1.story:4: Nothing says yet how this plays")
            assertContains(says, "Write its binding: $how.", message = note.first)
            assertContains(says, "${Abilities.row(NeedKind.NOTE, note.second)?.words}. It plays as plain text")
            assertEquals(emptyList(), told(null, true, search("# ${note.first}\n", right)), note.first)
        }
    }

    /** The question has targets, and nothing in it is a film. A release would send out a list in the place of the film. */
    @Test
    fun aFilmIsAnsweredByAFilmOnly() {
        val says = told(null, true, search("# HOW: film V0101, second 9 to 11\n", WHERE)).single()
        assertContains(
            says,
            "Write its binding: tool = \"film\" and artifact = \"film(yard)\" in its [[choice]], with targets.",
        )
        // The word film alone shows nothing, so a row that calls this bound is wrong.
        val row = "[[need]]\nwhat = \"an answer inside a film\"\nmet = \"binding\"\n"
        val bare = told(row, story = search("# HOW: film V0101, second 9 to 11\n", FIND.replace("search", "film")))
        assertContains(bare.first(), "book/needs.toml:1: Nothing says how it plays at e1.story:5. Write its binding")
    }

    /** Without `artifact` the phone opens no film, and the answers stand there as a list. */
    @Test
    fun aFilmThatNamesNoFileIsNotYetBound() {
        val note = "# HOW: film V0101, second 4 to 5"
        val at = "? When has the man with the hat"
        assertEquals(emptyList(), noted("p54", at, note))
        val says = noted("p54", at, note) { it.replace(Regex("(?m)^artifact = .*\n"), "") }.single()
        assertContains(says, "Write its binding: tool = \"film\" and artifact = ")
    }

    /** Three hints are promised and one is written. */
    @Test
    fun everyHintOfTheStoryWantsItsOwnWords() {
        val notes = "# HINT 1: Who was here?\n# HINT 2: Look at the pot\n"

        fun hints(words: String) = told(null, true, search(notes, WHERE.replace(FIND, "${FIND}hints = [$words]\n")))
        assertContains(hints("\"Look up.\"").single(), "STOP e1.story:5: Nothing says yet how this plays")
        assertEquals(emptyList(), hints("\"Look up.\", \"Look down.\""))
    }

    /** A pin with a name and no picture shows words, however many files the story has promised. */
    @Test
    fun aPaperShowsAPictureOnlyWhereSomethingBringsIt() {
        val story = "@ Tove\n06:05 Tove: [photo] The pot\n# MEDIA: P0101\n+ P01 | Slip | A slip."
        val bare = "[[pin]]\nid = \"P01\"\ngrant = \"auto\"\n"
        val says = told(null, false, SmallTitle(story).bind(FIRST, bare)).single()
        assertContains(says, "e1.story:4: Nothing says yet how this plays")
        val sent = "${bare}source = 'message(tove, 06:05, \"[photo]\")'\n"
        assertEquals(emptyList(), told(null, false, SmallTitle(story).bind(FIRST, sent)))
        assertEquals(emptyList(), told(null, false, SmallTitle(story).bind(FIRST, "${bare}model = \"box\"\n")))
    }

    @Test
    fun aStretchIsBoundWhereItsStageSaysHowLong() {
        val lines = "@ Tove\n# REAL TIME: from 06:05 to 06:07\n06:05 Tove: The key is gone\n06:07 Tove: And the cup"
        val stage = "[[stage]]\nat = 'message(tove, 06:05, \"The key\")'\n"
        val how = "Write its binding: realtime = { until = \"21:15\" } in a [[stage]] at its first line."
        assertContains(told(null, true, SmallTitle(lines).bind(FIRST, "${stage}pause = 1.5")).single(), how)
        val bound = SmallTitle(lines).bind(FIRST, "${stage}realtime = { until = \"06:07\" }")
        assertEquals(emptyList(), told(null, true, bound))
        // Whoever wants it as text is sent to the line that says otherwise.
        val row = "[[need]]\nwhat = \"a stretch in real time\"\nmet = \"text\"\nwhy = \"No hurry\"\nby = \"writer\"\n"
        val again = SmallTitle(lines).bind(FIRST, "${stage}realtime = { until = \"06:07\" }")
        assertContains(told(row, story = again).single(), "e1.bind.toml:1 says already how it plays")
    }

    /** A lock asks for its code in its own chapter. A folder that opens in a later one is built by nobody yet. */
    @Test
    fun aLockMeetsTheNoteOfItsOwnChapterOnly() {
        fun locked(opens: String) = noted("p58", "? UNLOCK", "# LOCKED: F01, $opens")
        assertEquals(emptyList(), locked("opens in chapter 1"))
        assertContains(locked("opens in chapter 9").single(), "Phase 58 brings this: a folder that opens later")
        val third = listOf("F01", "F02", "F03").joinToString("\n") { "# LOCKED: $it, opens in chapter 1" }
        // The folder is written of twice and has one lock.
        val twice = listOf("F01", "F01", "F02").joinToString("\n") { "# LOCKED: $it, opens in chapter 1" }
        assertEquals(emptyList(), noted("p58", "? UNLOCK", twice))
        assertContains(noted("p58", "? UNLOCK", third).single(), "Write its binding: a [[lock]] for each of them")
        val bare = told(null, true, search("# LOCKED: F01, opens in chapter 1\n", WHERE)).single()
        assertContains(bare, "a lock that opens in this chapter. It plays as plain text. Write its binding: a [[lock]]")
    }

    /** The hand on the button is bound, and the app it needs has still to come. */
    @Test
    fun aCallThatHisHandPlacesWaitsWithItsBinding() {
        val says = noted("p64", "* 01:04 · Calling", "# HOW: place a call").single()
        assertContains(says, "Phase 64 brings this: the player places the call")
        assertContains(says, "Its binding is there and plays from then on.")
    }

    /** What a release says of [note], written above the first line of a practice title that begins with [start]. */
    private fun noted(
        name: String,
        start: String,
        note: String,
        bind: (String) -> String = { it },
    ): List<String> {
        val root = Files.createTempDirectory("noted").also { it.toFile().deleteOnExit() }
        val title = Fixtures.repoRoot().resolve("titles/_fixtures/$name")
        check(title.toFile().copyRecursively(root.toFile(), true))
        val script = root.resolve("seasons/s1/e1.story")
        val lines = script.readLines()
        val at = lines.indexOfFirst { it.startsWith(start) }
        Files.write(script, lines.take(at) + note.lines() + lines.drop(at))
        val bindings = root.resolve("seasons/s1/e1.bind.toml")
        Files.writeString(bindings, bind(Files.readString(bindings)))
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val problems = Emitter.prepare(source, CompileOptions(release = true)).compilation.problems
        return problems
            .filter {
                it.ref?.line in at.inc()..at + note.lines().size &&
                    it.code.name.startsWith("STORY_NEED_")
            }.map { it.message }
    }
}
