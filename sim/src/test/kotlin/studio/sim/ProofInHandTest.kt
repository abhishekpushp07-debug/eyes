package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** A robot answers from a file only when the player can open it, and says on which road he comes without his proof. */
@Suppress("MagicNumber")
internal class ProofInHandTest {
    @get:Rule val folder = TemporaryFolder()

    private var seasons = 20

    /** So many [seasons] of two evenings. The second one is short, unless it asks. */
    private fun play(
        gate: String,
        first: String,
        second: String = "10:00 Nell: Good night.",
        binding: String = ASK,
        papers: String = PAPERS,
    ): PlaytestResult {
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
        val made = EmittedTitle(root, folder.newFolder().toPath())
        return Playtest(made.inputs.title, made.episodes, emptyList()).run(seasons, 1)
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

    private val both = "? FIND · Who has a key?\n- [ok] Lorne => Right.\n- [ok] Nell => Right.\n- [x] Nobody => No."
    private val branch = "$HELLO\n$WAY\n% IF LEFT | Left\n$LIST\n% END"

    /** Two right answers. One of them he can prove whichever way he took, the other one only on the left. */
    @Test
    fun ofTwoRightAnswersTheOneIsNamedThatEveryRoadProves() {
        val said = listOf("Look at", "I send").map { "'message(nell, \"$it\")'" }
        val nell = "[[choice.option]]\nat = \"Nell\"\ntargets = $said\n"
        val season = play(AT_LINE, "$branch\n$both", binding = ASK + nell)
        assertEquals(listOf(ended, ended), season.stops)
        assertEquals(AskedProof("s1.e1:10", 20, listOf(2), 0, null), season.proofs.first().last())
    }

    /** Whoever answers before he has looked for his proof was not asked too early. He could have waited. */
    @Test
    fun whoMayAnswerWheneverHeLikesIsOnlyCountedWhereHeHadHisProof() {
        val open = ASK.replace("\"retry\"", "\"optional\"").replace("line(keys, 1)", "message(nell, \"Look at\")")
        val ways = listOf("Which way", "And now").map { "? $it?\n- [ok] Left => Fine.\n- [ok] Right => Fine." }
        val season = play(AT_LINE, "$HELLO\n$FIND\n${ways[0]}\n$LIST\n${ways[1]}", binding = open)
        assertEquals(emptyList(), season.found)
        val found = season.proofs.first().first()
        assertTrue(found.asked in 1..19, "$found")
        assertEquals("s1.e1:4" to listOf(1), found.place to found.always)
    }

    /** Nell takes her line back while the question waits. He had read it, so nobody asked him too early. */
    @Test
    fun aProofThatCameDownWhileTheQuestionWaitedWasThere() {
        val open = ASK.replace("\"retry\"", "\"optional\"").replace("line(keys, 2)", "message(nell, \"Look at\")")
        val gone = "[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(nell, \"Look at\")'\n"
        val ways = listOf("Which way", "And now").map { "? $it?\n- [ok] Left => Fine.\n- [ok] Right => Fine." }
        val story = "$HELLO\n$FIND\n${ways[0]}\n* This message was deleted\n${ways[1]}"
        val season = play("'always'", story, binding = open + gone)
        assertEquals(
            listOf(AskedProof("s1.e1:4", 20, listOf(1), 0, null)),
            season.proofs.flatten().filter {
                it.place ==
                    "s1.e1:4"
            },
        )
    }

    @Test
    fun aRightAnswerThatAsksForNoPaperIsNoFinding() {
        val season = play(AT_LINE, "$HELLO\n$FIND\n$LIST", binding = "")
        assertEquals(emptyList(), season.found)
        assertEquals(
            20,
            season.proofs
                .first()
                .single()
                .asked,
        )
    }

    /** The road is the one of the first season that came without, however many follow it on other roads. */
    @Test
    fun theRoadThatIsToldIsTheFirstOne() {
        val ways = "? Which way?\n- [ok] Left => Fine. {LEFT}\n- [ok] Right => Fine.\n- [ok] Straight on => Fine."
        val first = "$HELLO\n$ways\n% IF LEFT | Left\n$LIST\n% END"
        val roads =
            (1..20).map {
                seasons = it
                play(AT_LINE, first, FIND).found.singleOrNull()?.road
            }
        val told = roads.filterNotNull()
        assertTrue(told.size > 1)
        assertEquals(1, told.distinct().size, "$told")
    }

    private companion object {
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
