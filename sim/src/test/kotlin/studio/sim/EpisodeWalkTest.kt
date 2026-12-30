package studio.sim

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Test
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a hand does while it reads along, each thing in a story of a few lines. */
@Suppress("MagicNumber") // Milliseconds.
internal class EpisodeWalkTest {
    /** The phone lies there locked and a message comes. One tap opens the phone and the message. */
    @Test
    fun aMessageOnALockedPhoneOpensIt() {
        assertEquals(listOf(listOf("unlocking"), emptyList()), walk("@ Brae", LISTEN, QUESTION).hands())
    }

    @Test
    fun aPhoneThatLocksItselfIsOpenedAgain() {
        val door = arrayOf("? The door", "- [ok] Open it. => It opens.", "- [x] Leave it. => It stays.")
        val ways = walk(BUS, "! 17:15 · Radio · The news.", *door)
        assertEquals(listOf(listOf("unlocking"), emptyList()), ways.hands())
        assertEquals(
            "before the first line",
            ways
                ?.first
                ?.waits
                ?.first()
                ?.what,
        )
        assertEquals(
            "after his answer",
            ways
                ?.rest
                ?.waits
                ?.first()
                ?.what,
        )
    }

    @Test
    fun aBurstFromAnAppIsOnlyHeard() {
        val ways = walk(BUS, "@ Brae", LISTEN, "$BANNERS Loans, Radio", "17:14 Brae: Did you hear?", QUESTION)
        assertEquals(listOf(listOf("opening a message"), emptyList()), ways.hands())
    }

    /** Somebody else writes while he is asked something. He answers, and then he looks who it was. */
    @Test
    fun whatIsAskedWhereHeIsGoesBeforeWhatBuzzes() {
        val ways = walk(BUS, "@ Brae", LISTEN, "$BANNERS Fenn: Where are you?", QUESTION)
        assertEquals(listOf(listOf("opening a message"), listOf("opening a message")), ways.hands())
    }

    /** Of two that buzz at once he opens the one on top, looks who the other was and comes back for what follows. */
    @Test
    fun theNewestMessageIsOpenedFirst() {
        val ways = walk(BUS, "@ Brae", "$BANNERS Fenn: Where are you? | Brae: Listen.", LISTEN, QUESTION)
        assertEquals(listOf(List(3) { "opening a message" }, emptyList()), ways.hands())
    }

    /** A hand takes a second. Whatever passes after it belongs to the line that stands there, or no writer would see it. */
    @Test
    fun aHandCostsItsSecondAndNoMore() {
        val ways = walk(BUS, "@ Brae", "$BANNERS Fenn: Where are you?", LISTEN, QUESTION)
        val way = assertNotNull(ways).asked.single()
        assertEquals(List(2) { 1_000L }, way.waits.filter { "opening" in it.what }.map { it.ms })
        assertTrue(way.waits.single { it.what == "banners" }.ms > 3_000, "$way")
    }

    @Test
    fun oneThingToDoIsATapAndNoQuestion() {
        val proof = "+ P01 | A slip | Row 41."
        val bind = "[[pin]]\nid = \"P01\"\ngrant = \"manual\"\nsource = 'message(brae, 17:12, \"Listen\")'\n"
        val ways =
            walk(
                BUS,
                "@ Brae",
                LISTEN,
                "17:13 ME: I do.",
                proof,
                "? Reply",
                "- [ok] Yes. => Brae: \"Good.\"",
                bind = bind,
            )
        assertEquals(emptyList(), assertNotNull(ways).asked)
        assertEquals(listOf("opening a message", "a tap", "a tap", "a tap"), ways.hands().single())
    }

    /** What names the chat he has open is on the screen already. */
    @Test
    fun whereHeIsHeOpensNothing() {
        val ways = walk(BUS, "@ Brae", LISTEN, "$BANNERS Brae: Well?", "17:14 Brae: Did you hear?", QUESTION)
        assertEquals(listOf(listOf("opening a message"), emptyList()), ways.hands())
    }

    @Test
    fun aLineIsTypedAndAStoryInAChatIsRead() {
        val rain = "* The rain goes on. · Nobody at the desk looks up. · The clock says ten past five."
        val waits = assertNotNull(walk(BUS, "@ Brae", LISTEN, rain, QUESTION)).asked.single().waits
        assertTrue(
            waits.single { it.what == "Listen." }.run { typed in 200..stood + 2_000 && stood in 1..1_000 },
            "$waits",
        )
        assertEquals(600, waits.single { "The rain" in it.what }.ms, "$waits")
    }

    /** Beside a line of his own lies one thing he may do. Both are taps, and only what follows is a question. */
    @Test
    fun aLineOfHisOwnIsNoSecondThingToChoose() {
        val bind = "[[choice]]\nat = \"The drawer\"\nresolve = \"optional\"\n"
        val drawer = arrayOf("? The drawer", "- [ok] Pull it out. => It is empty.")
        val ways = walk(BUS, "@ Brae", LISTEN, *drawer, "17:13 ME: I do.", QUESTION, bind = bind)
        assertEquals(listOf(listOf("opening a message", "a tap", "a tap"), emptyList()), ways.hands())
    }

