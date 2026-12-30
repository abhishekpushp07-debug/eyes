package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A robot answers from a file only when the player can open it, and says on which road he comes without his proof. */
@Suppress("MagicNumber")
internal class ProofInHandTest {
    @get:Rule val folder = TemporaryFolder()

    /** Twenty seasons of two evenings. The second one is short, unless it asks. */
    private fun play(
        gate: String,
        first: String,
        second: String = "10:00 Nell: Good night.",
        binding: String = ASK,
        papers: String = PAPERS,
    ): PlaytestResult {
        val made = title(gate, first, second, binding, papers).let { EmittedTitle(it, folder.newFolder().toPath()) }
        return Playtest(made.inputs.title, made.episodes, emptyList()).run(20, 1)
    }

    private fun title(
        gate: String,
        first: String,
        second: String,
        binding: String,
        papers: String,
    ): Path {
        val root = folder.newFolder().toPath().resolve("lamp")
        val season = root.resolve("seasons/s1").createDirectories()
        root.resolve("title.toml").writeText(TITLE)
        root.resolve("cast.toml").writeText(CAST)
        root.resolve("files.toml").writeText(FILES.replace("GATE", gate))
        val (here, later) = if ("FIND" in second) "" to binding else binding to ""
        season.resolve("e1.story").writeText("= EP 1 | One | 3 Mar 2031 | One\n$first\n! End\n")
        season.resolve("e2.story").writeText("= EP 2 | Two | 4 Mar 2031 | Two\n@ Nell\n$second\n! End\n")
        season.resolve("e1.bind.toml").writeText(papers + here)
        season.resolve("e2.bind.toml").writeText(later)
        return root
    }

    private val PlaytestResult.stops get() = report.stops
    private val PlaytestResult.found get() = proofs.flatten().filter { it.without > 0 }
    private val ended = mapOf(Stop.ENDED to 20)
    private val still = mapOf(Stop.SOFT_LOCK to 20)

    @Test
    fun aFileThatOpensOneLineBelowTheQuestionIsNoHelp() {
        val late = play(AT_LINE, "$HELLO\n$FIND\n$LIST")
        assertEquals(listOf(still, emptyMap()), late.stops)
        val told = late.found.single()
        assertEquals("s1.e1:4 comes before its proof in 20 of 20 seasons, first on the only way there", told.sentence())
        assertEquals(emptyList(), told.always)
        val good = play(AT_LINE, "$HELLO\n$LIST\n$FIND")
        assertEquals(listOf(ended, ended), good.stops)
        assertEquals(listOf(AskedProof("s1.e1:5", 20, listOf(1), 0, null)), good.proofs.flatten())
    }

    @Test
    fun whoTookTheOtherWayTheEveningBeforeStandsStillAndHisRoadIsTold() {
        val branch = "$HELLO\n$WAY\n% IF LEFT | Left\n$LIST\n% END"
        val season = play(AT_LINE, branch, FIND)
        assertEquals(ended, season.stops.first())
        assertEquals(setOf(Stop.ENDED, Stop.SOFT_LOCK), season.stops.last().keys)
        val told = season.found.single()
        assertEquals(season.stops.last()[Stop.SOFT_LOCK], told.without)
        assertEquals("s1.e2:3" to listOf("s1.e1:4, answer 2"), told.place to told.road)
        assertEquals(listOf(ended, ended), play(AT_LINE, "$HELLO\n$LIST", FIND).stops)
    }

    @Test
    fun aFileThatComesWithAPinNeedsThePin() {
        val pin = "+ P01 | The list | Who has a key."
        assertEquals(ended, play("'P01'", "$HELLO\n$pin\n$FIND").stops.first())
        assertEquals(ended, play("'P01'", "$HELLO\n$pin", FIND).stops.last())
        assertEquals(still, play("'P01'", "$HELLO\n$FIND\n$pin").stops.first())
    }

    /** A paper that he left lying was within his reach. He stands still all the same, and that is told as what it is. */
    @Test
    fun aPaperThatHeLeftLyingWasNoSecret() {
        val pin = "+ P01 | The list | Who has a key."
        val taken = "[[pin]]\nid = \"P01\"\nsource = 'message(nell, \"Look at\")'\ngrant = \"manual\"\n"
        val season = play("'P01'", "$HELLO\n$pin\n$WAY", FIND, papers = PAPERS + taken)
        assertEquals(setOf(Stop.ENDED, Stop.SOFT_LOCK), season.stops.last().keys)
        assertEquals(emptyList(), season.found)
    }

