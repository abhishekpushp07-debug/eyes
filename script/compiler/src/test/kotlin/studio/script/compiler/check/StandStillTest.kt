package studio.script.compiler.check

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import studio.kernel.Problem
import studio.kernel.ProblemCode.STORY_ANSWER_ABSENT
import studio.kernel.ProblemCode.STORY_ANSWER_WAITS
import studio.kernel.Severity.ERROR
import studio.kernel.Severity.WARNING
import studio.script.compiler.CompileOptions
import studio.script.compiler.book.SmallTitle
import studio.script.compiler.checkSeason
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.RoundEnd
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/** The story waits for him, and what he should touch waits for the story. */
internal class StandStillTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** No writer can mean that, so his word opens nothing here. */
    @Test
    fun aStoryThatWaitsForItselfIsNeverMeant() {
        for (ask in listOf(ACTION, SHUT)) {
            for (story in listOf(LATE, LATE.meant(), SOMETIMES, SOMETIMES.meant())) {
                assertEquals(listOf(WARNING to STORY_ANSWER_WAITS), told(story, ask), ask)
                assertEquals(listOf(ERROR to STORY_ANSWER_WAITS), told(story, ask, release = true), ask)
            }
            assertEquals(emptyList(), told(EARLY, ask, release = true), ask)
        }
        // He lets it be: nobody types a word into an action, so that is no way on either.
        val once = ACTION.replace("retry", "commit")
        assertEquals(listOf(ERROR to STORY_ANSWER_WAITS), told(LATE.meant(), once, WORDS, release = true))
    }

    /** Whoever gets on without it may miss it, if the writer says so. */
    @Test
    fun whereHeGetsOnTheWriterMayMeanIt() {
        val once = ACTION.replace("retry", "commit")
        val ways =
            listOf(
                once to LAMP,
                "$once\ndeadline = 8" to "$WORDS\nonTimeout = true",
                SEARCH to LAMP,
                "$SEARCH\nmissLimit = 2" to LAMP,
            )
        for ((ask, second) in ways) {
            assertEquals(listOf(WARNING to STORY_ANSWER_ABSENT), told(LATE, ask, second), ask)
            assertEquals(listOf(ERROR to STORY_ANSWER_ABSENT), told(LATE, ask, second, release = true), ask)
            assertEquals(emptyList(), told(LATE.meant(), ask, second, release = true), ask)
        }
    }

    /** What he put aside he can still do while the story waits, and then he has it. */
    @Test
    fun whatStillLiesOpenIsNotLost() {
        val note = "targets = ['line(note, 2)']"
        val bind = "$OFFER\n$SHUT"
        assertEquals(listOf(ERROR to STORY_ANSWER_ABSENT), told(OFFERED, bind, first = note, release = true))
        assertEquals(emptyList(), told(OFFERED.meant(), bind, first = note, release = true))
        // A question that stands open itself hears what comes later.
        assertEquals(emptyList(), told(LATE, ACTION.replace("retry", "optional"), release = true))
    }

    /** In the list of chats somebody has a row from his first line on, on every road that leads here. */
    @Test
    fun aChatThatHasNotBegunIsNothingToTouch() {
        val kit = "targets = ['thread(sms-kit)']"
        val line = "@ SMS · Kit\n10:01 Kit: Not yet.\n@ Nell\n"
        val some = SOMETIMES.replace(COMES, line)
        for (story in listOf(LATE.replace(COMES, line), some)) {
            assertEquals(listOf(ERROR to STORY_ANSWER_WAITS), told(story, ACTION, first = kit, release = true))
        }
        for ((begins, first) in listOf(
            false to "* 10:02 · Reminder · \"The tablet\"",
            true to "* Missed voice call · Kit · 10:02",
        )) {
            val row = "@ SMS · Kit\n$first\n@ Nell\n"
            val waits = if (begins) emptyList() else listOf(ERROR to STORY_ANSWER_WAITS)
            assertEquals(waits, told(EARLY.replace(COMES, row), ACTION, first = kit, release = true), first)
        }
        val early = EARLY.replace(COMES, line)
        assertEquals(emptyList(), told(early, ACTION, first = kit, release = true))
    }

    /** Whoever wrote to him in the first season stands in his list from the first evening of the second, and not the other way round. */
    @Test
    fun aChatOfTheSeasonBeforeIsThere() {
        val row = "@ SMS · Kit\n10:01 Kit: Not yet.\n@ Nell\n"
        val waits = listOf(ERROR to STORY_ANSWER_WAITS)
        val asked = LATE.replace(COMES, row)
        val ways =
            listOf(
                Triple(HEAD + HELLO + row + END, asked, emptyList()),
                Triple(HEAD + HELLO + END, asked, waits),
                Triple(asked, HEAD + HELLO + row + END, waits),
            )
        for ((first, second, told) in ways) {
            val source = seasons(first, second)
            val all = Emitter.emit(source, temp.newFolder().toPath(), CompileOptions(release = true)).problemsOrEmpty()
            assertEquals(emptyList(), all.filter { it.code.name.startsWith("BIND") })
            assertEquals(told, all.about().map { it.severity to it.code }, first)
            // Whoever checks the second season alone does not see the first, so nobody is accused of it.
            assertEquals(emptyList(), checkSeason(source, source.manifest.seasons.last()).problems.about())
        }
    }

    /** One evening in each of two seasons. Where he is asked, the right answer is Kit's chat. */
    private fun seasons(vararg evenings: String): TitleSource {
        val folder = temp.newFolder().toPath()
        SmallTitle(folder, listOf(evenings.first()))
        val evening = "{id=\"n1\", number=1, file=\"e1.story\"}"
        val more = "[[seasons]]\nid = \"s2\"\nname = \"Later\"\nepisodes = [$evening]"
        val manifest = folder.resolve("title.toml")
        Files.writeString(manifest, Files.readString(manifest).replace("[vocab]", "$more\n\n[vocab]"))
        evenings.forEachIndexed { index, story ->
            val season = Files.createDirectories(folder.resolve("seasons/s${index.inc()}"))
            Files.writeString(season.resolve("e1.story"), story + "\n")
            val bound = "[[choice.option]]\nat = \"The gate\"\ntargets = ['thread(sms-kit)']\n"
            val other = "[[choice.option]]\nat = \"The lamp\"\n$LAMP"
            if (FIND in story) Files.writeString(season.resolve("e1.bind.toml"), "$ACTION\n$bound$other")
        }
        return checkNotNull(ManifestReader.read(folder).getOrNull())
    }

    /** A chapter that was out before the rule goes free with what was found in it then, and never with this. */
    @Test
    fun noListOfOldFindingsOpensIt() {
        for ((ask, severity) in listOf(ACTION to ERROR, SEARCH to WARNING)) {
            val source = title(LATE, ask, LAMP, GATE).source
            val season = checkSeason(source, source.manifest.seasons.single())
            val found = season.problems.about().single()
            val ref = checkNotNull(found.ref)
            val sum = Hash.sha256(Files.readAllBytes(source.titleDir.resolve(ref.file))).hex
            val known = KnownFindings(source, setOf("$sum\t${found.code}\t${ref.line}"))
            val judged = RoundEnd(source, CompileOptions(release = true)).judged(season, known).about().single()
            assertEquals(severity to found.code, judged.severity to judged.code, ask)
        }
    }

    @Suppress("LongParameterList") // The last three have a default.
    private fun told(
        story: String,
        ask: String,
        second: String = LAMP,
        first: String = GATE,
        release: Boolean = false,
    ) = Emitter
        .emit(title(story, ask, second, first).source, temp.newFolder().toPath(), CompileOptions(release = release))
        .problemsOrEmpty()
        .also { all -> assertEquals(emptyList(), all.filter { it.code.name.startsWith("BIND") }) }
        .about()
        .map { it.severity to it.code }

    private fun List<Problem>.about() = filter { it.code == STORY_ANSWER_ABSENT || it.code == STORY_ANSWER_WAITS }

    private fun title(
        story: String,
        ask: String,
        second: String,
        first: String,
    ): SmallTitle {
        val options = listOf("The gate" to first, "The lamp" to second)
        val bound = options.joinToString("") { (at, targets) -> "\n[[choice.option]]\nat = \"$at\"\n$targets" }
        val files = NOTE.takeIf { "P01" in story }
        return SmallTitle(temp.newFolder().toPath(), listOf(story), listOf(ask + bound), files)
    }

    private fun String.meant() = replace("? FIND", "# MEANT: he shall miss it\n? FIND")

    private companion object {
        const val AT = "[[choice]]\nat = \"FIND\"\nresolve = \"retry\""
        const val ACTION = "$AT\npresent = \"action\""
        const val SEARCH = "$AT\npresent = \"tool\"\ntool = \"search\""

        /** The writer keeps the list of answers shut. */
        const val SHUT = "$SEARCH\noptionPolicy = \"never\""
        const val GATE = "targets = ['message(nell, \"The gate is shut\")']"
        const val LAMP = "targets = ['message(nell, \"Is the lamp on\")']"
        const val WORDS = "targets = ['text(\"The lamp\")']"
        const val HEAD = "= EP 1 | Night | 3 Mar 2031 | The desk is closed and the lamp is on.\n@ Nell\n"
        const val HELLO = "10:00 Nell: Is the lamp on tonight?\n"
        const val COMES = "10:05 Nell: The gate is shut.\n"
        const val FIND = "? FIND · Which word counts?\n- [ok] The gate => Right.\n- [x] The lamp => No.\n"
        const val END = "! Done"
        const val EARLY = HEAD + HELLO + COMES + FIND + END
        const val LATE = HEAD + HELLO + FIND + COMES + END

        /** On one of two roads it never comes. */
        const val SOMETIMES =
            HEAD + HELLO + "? Is it on?\n- [ok] Yes => Good. {A}\n- [ok] No => Light it.\n% IF A | on\n" + COMES +
                "% END\n" + FIND + END
        const val OFFERED =
            HEAD + HELLO + "? Look at the slip?\n- [ok] Look. => There it is.\n- [x] Leave it. => It will keep.\n" +
                "+ P01 | Slip | A slip.\n" + FIND + END
        const val NOTE =
            "[[folder]]\nid = \"shed\"\nname = \"Shed\"\n[[file]]\nid = \"note\"\nfolder = \"shed\"\n" +
                "name = \"note\"\nkind = \"document\"\ndate = \"3 Mar 2031\"\ndoc = \"note\"\nvisibleFrom = \"P01\"\n"
        const val OFFER =
            "[[choice]]\nat = \"Look at the slip?\"\npresent = \"action\"\nresolve = \"optional\"\n" +
                "[[choice.option]]\nat = \"Look.\"\ntargets = ['thread(nell)']\n" +
                "[[choice.option]]\nat = \"Leave it.\"\ntargets = ['text(\"Leave it.\")']\n" +
                "[[doc]]\nid = \"note\"\ntemplate = \"typed\"\npages = [\"One key: Kit.\\nTwo keys: Nell.\"]\n" +
                "[[pin]]\nid = \"P01\"\ngrant = \"manual\"\nsource = 'message(nell, 10:00, \"Is the lamp on\")'\n"
    }
}
