package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import studio.engine.director.Pace
import studio.engine.query.Ledgers
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Carry
import studio.kernel.AssetId
import studio.kernel.Severity
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.recordIn
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A paper of one evening on the next: its lines, and somebody who asks about them. Compiled and played as on the phone. */
@Suppress("MagicNumber") // Hours of a made-up label.
internal class LastWeeksPaperTest {
    private val title by lazy {
        val (title, faults) = compile(FILES)
        assertNotNull(title, "$faults")
    }

    @Test
    fun theNextEveningHasTheSameLinesAndTakesTheHour() {
        var written: Ledgers.Page? = null
        val carry = title.evening(title.episodes.first(), Carry(), 1) { _, frame -> written = label(frame) }
        assertEquals(listOf("07:00", "08:00", "11:00"), written?.lines?.map { it.at.clock.format() })
        play(title.episodes[1], carry) {
            val frame = state.value
            assertNotNull(revealedFiles(frame)?.files?.single { it.id == LABEL }, "he has it still")
            assertEquals(written, label(frame))
            val gaps = assertNotNull(Ledgers.gaps(this, frame))
            assertEquals(LABEL, gaps.paper)
            assertEquals(listOf(stretch(7, 8), EMPTY), gaps.between.toList())
            assertTrue(Ledgers.name(this, frame, EMPTY) { error("It is an answer") })
        }
    }

    /** The bag of `p61` hangs on the board from the second evening on. */
    @Test
    fun theLabelOfTheFixtureGoesOnAndNoEveningHasItBefore() {
        val fixture = checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p61")).getOrNull())
        val bag = checkNotNull(fixture.title.files).files.single { it.id == AssetId("bag-31") }
        var carry = Carry()
        val pages =
            fixture.episodes.map { pack ->
                val seen = mutableSetOf<Ledgers.Page?>()
                carry = fixture.evening(pack, carry, 1) { _, frame -> seen += Ledgers.page(frame, bag) }
                seen
            }
        val (first, second, third) = pages
        assertEquals(setOf(null), first.toSet())
        assertEquals(5, assertNotNull(second.last()).lines.size)
        assertEquals(second.last(), third.last())
    }

    /** The ledger says who had the key. Whose hands the label itself is in does not depend on it. */
    @Test
    fun aPaperThatNoLedgerNamesGoesOnTooAndCanBeAskedAbout() {
        val (plain, faults) = compile(FILES - "book/ledger.toml")
        assertEquals(emptyList(), faults)
        val rows = listOf(title, assertNotNull(plain)).map { it.rows(it.episodes[1]) }
        assertEquals(title.rows(title.episodes.first()), assertNotNull(rows.first()))
        assertEquals(rows.first(), rows.last())
    }

    @Test
    fun aQuestionAboutAPaperOfALaterEveningIsRefused() {
        fun evening(
            from: Int,
            to: Int,
        ) = listOf("bind.toml", "story").associate { kind ->
            val text = FILES.getValue("seasons/s1/e$from.$kind")
            "seasons/s1/e$to.$kind" to text.replace("EP $from", "EP $to").replace("$from Mar 2031", "$to Mar 2031")
        }
        val turned = FILES + evening(1, 2) + evening(2, 1)
        assertEquals(listOf("e1.bind.toml 1"), compile(turned).second.map { (at) -> at })
        assertEquals(emptyList(), compile(FILES + evening(1, 1) + evening(2, 2)).second)
    }

    private fun CompiledInputs.rows(evening: EpisodePack): JsonObject? {
        val paper =
            title.files
                ?.files
                ?.single { it.id == LABEL }
                ?.source as? FileContent.Log
        return evening.direction[assertNotNull(paper).recordIn(evening.header)]
    }

    private fun label(frame: SessionState): Ledgers.Page? {
        val file =
            title.title.files
                ?.files
                ?.single { it.id == LABEL }
        return Ledgers.page(frame, checkNotNull(file))
    }