    @Test
    fun aLockThatStayedShutHidesWhatLiesBehindIt() {
        val lock = "? UNLOCK · What opens it?\n- [ok] The day => It opens. {OPEN}\n- [x] Leave it => Not now."
        val inside = play("'always'", "$MOVED\n$lock\n% IF OPEN | Open\n$FIND\n% END", binding = ASK + LOCK)
        assertEquals(ended, inside.stops.first())
        // Nobody would get on from there, so no such chapter is made (writer-3).
        val refused = assertFailsWith<AssertionError> { play("'always'", "$MOVED\n$lock\n$FIND", binding = ASK + LOCK) }
        assertTrue("shed can have stayed shut here" in refused.message.orEmpty(), refused.message)
        // A clock ends the question for him, and still the robot knows that the paper lay behind the lock.
        val timed = ASK.replace("\"retry\"", "\"commit\"\ndeadline = 60") + "onTimeout = true\n"
        val behind = play("'always'", "$MOVED\n$lock\n$FIND", binding = timed + LOCK)
        assertEquals(ended, behind.stops.first())
        assertEquals(listOf("s1.e1:4, answer 2"), behind.found.single().road)
    }

    /** He may pass with a wrong answer, and still nobody told him the right one. */
    @Test
    fun aQuestionThatTakesAnyAnswerIsFoundToo() {
        val season = play(AT_LINE, "$HELLO\n$FIND\n$LIST", binding = ASK.replace("retry", "commit"))
        assertEquals(20, season.found.single().without)
    }

    /** The phone forgets a deleted picture at midnight, and nobody can point at what his phone has forgotten. */
    @Test
    fun aPictureWhoseDaysEndAtMidnightIsNotInHandAfterIt() {
        fun asked(minute: String): PlaytestResult {
            val late = "@ Nell\n23:50 Nell: Look at my gate.\n$minute Nell: Now tell me.\n$FIND"
            return play("'always'", late, binding = MADE + photo("deleted = \"1 Feb 2031, 10.00\"\n"))
        }
        assertEquals(ended, asked("23:55").stops.first(), "its last day")
        val gone = asked("00:10")
        assertEquals(still, gone.stops.first())
        assertEquals(20, gone.found.single().without)
    }

    /** Tonight's gallery holds what tonight's rows bring, and an old conversation keeps only the words of a picture. */
    @Test
    fun aPictureOfTheEveningBeforeIsNotInHandTonight() {
        for ((first, row) in listOf(HELLO to photo(), "$HELLO [photo]" to SENT)) {
            val once = play("'always'", first, FIND, binding = MADE, papers = PAPERS + row)
            assertEquals(listOf(ended, still), once.stops, row)
            assertEquals("s1.e2:3", once.found.single().place)
            val again = play("'always'", first, FIND, binding = MADE + photo(), papers = PAPERS + row)
            assertEquals(listOf(ended, ended), again.stops, row)
        }
    }

    /**
     * The evening comes to its question at five to midnight, and the picture has this one day left. No minute of the story
     * passes while a question waits, so he may read as long as he likes and be wrong as often as he likes.
     */
    @Test
    fun whatHeIsAskedAboutStaysWhileHeReads() {
        val night = "@ Nell\n23:55 Nell: Look at my gate.\n$FIND\n@ Nell\n00:05 Nell: Good."
        val dying = MADE + photo("deleted = \"1 Feb 2031, 10.00\"\n")
        val made = EmittedTitle(title("'always'", night, HELLO, dying, PAPERS), folder.newFolder().toPath())
        made.inputs.atItsQuestion(FIRST) {
            repeat(TRIES) {
                read(NIGHT_AND_DAY)
                answer(NOBODY)
                assertTrue(asks && shows("gate"), "after $it tries")
            }
            answer(LORNE)
            assertFalse(asks, "and then he finds it")
            assertFalse(shows("gate"), "after midnight it is gone")
        }
    }

    /** The writer's check, the robot and the phone in his hand say the same of one picture, whether it is there or not. */
    @Test
    fun writerRobotAndPhoneAgreeOnEveryPicture() {
        val night = "@ Nell\n23:50 Nell: Look at my gate.\n%s Nell: Now tell me.\n$FIND"
        val dying = MADE + photo("deleted = \"1 Feb 2031, 10.00\"\n")
        val late = MADE + photo("at = 'message(nell, \"I send you\")'\n")
        val there =
            listOf(
                shown("$HELLO\n$FIND", binding = MADE + photo()),
                shown("$HELLO\n$LIST\n$FIND", binding = late),
                shown("$HELLO [photo]\n$FIND", binding = MADE + SENT),
                shown(night.format("23:55"), binding = dying),
                shown(HELLO, FIND, MADE + photo(), PAPERS + photo()),
            )
        val away =
            listOf(
                shown("$HELLO\n$FIND\n$LIST", binding = late),
                shown(night.format("00:10"), binding = dying),
                shown(HELLO, FIND, MADE, PAPERS + photo()),
                shown("$HELLO [photo]", FIND, MADE, PAPERS + SENT),
            )
        assertEquals(List(there.size) { Triple(true, true, true) }, there, "writer, robot, phone")
        assertEquals(List(away.size) { Triple(false, false, false) }, away, "writer, robot, phone")
    }

