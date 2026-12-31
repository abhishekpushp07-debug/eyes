package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.query.gallery
import studio.engine.query.localToolOptions
import studio.engine.query.searchOptions
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.CompileOptions
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ThreadKind
import studio.script.model.ir.Details
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.sim.GreenLightTest.Verdict.PLAYS
import studio.sim.GreenLightTest.Verdict.REFUSED
import studio.sim.GreenLightTest.Verdict.STUCK
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import java.nio.file.Path
import kotlin.coroutines.ContinuationInterceptor
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What a release lets through, a player can answer. Each small season asks one question until it is answered right, and
 * the phone says whether the right answer is anywhere on it: as a label of the list, as a row of the chats or as a picture.
 */
@Suppress("MagicNumber")
internal class GreenLightTest {
    @get:Rule val folder = TemporaryFolder()

    /** After a while the phone lists what he can hand in there, and no other label. */
    @Test
    fun aListThatComesAfterAWhileIsNoHand() {
        val asks = listOf("search", "cross").map { Ask(tool(it, LATER), STOP, LINE) }
        assertEquals(listOf(REFUSED, REFUSED, PLAYS), (asks + Ask(tool("cross", LATER), PAPER, LINE)).map(::verdict))
    }

    /** A search that wants a message looks each label up first, also when its list lies open from the start. */
    @Test
    fun theListOfASearchForAMessageIsNoHand() =
        assertEquals(
            listOf(REFUSED, PLAYS),
            listOf(LINE, FILES_APP).map { verdict(Ask(tool("search", OPEN), STOP, it)) },
        )

    /** A camera has its hand in a film. Nobody can lay it on the table of another tool. */
    @Test
    fun eachToolTakesItsOwnAnswersAndNoOthers() {
        for (name in listOf("cross", "chain", "exhibit")) {
            assertEquals(PLAYS, verdict(Ask(tool(name), LINE, PAPER)), name)
            for (right in listOf(FILES_APP, "contact(nell)", "text(\"key\")", "time(10:00, 10:05)")) {
                assertEquals(REFUSED, verdict(Ask(tool(name), right, PAPER)), "$name $right")
            }
        }
        for (name in listOf("film", "leak", "place", "channel")) {
            assertEquals(REFUSED, verdict(Ask(tool(name), FILES_APP, PAPER)), name)
        }
    }

    /** Kit has not written yet, so there is no row of his to touch, unless they knew each other before. */
    @Test
    fun aChatThatHasNotBegunIsNoThingToTouch() {
        val later = "@ Kit\n10:20 Kit: Not yet.\n"
        val asks =
            listOf(
                CHAT,
                "$CHAT, preexisting = true",
            ).map { Ask(ACTION, "thread(kit)", FILES_APP, START to later, it) }
        assertEquals(listOf(REFUSED, PLAYS), asks.map(::verdict))
    }

    /** A call, the feed of an app and an old conversation have no row that opens. */
    @Test
    fun aConversationThatNobodyOpensIsNoThingToTouch() {
        val said = "@ Kit\n10:01 Kit: Not yet.\n* Voice call ended · Kit · 1 min 06 sec\n@ Nell\n"
        val asks =
            listOf("SMS", "CALL", "APP", "ARCHIVE").flatMap { kind ->
                listOf(FILES_APP, "thread(nell)").map { wrong ->
                    Ask(ACTION, "thread(kit)", wrong, START + said to "", "kind = \"$kind\"")
                }
            }
        assertEquals(listOf(PLAYS, PLAYS) + List(6) { REFUSED }, asks.map(::verdict))
    }

    /** The picture has its name from the first minute. He can open it once somebody has sent it to him. */
    @Test
    fun aPhotoThatIsStillToComeIsNoThingToTouch() {
        val way = "? Which way?\n- [ok] Left => Fine.\n- [ok] Right => Fine. {RIGHT}\n"
        val road = "$way% IF RIGHT | Right\n@ Nell\n$PHOTO% END\n@ Nell\n"
        val asks =
            listOf("file(gate)", "details(file(gate))").flatMap { photo ->
                listOf(
                    START + PHOTO to "",
                    START to PHOTO,
                    START + road to "",
                ).map { Ask(ACTION, photo, FILES_APP, it) }
            }
        assertEquals(listOf(PLAYS, REFUSED, REFUSED, PLAYS, REFUSED, REFUSED), asks.map(::verdict))
    }