    private fun play(
        pack: EpisodePack,
        carry: Carry,
        look: TitleSession.() -> Unit,
    ) = VirtualDirector<TitleSession, SessionState>(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            val packs = { number: Int -> title.episodes.single { it.header.episode == number } }
            TitleSession(scope, title.title, pack, clock, carry = carry, dispatcher = dispatcher, episodes = packs)
        },
        { it.state },
    ).use { time ->
        time.director.intent(Intent.SetPace(Pace.INSTANT))
        time.director.intent(Intent.Unlock())
        time.director.intent(Intent.Focus(OpContext.InThread(ThreadId("tove"))))
        time.advanceUntilIdle()
        time.director.look()
        time.advanceUntilIdle()
        assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
    }

    private companion object {
        val LABEL = AssetId("label")
        val EMPTY = stretch(8, 11)

        fun stretch(
            from: Int,
            to: Int,
        ) = Target.Time(StoryClock(from * 60), StoryClock(to * 60))

        /** The title as the phone reads it, and every fault with the place where it stands. */
        fun compile(files: Map<String, String>): Pair<CompiledInputs?, List<Pair<String, String>>> {
            val root = Files.createTempDirectory("paper")
            try {
                val folder = root.resolve("paper")
                for ((name, text) in files) write(folder.resolve(name), text)
                val source = assertNotNull(ManifestReader.read(folder).getOrNull())
                val problems = Emitter.emit(source, root.resolve("packs")).problemsOrEmpty()
                val faults = problems.filter { it.severity == Severity.ERROR }
                val title = if (faults.isEmpty()) CompiledInputs.read(root.resolve("packs/paper")).getOrNull() else null
                return title to faults.map { "${it.ref?.file?.substringAfterLast('/')} ${it.ref?.line}" to it.message }
            } finally {
                root.toFile().deleteRecursively()
            }
        }

        fun write(
            file: Path,
            text: String,
        ) {
            Files.createDirectories(file.parent)
            Files.writeString(file, text.trimIndent() + "\n")
        }

        val FILES =
            mapOf(
                "title.toml" to
                    """
                    id = "paper"
                    name = "Paper"
                    version = 1
                    engineApi = 1
                    vocab = { me = "ME", tools = { CLOCK = "clock" } }
                    seasons = [{ id = "s1", name = "One", episodes = [
                      { id = "e1", number = 1, file = "e1.story" },
                      { id = "e2", number = 2, file = "e2.story" },
                    ] }]
                    apps = [{ id = "chat", kind = "chat", label = "Chats" }, { id = "files", kind = "files", label = "Files" }]
                    """,
                "cast.toml" to
                    """
                    contacts = [
                      { id = "ona", name = "Ona", kind = "ME" },
                      { id = "tove", name = "Tove", kind = "PERSON" },
                      { id = "rask", name = "Rask", kind = "PERSON" },
                    ]
                    threads = [
                      { id = "tove", written = "Tove", title = "Tove", kind = "CHAT", host = "chat", members = ["ona", "tove"] },
                      { id = "rask", written = "Rask", title = "Rask", kind = "CHAT", host = "chat", members = ["ona", "rask"] },
                    ]
                    """,
                "files.toml" to
                    """
                    folder = [{ id = "box", name = "Box" }]
                    [[file]]
                    id = "label"
                    folder = "box"
                    name = "Label"
                    kind = "log"
                    log = "label"
                    date = "1 Mar 2031"
                    visibleFrom = "always"
                    """,
                // Two rows for one page, as for a page that is true in one world and lies in the other.
                "book/ledger.toml" to
                    """
                    paper = [
                      { file = "label", thing = "spare key", who = 1, until = 2 },
                      { file = "label", thing = "spare key", who = 1, until = 2 },
                    ]
                    """,
                "seasons/s1/e1.bind.toml" to
                    """
                    [[log]]
                    id = "label"
                    columns = ["Taken by", "Until"]
                    rows = [
                      { time = "07:00", text = "Hook", cells = ["Tove", "08:00"] },
                      { time = "08:00", text = "Hook", cells = ["Rask", "09:30"] },
                      { time = "11:00", text = "Hook", cells = ["Tove", "still here"] },
                    ]
                    """,
                "seasons/s1/e1.story" to
                    """
                    = EP 1 | The hook | 1 Mar 2031 | A spare key hangs on a hook, and everybody signs for it.
                    @ Tove
                    12:00 Tove: Whoever takes the key signs the label.
                    * Tove sent a document · Label
                    12:01 Tove: Keep it for me.
                    ! Done
                    """,
                "seasons/s1/e2.bind.toml" to
                    """
                    [[choice]]
                    at = "CLOCK"
                    present = "tool"
                    tool = "clock"
                    artifact = "log(label)"
                    [[choice.option]]
                    at = "Before eight"
                    targets = ["time(07:00,08:00)"]
                    [[choice.option]]
                    at = "Before eleven"
                    targets = ["time(08:00,11:00)"]
                    """,
                "seasons/s1/e2.story" to
                    """
                    = EP 2 | The hour | 2 Mar 2031 | Somebody else had the key, and the label knows when.
                    @ Tove
                    09:00 Tove: You still have the label.
                    ? CLOCK · When did nobody have the key?
                    - [x] Before eight => Tove: "Then it was with me."
                    - [ok] Before eleven => Tove: "So long?"
                    ! Done
                    """,
            )
    }
}
