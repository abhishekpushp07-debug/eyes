package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.FilmText
import studio.script.compiler.FilmTitle
import studio.script.compiler.FormRoom
import studio.script.compiler.ManyRoads.all
import studio.script.compiler.ManyRoads.asks
import studio.script.compiler.ManyRoads.onAll
import studio.script.compiler.Room
import studio.script.compiler.SmallTitle
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.story.write
import studio.script.compiler.book.AskedEvening
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readLines
import kotlin.io.path.writeLines
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import studio.script.compiler.book.SmallTitle as LineTitle

/**
 * Seasons with more roads than the studio follows, one for each rule that counts them. A draft says it, a release waits,
 * and `# MEANT: why` right above the line that is named lets the release go, in a chapter and in a table.
 */
@Suppress("MagicNumber")
internal class NotCheckedTest {
    @Test
    fun aReaderWhomNobodyCouldNoticeForSure() {
        val sign = onAll("09:01 ME: Are you there?\n09:01 Tove: Yes.")
        val ask =
            "09:02 Tove: Where is the key?\n? Tell her.\n- [ok] Here => {HERE}\n- [ok] As a text => {TEXT}\n" +
                "% IF HERE | Here\n09:09 ME: In the blue boot.\n% END\n" +
                "% IF TEXT | There\n@ SMS · Tove\n09:09 ME: In the blue boot.\n% END"
        val ways =
            "[[choice]]\nat = 'Tell her.'\npresent = 'tool'\ntool = 'channel'\n" +
                "[[choice.option]]\nat = 'Here'\ntargets = ['thread(tove)']\n" +
                "[[choice.option]]\nat = 'As a text'\ntargets = ['thread(sms-tove)']\n"
        val title = SmallTitle("@ Tove\n${asks("Tove")}\n$sign\n$ask").bind(1, ways)
        val lamp = "[[watch]]\nid = 'lamp'\nreader = 'rask'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']"
        title.source.held("that 'rask' reads 'tove' through 'lamp'?", "watch" to lamp)
    }

    @Test
    fun somebodyActsOnAFact() {
        val told = onAll("09:10 ME: Nine sharp, by the pump.")
        val title = SmallTitle("@ Rask\n${asks("Rask")}\n$told\n09:20 Rask: The pump squeaks.")
        val fact =
            "[[fact]]\nid = 'meet'\nis = 'When they meet'\n" +
                "told = ['e1 message(rask, 9:10, \"Nine sharp\")']\nacts = ['e1 message(rask, \"The pump\")']"
        title.source.held("Has 'rask' always learned 'meet' by then?", "ledger" to fact)
    }

    @Test
    fun somebodyQuotesWhatWasWrittenElsewhere() {
        val said = onAll("09:10 Tove: Purple snow falls on the harbour.")
        val quote = "@ Rask\n12:00 Rask: \"purple snow falls on the harbour\", she says."
        val ask = "always reached 'rask' by then?"
        SmallTitle("@ Tove\n${asks("Tove")}\n$said\n$quote").source.held(ask)
        val row = "[[quote]]\nat = 'e1 message(rask, \"I heard\")'\nof = 'e1 message(tove, \"Purple\")'"
        val plain = "@ Rask\n12:00 Rask: I heard about the snow."
        SmallTitle("@ Tove\n${asks("Tove")}\n$said\n$plain").source.held(ask, "watch" to row)
    }

    @Test
    fun aFilmThatIsAskedFor() {
        val film = "17:14 Brae: [video, 0.01] The yard.\n"
        val story = FilmText.STORY.replace(film, "${asks("Brae", "17:12")}\n${onAll(film.trim())}\n")
        FilmTitle(story, FilmText.bind()).source.held("Has 'yard' always come by then?")
    }

    @Test
    fun wordsThatCameBack() {
        val mine = "18:20 ME: Half past six tomorrow, at the weighbridge. Before the lorries wake up."
        val bea = "$mine\n18:21 Bea: Do"
        val title =
            WrittenTitle("p61").change(
                E1,
                "@ Talk\n? Who comes first?" to "${asks("Joss", "18:13")}\n@ Talk\n? Who comes first?",
            )
        title.change(
            E1,
            "% IF BEA_FIRST | Two hours for one morning\n@ Bea\n$bea" to
                "% IF BEA_FIRST+${all()} | Two hours\n@ Bea\n$mine\n% END\n" +
                "% IF BEA_FIRST | Two hours for one morning\n@ Bea\n18:21 Bea: Do",
        )
        title.source.held("in two ways by then")
    }