    /** What was thrown away lies in the bin until its days are over, and then nowhere. */
    @Test
    fun aPhotoThatThePhoneHasForgottenIsNoThingToTouch() {
        val asks =
            listOf("", "deleted = \"1 Mar 2031, 9.00\"", "deleted = \"1 Jan 2031, 9.00\"").flatMap { row ->
                listOf(
                    "file(gate)",
                    "details(file(gate))",
                ).map { Ask(ACTION, it, FILES_APP, photo = "asset = \"gate\"\n$row") }
            }
        assertEquals(listOf(PLAYS, PLAYS, PLAYS, PLAYS, REFUSED, REFUSED), asks.map(::verdict))
    }

    /** One question, and the [way] in which it is asked. */
    @Suppress("LongParameterList") // All but the first three have a default.
    private data class Ask(
        val way: String,
        val right: String,
        val wrong: String,
        /** What the evening brings before the question, and what after it. */
        val around: Pair<String, String> = START to "",
        /** How Kit stands in the cast. */
        val kit: String = CHAT,
        /** The row of his gallery. */
        val photo: String? = null,
    )

    /** STUCK: a release lets it through, and the player looks for the right answer in vain. */
    private enum class Verdict { REFUSED, PLAYS, STUCK }

    private fun verdict(ask: Ask): Verdict {
        val root = written(ask)
        return when {
            !released(root) -> REFUSED
            phone(EmittedTitle(root, folder.newFolder().toPath())) -> PLAYS
            else -> STUCK
        }
    }

    private fun written(ask: Ask): Path {
        val root = folder.newFolder().toPath().resolve("lamp")
        val season = root.resolve("seasons/s1").createDirectories()
        root.resolve("title.toml").writeText(TITLE)
        root.resolve("cast.toml").writeText(CAST.replace(KIT, "$KIT, ${ask.kit}"))
        val asked = "? Where is it?\n- [ok] $RIGHT => Right.\n- [x] $WRONG => No.\n"
        val (before, after) = ask.around
        season.resolve("e1.story").writeText("= EP 1 | One | 3 Mar 2031 | One\n$before$asked$after! End\n")
        var rows = "[[choice]]\nat = \"Where is it?\"\nresolve = \"retry\"\n${ask.way}\n"
        for ((label, target) in listOf(RIGHT to ask.right, WRONG to ask.wrong)) {
            rows += "[[choice.option]]\nat = \"$label\"\ntargets = ['$target']\n"
        }
        val sent = ask.around.toList().any { PHOTO in it }
        if (sent || ask.photo != null) {
            root.resolve("files.toml").writeText(FILES)
            val image = root.resolve("assets/img/e1").createDirectories().resolve("gate.webp")
            Fixtures.repoRoot().resolve("titles/_fixtures/p59/assets/img/e1/pad.webp").copyTo(image)
            rows += ask.photo?.let { "[[photo]]\n$it\n" } ?: ART
        }
        season.resolve("e1.bind.toml").writeText(rows)
        return root
    }

    private fun released(root: Path): Boolean {
        val source = checkNotNull(ManifestReader.read(root).getOrNull())
        return Emitter
            .emit(source, folder.newFolder().toPath(), CompileOptions(release = true))
            .problemsOrEmpty()
            .filterNot { it.code.name.startsWith("ASSET_") || it.code.name == "STORY_RULE_FAILED" }
            .none { it.severity == Severity.ERROR }
    }

