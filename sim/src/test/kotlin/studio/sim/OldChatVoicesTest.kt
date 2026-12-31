package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.CompileOptions
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import java.nio.file.Path
import kotlin.coroutines.ContinuationInterceptor
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A search that wants one line of an old conversation. The draft, the release, the robot and the phone are asked over the same
 * small season whether he can answer it on every road, and all four say the same.
 */
@Suppress("MagicNumber")
internal class OldChatVoicesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun aFileThatIsOpenInTimeIsEnough() {
        assertEquals(yes, ask(FIND, file("\"always\"")))
        assertEquals(yes, ask("$SENT\n$FIND", file(AT_LINE)))
        assertEquals(yes, ask("$PIN\n$FIND", file("\"P01\"")))
    }

    @Test
    fun aFileThatComesTooLateIsNone() {
        assertEquals(no, ask("$FIND\n$SENT", file(AT_LINE)))
        assertEquals(no, ask("$FIND\n$PIN", file("\"P01\"")))
        assertEquals(no, ask(FIND, ""))
    }

    /** The file opens on the road to the right only, and he went left. */
    @Test
    fun aFileOfOneRoadIsMissedOnTheOther() {
        for ((opens, line) in listOf(AT_LINE to SENT, "\"P01\"" to PIN)) {
            assertEquals(no, ask("$WAY\n% IF RIGHT | Right\n$line\n% END\n$FIND", file(opens)), opens)
            assertEquals(yes, ask("$WAY\n% IF RIGHT | Right\n$line\n$FIND\n% END", file(opens)), opens)
            assertEquals(yes, ask("$WAY\n% IF RIGHT | Right\n$SLEEP\n% END\n$line\n$FIND", file(opens)), opens)
        }
    }

    /** One of two is enough. Both at once are none, for nobody can tell which of them he means. */
    @Test
    fun ofTwoFilesExactlyOneIsOpen() {
        val always = file("\"always\"")
        val pinned = file("\"P01\"", "copy")
        assertEquals(yes, ask("$FIND\n$PIN", always + pinned))
        assertEquals(no, ask("$PIN\n$FIND", always + pinned))
        assertEquals(no, ask(FIND, always + file("\"always\"", "copy")))
        val each = "$WAY\n% IF RIGHT | Right\n$SENT\n% END\n% IF -RIGHT | Left\n$PIN\n% END\n$FIND"
        assertEquals(yes, ask(each, file(AT_LINE) + pinned))
        assertEquals(no, ask("$WAY\n% IF RIGHT | Right\n$PIN\n% END\n$FIND", always + pinned))
    }

    /** What somebody else said in the same conversation is no answer, nor is another line of his own. */
    @Test
    fun anotherLineOfTheSameConversationIsNone() {
        val old =
            OLD.replace("05 Mar 2030 Kit", "04 Mar 2030 ME: The bus was late.\n05 Mar 2030 Kit") +
                "\n06 Mar 2030 Kit: Good night."
        val always = file("\"always\"")
        val taken = (0..2).map { row -> ask(FIND, always, old) { rows -> rows[row] } }
        assertEquals(listOf(yes.copy(phone = false), yes, yes.copy(phone = false)), taken)
    }

    /** The words under a picture or beside a voice are an answer like any other, also when only they are asked for. */
    @Test
    fun wordsUnderAPictureAreAnAnswer() {
        for (tag in listOf("[photo]", "[voice note, 0.08]", "[video, 0.12]")) {
            val old = OLD.replace("Kit: ", "Kit: $tag ")
            assertEquals(yes, ask(FIND, file("\"always\""), old, "$tag The key hangs"), tag)
            assertEquals(no, ask("$FIND\n$SENT", file(AT_LINE), old, "$tag The key hangs"), "$tag too late")
        }
    }

    /** Whether he can answer it on every road, in the words of each of the four. */
    private data class Voices(
        val draft: Boolean,
        val release: Boolean,
        val robot: Boolean,
        val phone: Boolean,
    )

    private val yes = Voices(draft = true, release = true, robot = true, phone = true)
    private val no = Voices(draft = false, release = false, robot = false, phone = false)

    private fun ask(
        story: String,
        files: String,
        old: String = OLD,
        said: String = "The key hangs",
        row: (List<Item>) -> Item = { it.last() },
    ): Voices {
        val root = folder.newFolder().toPath().resolve("lamp")
        val season = root.resolve("seasons/s1").createDirectories()
        root.resolve("title.toml").writeText(TITLE)
        root.resolve("cast.toml").writeText(CAST)
        if (files.isNotEmpty()) {
            root
                .resolve(
                    "files.toml",
                ).writeText("[[folder]]\nid = \"shed\"\nname = \"Shed\"\n$files")
        }
        season.resolve("e1.story").writeText("= EP 1 | One | 3 Mar 2031 | One\n$old\n@ Nell\n$HELLO\n$story\n! End\n")
        season.resolve("e1.bind.toml").writeText(ASK.replace("The key hangs", said))
        val made = EmittedTitle(root, folder.newFolder().toPath())
        val stops =
            Playtest(made.inputs.title, made.episodes, emptyList())
                .run(20, 1)
                .report.stops
                .single()
        assertEquals(20, stops.values.sum())
        val roads = if ("? Which way?" in story) listOf(0, 1) else listOf(null)
        return Voices(
            draft = told(root, release = false).isEmpty(),
            release = told(root, release = true).isEmpty(),
            robot = stops == mapOf(Stop.ENDED to 20),
            phone = roads.all { phone(made, it, row) },
        )
    }

    /** What stands in the way of the story. Missing sounds and pictures are another matter, and so is a minute. */
    private fun told(
        root: Path,
        release: Boolean,
    ): List<ProblemCode> {
        val source = checkNotNull(ManifestReader.read(root).getOrNull())
        val made = Emitter.emit(source, folder.newFolder().toPath(), CompileOptions(release = release))
        return made
            .problemsOrEmpty()
            .filter { it.severity == Severity.ERROR || it.code.name.startsWith("STORY_ANSWER_") }
            .map { it.code }
            .filterNot { it.name.startsWith("ASSET_") || it == ProblemCode.STORY_RULE_FAILED }
    }

    /** False when the phone refuses the line, or when this [road] never asks for it and stands still elsewhere. */
    private fun phone(
        made: EmittedTitle,
        road: Int?,
        line: (List<Item>) -> Item,
    ): Boolean {
        val title = made.inputs.title
        val pack = made.inputs.episodes.single()
        return VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            val start =
                listOf(
                    Intent.SetPace(Pace.INSTANT),
                    Intent.Unlock(),
                    Intent.Focus(OpContext.InThread(ThreadId("nell"))),
                )
            for (intent in start + listOfNotNull(road?.let { Intent.Play(Input.Choose(0, it)) })) {
                session.intent(intent)
                time.advanceUntilIdle()
            }
            val frame = session.state.value
            val asked = frame.interaction ?: return@use true
            assertEquals(
                "tool",
                pack.interactions[asked.index]
                    .present.name
                    .lowercase(),
            )
            val row = line(frame.view.items(OpContext.InThread(OLD_CHAT)))
            session.submitAnswer(frame, Input.Submit(asked.index, OLD_CHAT, row.seq)) {}
            time.advanceUntilIdle()
            session.state.value.interaction == null
        }
    }

    private companion object {
        val OLD_CHAT = ThreadId("kit-old")
        const val OLD = "@ ARCHIVE · Kit, last year\n05 Mar 2030 Kit: The key hangs behind the clock."
        const val HELLO = "10:00 Nell: Where is the key?"
        const val SENT = "10:02 Nell: The list is in your files."
        const val SLEEP = "10:01 Nell: I am tired."
        const val PIN = "+ P01 | The slip | A slip."
        const val WAY = "? Which way?\n- [ok] Left => Fine.\n- [ok] Right => Fine. {RIGHT}"
        const val FIND = "? FIND · Where is it?\n- [ok] Behind the clock => Right.\n- [x] In the shed => No."
        const val AT_LINE = "{ episode = 1, anchor = 'message(nell, \"The list is\")' }"
        const val ASK = """
[[choice]]
at = "FIND · Where is it"
resolve = "retry"
[[choice.option]]
at = "Behind the clock"
targets = ['message(kit-old, "The key hangs")']
[[choice.option]]
at = "In the shed"
targets = ['app(files)']
"""
        const val TITLE = """
id = "lamp"
name = "Lamp"
version = 1
engineApi = 1
apps = [
  { id = "chat", kind = "chat", label = "Chats" },
  { id = "files", kind = "files", label = "Files" },
  { id = "evidence", kind = "evidence", label = "Evidence" },
]
[[seasons]]
id = "s1"
name = "One"
episodes = [{ id = "e1", number = 1, file = "e1.story" }]
[vocab]
tools = { FIND = "search" }
"""
        const val CAST = """
contacts = [{ id = "me", name = "ME", kind = "ME" }, { id = "nell", name = "Nell" }, { id = "kit", name = "Kit" }]
threads = [
  { id = "nell", written = "Nell", title = "Nell", kind = "CHAT", host = "chat", members = ["me", "nell"] },
  { id = "kit-old", written = "ARCHIVE · Kit, last year", title = "Kit, last year", kind = "ARCHIVE", host = "chat", members = ["me", "kit"] },
]
"""

        fun file(
            opens: String,
            id: String = "year",
        ) = "[[file]]\nid = \"$id\"\nfolder = \"shed\"\nname = \"$id\"\nkind = \"old-chat\"\ndate = \"1 Mar 2031\"\n" +
            "thread = \"kit-old\"\nvisibleFrom = $opens\n"
    }
}
