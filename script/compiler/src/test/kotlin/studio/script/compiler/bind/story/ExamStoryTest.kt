package studio.script.compiler.bind.story

import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockTable
import studio.script.model.story.PhotoTable
import studio.script.model.story.StoryEvents
import studio.testkit.Fixtures
import java.io.File
import java.nio.file.Files
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The practice story of a phone in a bag. Its two locks, its purse and its long archive are what later phases walk on. */
@Suppress("MagicNumber")
internal class ExamStoryTest {
    private val root = Fixtures.repoRoot()
    private val folder = root.resolve("titles/_fixtures/p58")
    private val season = checkedTitle(folder)
    private val first = season.episodes.first()
    private val exam: Exam = assertNotNull(ExamTable.TABLE.of(first.pack)).exams.single()

    @Test
    fun `it compiles, and an answer of a lock stands in no table`() {
        assertEquals(emptyList(), season.errors)
        val locks = assertNotNull(LockTable.TABLE.of(first.pack)).locks
        val codes =
            locks.map { lock ->
                val question = first.pack.interactions[assertNotNull(first.pack.ops[lock.ask] as? Op.Ask).interaction]
                val right = question.options.single { it.result == ChoiceResult.RIGHT }
                assertNotNull(right.targets.single() as? Target.Text).folded
            }
        assertEquals(listOf("1407", "14789"), codes)
        val tables =
            first.pack.tables.toString() +
                season.episodes
                    .last()
                    .pack.tables
        assertEquals(emptyList(), codes.filter { it in tables })
    }

    /** Looking at everything would take twice what the purse holds, so the player has to choose. */
    @Test
    fun `there is time for about half of what lies on the phone`() {
        val chats =
            first.pack.ops
                .mapNotNull { (it as? Op.Enter)?.here() }
                .filter { it.startsWith("found-") }
        val papers = "[[file]]".toRegex(RegexOption.LITERAL).findAll(folder.resolve("files.toml").readText()).count()
        val photos = assertNotNull(PhotoTable.TABLE.of(first.pack)).photos.count { it.phone == exam.phone }
        val things = listOf(chats.distinct().size, papers, photos)
        val all = exam.cost.run { things.zip(listOf(chat, paper, picture)) { count, price -> count * price } }.sum()
        assertEquals("[5, 6, 6] 33 of 16", "$things $all of ${exam.minutes}")
    }

    /** What is asked while the phone is held stands on that phone or beside it, never in a chat that lies at home. */
    @Test
    fun `every question of an examination stands where the player is`() {
        val told = ExamTitle()
        val silent = told.script("@ Kit and Nell\n10:02 Nell: Where did you leave the car?\n", "")
        val packs =
            listOf(told, silent).map {
                it
                    .compile()
                    .episodes
                    .single()
                    .pack
            } + first.pack
        assertEquals(listOf(3, 3, 4), packs.map { it.asked().size })
        assertEquals(emptyList(), packs.flatMap { it.asked() }.filterNot { it == null || it.startsWith("found-") })
        assertEquals(listOf(null, null), packs.drop(1).map { it.asked().first() })
    }

    /** For each question between the two hand-overs the conversation it stands in, null for the scene. */
    private fun EpisodePack.asked(): List<String?> {
        val held =
            ops.withIndex().filter { (_, op) -> op is Op.Sys && op.event.kind == StoryEvents.HANDOVER }.map { it.index }
        return (held.first()..held.last()).filter { ops[it] is Op.Ask }.map { ask ->
            ops
                .take(ask)
                .filterIsInstance<Op.Enter>()
                .last()
                .here()
        }
    }

    private fun Op.Enter.here(): String? = (context as? OpContext.InThread)?.id?.value

    @Test
    @OptIn(ExperimentalPathApi::class)
    fun `the script writes the archive again, byte for byte`() {
        val written = Files.createTempDirectory("p58")
        try {
            val python = if (File.separatorChar == '/') "python3" else "python"
            val script = root.resolve("tools/book3/make_p58.py").toString()
            assertEquals(0, ProcessBuilder(python, "-I", script, written.toString()).inheritIO().start().waitFor())
            val kept = folder.resolve("seeds.toml").readBytes()
            assertContentEquals(kept, written.resolve("seeds.toml").readBytes())
            assertEquals(2_000, kept.decodeToString().lines().count { "date=" in it })
        } finally {
            written.deleteRecursively()
        }
    }
}