    private fun phone(made: EmittedTitle): Boolean {
        val pack = made.inputs.episodes.single()
        return VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, made.inputs.title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val left = Intent.Play(Input.Choose(0, 0)).takeIf { pack.interactions.size > 1 }
            val threads = made.inputs.title.cast.threads
            val chats = (threads + threads).asReversed().map { Intent.Focus(OpContext.InThread(it.id)) }
            for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock()) + chats + listOfNotNull(left)) {
                time.director.intent(intent)
                time.advanceUntilIdle()
            }
            holds(time.director, made)
        }
    }

    /** Whether the right answer is anywhere, however often he has tried and however long he has waited. */
    private fun holds(
        session: TitleSession,
        made: EmittedTitle,
    ): Boolean {
        val frame = session.state.value
        val asked = checkNotNull(frame.interaction)
        val question =
            made.inputs.episodes
                .single()
                .interactions[asked.index]
        val right = question.options.first()
        assertEquals(RIGHT, right.label)
        val local = session.localToolOptions(frame, PATIENCE, LONG)
        val labels = asked.options + local + session.searchOptions(frame, PATIENCE, LONG)
        return labels.any { it.label == RIGHT } || right.targets.single() in things(session, frame, made)
    }

    /** What an action can touch here: a row of the chats, or a picture that lies in the gallery. */
    private fun things(
        session: TitleSession,
        frame: SessionState,
        made: EmittedTitle,
    ): List<Target> {
        val rows = runBlocking { session.selectors.threadRows.first() }
        val chats = rows.filter { it.kind in OPENED }.map { Target.Thread(it.id) }
        val gallery = checkNotNull(session.gallery(frame, made.inputs.title))
        val pictures = (gallery.pictures + gallery.bin).flatMap { it.frames }.map { Target.File(it.asset) }
        return chats + pictures + pictures.map(::Details)
    }

    private companion object {
        /** As RouteHost opens them. */
        val OPENED = setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)
        const val START = "@ Nell\n10:00 Nell: Where is the key?\n+ P01 | The slip | A slip.\n"
        const val RIGHT = "Right one"
        const val WRONG = "Wrong one"
        const val PATIENCE = 99
        const val LONG = 999_999L
        const val ACTION = "present = \"action\""
        const val LATER = "optionDelayMs = 900"
        const val OPEN = "optionPolicy = \"always\""
        const val STOP = "control(recorder-stop)"
        const val PAPER = "pin(P01)"
        const val FILES_APP = "app(files)"
        const val LINE = "message(nell, \"Where is\")"
        const val PHOTO = "10:02 Nell: Look at my gate. [photo]\n"
        const val KIT = "id = \"kit\", written = \"Kit\""
        const val CHAT = "kind = \"CHAT\""
        const val TITLE = """
id = "lamp"
name = "Lamp"
version = 1
engineApi = 1
apps = [
  { id = "chat", kind = "chat", label = "Chats" }, { id = "files", kind = "files", label = "Files" },
  { id = "drawer", kind = "evidence", label = "Drawer" }, { id = "photos", kind = "photos", label = "Photos" },
]
[[seasons]]
id = "s1"
name = "One"
episodes = [{ id = "e1", number = 1, file = "e1.story" }]
"""
        const val CAST = """
contacts = [{ id = "me", name = "ME", kind = "ME" }, { id = "nell", name = "Nell" }, { id = "kit", name = "Kit" }]
threads = [
  { id = "nell", written = "Nell", title = "Nell", kind = "CHAT", host = "chat", members = ["me", "nell"] },
  { id = "kit", written = "Kit", title = "Kit", host = "chat", members = ["me", "kit"] },
]
"""
        const val FILES = """
[[folder]]
id = "shed"
name = "Shed"
[[file]]
id = "gate"
folder = "shed"
name = "gate"
kind = "image"
date = "1 Mar 2031"
image = "gate"
visibleFrom = "always"
"""
        const val ART = """
[[art]]
at = 'message(nell, "Look at")'
assets = ["gate"]
aspect = "4:3"
alt = "A gate."
"""

        fun tool(
            name: String,
            rule: String = "",
        ) = "present = \"tool\"\ntool = \"$name\"\n$rule"
    }
}