    /** As long as a scene stands on the screen no message can be opened, and the time belongs to the scene. */
    @Test
    fun aSceneHoldsWhatBuzzes() {
        val rain = "* " + List(12) { "The rain goes on and nobody looks up." }.joinToString(" · ")
        val ways = walk(BUS, "$BANNERS Fenn: Where are you?", rain, "@ Brae", LISTEN, QUESTION)
        assertEquals(listOf(listOf("opening a message", "opening a message"), emptyList()), ways.hands())
        assertTrue(
            "The rain" in
                assertNotNull(ways)
                    .asked
                    .single()
                    .dearest
                    .first()
                    .what,
        )
    }

    @Test
    fun whatTheSessionRefusesEndsTheWalk() {
        assertNull(walk("@ Brae", LISTEN, QUESTION) { it.session.intent(Intent.Play(Input.Send)) })
    }

    @Test
    fun ofTwoWhoWakeAtOnceTheFirstToLieDownIsFirst() {
        val time = HandTime()
        val awake = mutableListOf<String>()
        for ((name, ms) in listOf("late" to 20L, "early" to 10L, "late too" to 20L)) {
            CoroutineScope(time).launch {
                time.sleep(ms)
                awake += "$name ${time.monotonicMs()}"
            }
        }
        time.advance(15)
        assertEquals(listOf("early 10"), awake)
        time.advance(5)
        assertEquals(listOf("early 10", "late 20", "late too 20"), awake)
    }

    private fun EpisodeWays?.hands() =
        assertNotNull(this).let { it.asked + it.rest }.map { way ->
            way.waits.map { it.what }.filter { it in listOf("unlocking", "opening a message", "a tap") }
        }

    private fun walk(
        vararg story: String,
        bind: String = "",
        before: (SessionClock) -> Unit = {},
    ): EpisodeWays? {
        val root = Files.createTempDirectory("walk")
        try {
            val title = root.resolve("titles/depot")
            val season = title.resolve("seasons/s1").createDirectories()
            title.resolve("title.toml").writeText(TITLE)
            title.resolve("cast.toml").writeText(CAST)
            season.resolve("e1.bind.toml").writeText(bind)
            val lines = story.joinToString("\n")
            season
                .resolve(
                    "e1.story",
                ).writeText("= EP 1 | The Depot | 07 Oct 2031 | Somebody was here.\n${lines}\n$END")
            val source = assertNotNull(ManifestReader.read(title).getOrNull())
            val made = Emitter.emit(source, root.resolve("build"))
            assertEquals(emptyList(), made.problemsOrEmpty().filter { it.severity.name == "ERROR" }.map { it.message })
            val inputs = assertNotNull(CompiledInputs.read(root.resolve("build/depot")).getOrNull())
            return SessionClock(inputs.title, inputs.episodes.single()).use { clock ->
                before(clock)
                EpisodeWalk(clock).ways()?.also { assertEquals(clock.now, it.ms, "every millisecond has its name") }
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private companion object {
        const val BANNERS = "* Banners over whatever you have open:"
        const val LISTEN = "17:12 Brae: Listen."
        const val BUS = "* A bus goes by."
        const val QUESTION = "? Reply\n- [ok] Yes. => Brae: \"Good.\"\n- [x] No. => Brae: \"Oh.\""
        const val END = "! 17:30 · Radio · The depot is closed.\n"
        const val TITLE =
            """id = "depot"
name = "The Depot"
version = 1
engineApi = 1
locale = "en"
blurb = "Somebody was here."
[[seasons]]
id = "s1"
name = "One Evening"
episodes = [{ id = "e1", number = 1, file = "e1.story", name = "The Depot" }]
[vocab]
me = "ME"
tools = {}
unknownToken = "unsure"
appNames = []
replyPrompts = ["Reply"]
saidWords = ["you"]
actionWords = ["look"]
[[apps]]
id = "chat"
kind = "chat"
label = "Talk"
[[apps]]
id = "evidence"
kind = "evidence"
label = "Evidence"
[[apps]]
id = "radio"
kind = "external"
label = "Radio"
[[apps]]
id = "loans"
kind = "external"
label = "Loans"
"""
        const val CAST =
            """[[contacts]]
id = "ash"
name = "Ash"
aliases = ["ME"]
kind = "ME"
[[contacts]]
id = "brae"
name = "Brae"
[[contacts]]
id = "fenn"
name = "Fenn"
[[threads]]
id = "brae"
written = "Brae"
title = "Brae"
kind = "CHAT"
host = "chat"
members = ["ash", "brae"]
[[threads]]
id = "fenn"
written = "Fenn"
title = "Fenn"
kind = "CHAT"
host = "chat"
members = ["ash", "fenn"]
"""
    }
}