    @Test
    fun aLineThatLies() {
        val awake = "04:20 Harm: I can't sleep. I am at the back door"
        val title =
            WrittenTitle("p61").change(
                E3,
                "* 23:15 · You are at home" to "${asks("Joss", "21:10", "@ Joss\n")}\n* 23:15 · You are at home",
            )
        title.change(
            E3,
            "% IF UNHEARD | Nobody took you at your word\n@ Harm\n$awake" to
                "% IF UNHEARD+${all()} | Nobody\n@ Harm\n$awake",
        )
        title.source.held("Has the player always seen by then that this line lies?")
    }

    @Test
    fun theCaseTheSealAndItsEnvelope() {
        val asks = asks("Olm", "08:46", "@ Olm\n") + "\n? Reply"
        val sheet =
            "@ Files\n* Olm sent a document · the sign-in sheet of Friday\n" +
                "+ P02 | Sign-in sheet | Friday. Tarn out at 18.05. Wick out at 18.40."
        val case = WrittenTitle().change(E1, "? Reply" to asks, sheet to onAll(sheet))
        case.source.held("Does he always have the papers for each right answer by then?")
        val opens = "08:41 Olm: Here is what you wrote on Tuesday."
        val seal = WrittenTitle().change(E1, "? Reply" to asks).change("seasons/s1/e4.story", opens to onAll(opens))
        seal.source.held("Does it open once on every road, and never before it is asked?")
        val good = "08:44 Olm: Good. We will look at it when it is over."
        val early = "% IF SAID_T | He knows\n08:45 Olm: Tarn, then.\n% END"
        val leak = WrittenTitle().change(E1, "? Reply" to asks).change("seasons/s1/e4.story", opens to onAll(opens))
        leak.change("seasons/s1/e2.story", good to "$good\n$early")
        leak.source.held("Does nothing speak of SAID_T before it opens?")
    }

    @Test
    fun theLastScenes() {
        val asks = "${asks("Brae", "17:13", "@ Brae\n")}\n17:14 Brae: You have read it"
        val alone = "@ Brae\n23:45 Brae: You said yes to everything."
        val scene = WrittenTitle("p73").change(E1, "@ Brae\n17:14 Brae: You have read it" to asks)
        scene.change("seasons/s1/e4.story", "! 23:59" to "${onAll(alone)}\n! 23:59")
        scene.source.held("Does each ending show a scene of its own")
        val letter = "@ Files\n* Brae sent a document · the letter from the office"
        val found =
            WrittenTitle("p73").change(
                E1,
                "$letter\n" to "${asks("Brae", "17:12", "@ Brae\n")}\n${onAll(letter)}\n",
            )
        found.source.held("Has he always found this before the last scene?")
    }

    @Test
    fun aPaperOnTheTable() {
        val always = "image = \"note-a\"\nvisibleFrom = "
        val title = WrittenTitle("p59").change("files.toml", "$always\"always\"" to "$always\"P09\"")
        val pin = onAll("+ P09 | The first note | It lay on the counter.")
        title.change(E1, "? HAND" to "${asks("Wren", "22:41")}\n$pin\n? HAND")
        title.source.held("Does he always have the papers of this question by then?")
    }

    @Test
    fun anAnswerOnTheTimeline() {
        val script =
            "= EP 1 | A quiet evening | ${AskedEvening.DAY} | " +
                "A library closes while nobody counts the returns at all.\n" +
                "* 20:00 · You are at West Library · the lamps go out\n@ Nell\n${asks("Nell", "20:05")}\n" +
                "${AskedEvening.LEAVES}\n${onAll("21:20 Nell: Wait for me.")}\n${AskedEvening.NIGHT}\n" +
                "? When did nobody see her?\n- [ok] Nineteen minutes => Good.\n- [x] Ten minutes => No.\n" +
                "! 23:20 · Catalogue · Nothing is due."
        val bind =
            "[[choice]]\nat = \"When did nobody\"\npresent = \"tool\"\ntool = \"timeline\"\n" +
                "[[choice.option]]\nat = \"Nineteen minutes\"\ntargets = ['${AskedEvening.span("21:10", "21:29")}']\n"
        val folder = Files.createTempDirectory("timeline")
        LineTitle(folder, listOf(script), listOf(bind), book = AskedEvening.DESK)
        folder.source().held("Does every answer always stand on his timeline by then?")
    }