    /** Whether the check lets the question pass, whether the robot can answer it, and whether the picture lies on the phone. */
    private fun shown(
        first: String,
        second: String = "10:00 Nell: Good night.",
        binding: String,
        papers: String = PAPERS,
    ): Triple<Boolean, Boolean, Boolean> {
        val root = title("'always'", first, second, binding, papers)
        val source = checkNotNull(ManifestReader.read(root).getOrNull())
        val told = checkSeason(source, source.manifest.seasons.single()).problems
        val made = EmittedTitle(root, folder.newFolder().toPath())
        val robot = Playtest(made.inputs.title, made.episodes, emptyList()).run(20, 1).stops
        val evening = if ("FIND" in second) 1 else 0
        return Triple(
            told.none { it.code == ProblemCode.STORY_ANSWER_ABSENT },
            robot[evening] == ended,
            made.inputs.atItsQuestion(evening) { shows("gate") },
        )
    }

    private companion object {
        const val FIRST = 0
        const val LORNE = 0
        const val NOBODY = 1
        const val TRIES = 3
        const val NIGHT_AND_DAY = 24 * 60
        const val SENT = "[[art]]\nat = 'message(nell, \"Look at\")'\nassets = [\"gate\"]\nalt = \"A gate.\"\n"
        const val MOVED = "@ Nell\n10:00 Nell: She moved in on the fourteenth of July."
        const val HELLO = "@ Nell\n10:00 Nell: Look at the list."
        const val LIST = "10:03 Nell: I send you the list."
        const val WAY = "? Which way?\n- [ok] Left => Fine. {LEFT}\n- [ok] Right => Fine."
        const val FIND = "? FIND · Who has a key?\n- [ok] Lorne => Right.\n- [x] Nobody => No."
        const val AT_LINE = "{ episode = 1, anchor = 'message(nell, \"I send you\")' }"
        const val ASK = """
[[choice]]
at = "FIND · Who has a key?"
resolve = "retry"
[[choice.option]]
at = "Lorne"
targets = ['line(keys, 2)']
[[choice.option]]
at = "Nobody"
targets = ['line(keys, 1)']
"""
        val MADE = ASK.replace("line(keys, 2)", "detail(gate, made)")

        fun photo(more: String = "") =
            "[[photo]]\nasset = \"gate\"\n${more}made = \"30 Jan 2031, 08.02\"\ndevice = \"Rear camera\"\n"

        const val LOCK = """
[[lock]]
id = "shed"
pad = { kind = "digits", length = 4, marks = [0, 1, 4, 7] }
minutes = 1
before = { folder = "shed" }
at = "UNLOCK"
clues = ['message(nell, "She moved")']
[[choice]]
at = "UNLOCK"
deadline = 60
[[choice.option]]
at = "The day"
targets = ['text("1407")']
[[choice.option]]
at = "Leave it"
onTimeout = true
"""
        const val PAPERS = """
[[doc]]
id = "keys"
template = "typed"
pages = ["One key: Kit.\nSecond key: Lorne."]
"""
        const val TITLE = """
id = "lamp"
name = "Lamp"
version = 1
engineApi = 1
apps = [{ id = "chat", kind = "chat", label = "Chats" }, { id = "files", kind = "files", label = "Files" }, { id = "evidence", kind = "evidence", label = "Evidence" }]
[[seasons]]
id = "s1"
name = "One"
episodes = [{ id = "e1", number = 1, file = "e1.story" }, { id = "e2", number = 2, file = "e2.story" }]
[vocab]
tools = { FIND = "search", UNLOCK = "unlock" }
"""
        const val CAST = """
contacts = [{ id = "me", name = "ME", kind = "ME" }, { id = "nell", name = "Nell" }]
threads = [{ id = "nell", written = "Nell", title = "Nell", kind = "CHAT", host = "chat", members = ["me", "nell"] }]
"""
        const val FILES = """
[[folder]]
id = "shed"
name = "Shed"
[[file]]
id = "keys"
folder = "shed"
name = "Who has a key"
kind = "document"
date = "3 Mar 2031"
doc = "keys"
visibleFrom = GATE
"""
    }
}