    @Test
    fun aStatementThatIsReadOut() {
        val desk =
            FormRoom.STORY.replace(
                "two chairs\n@ Nell\n10:02 Nell: I closed at noon.",
                "two chairs\n@ Nell\n${asks("Nell", "10:01")}",
            )
        val form =
            FormRoom.answers("clauses(needs(knew))", "clauses()").replace("\"retry\"", "\"commit\"") + FormRoom.FORM
        val read =
            "= EP 2 | Two | 1 Mar 2028 | Somebody reads out what he wrote on the first day.\n" +
                "* 09:58 · You are at Room One · Kit\n" +
                "${onAll("* Kit: \"Page one.\"")}\n! 10:09 · Chats · One new message."
        val quote = "[quotes.page-one]\nat = 'event(\"Kit: \"Page one\")'\npaper = \"first\"\nsays = \"knew\"\n"
        for (ask in listOf("Does his paper always say \"knew\"", "always know this paper by then?")) {
            val folder = Files.createTempDirectory("statement")
            Room.of(folder, desk, form, read to quote)
            folder.source().held(ask)
        }
    }

    @Test
    fun aLockThatCanStayShut() {
        val asked =
            ShutLockTest.stuck.script
                .substringAfter("[photo]\n")
                .substringBefore("? FIND")
        val title = ShutLockTest.stuck.script(asked, "${asks("Nell", "10:01")}\n${onAll(asked.trim())}\n")
        val folder = Files.createTempDirectory("lock")
        folder.write(listOf(title.script), title.files + ("seasons/s1/e1.bind.toml" to title.bind))
        folder.source().held("Is one way to its answer always open by then ([[lock]] garage)?")
    }

    /** What a draft says of [ask], what a release makes of it, and what is left when the writer has answered. */
    private fun TitleSource.held(
        ask: String,
        vararg books: Pair<String, String>,
    ) {
        val folder = titleDir.resolve("book").createDirectories()
        for ((name, text) in books) folder.resolve("$name.toml").writeText(text)
        val told = titleDir.found(release = false).filter { ask in it.message }
        assertTrue(
            told.isNotEmpty(),
            "Nobody says: $ask\n" + titleDir.problems(false).joinToString("\n") { "${it.ref} ${it.message}" },
        )
        assertEquals(setOf(Severity.WARNING), told.map { it.severity }.toSet())
        assertEquals(
            told.map { it.copy(severity = Severity.ERROR) },
            titleDir.found(release = true).filter {
                ask in
                    it.message
            },
        )
        told.mapNotNull { it.ref }.distinct().sortedByDescending { it.line }.forEach { ref ->
            val file = listOf(ref.file, "seasons/s1/${ref.file}").map(titleDir::resolve).first(Files::exists)
            val lines = file.readLines()
            file.writeLines(lines.take(ref.line - 1) + "# MEANT: I walked every road" + lines.drop(ref.line - 1))
        }
        assertEquals(emptyList(), titleDir.found(release = true).filter { ask in it.message })
    }

    private fun Path.found(release: Boolean) = problems(release).filter { it.code == ProblemCode.STORY_NOT_CHECKED }

    private fun Path.problems(release: Boolean): List<Problem> {
        val prepared = Emitter.prepare(source(), CompileOptions(release = release))
        return prepared.compilation.problems
    }

    private fun Path.source() =
        ManifestReader.read(this).let { assertNotNull(it.getOrNull(), "${it.problemsOrEmpty()}") }

    private companion object {
        const val E1 = "seasons/s1/e1.story"
        const val E3 = "seasons/s1/e3.story"
    }
}
