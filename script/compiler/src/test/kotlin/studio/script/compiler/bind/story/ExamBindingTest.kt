package studio.script.compiler.bind.story

import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.ir.Op
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef.Door
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.LookCost
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@Suppress("MagicNumber")
class ExamBindingTest {
    private val good = ExamTitle()

    private fun pack(title: ExamTitle) =
        title.compile().let {
            assertEquals(emptyList(), it.errors.map { problem -> problem.message })
            it.episodes.single().pack
        }

    @Test
    fun `both tables reach the pack as the writer typed them`() {
        val pack = pack(good.bind("minutes = 16", "minutes = 16\npreviews = false\ncost = { chat = 4, picture = 0 }"))
        val terms = Exam(PhoneId("found"), 16, LookCost(4, 2, 0), "Bag 4", ContactId("nell"), previews = false)
        assertEquals(listOf(terms), ExamTable.TABLE.of(pack)?.exams)
        val lock = assertNotNull(LockTable.TABLE.of(pack)).locks.single()
        assertEquals(LockPad(LockPad.Kind.DIGITS, 4, listOf(0, 1, 4, 7)), lock.pad)
        assertEquals(listOf("glass", 4, Door.Phone(PhoneId("found"))), listOf(lock.id, lock.minutes, lock.before))
        val question = pack.interactions[assertIs<Op.Ask>(pack.ops[lock.ask]).interaction]
        assertEquals("unlock", question.tool)
    }

    /** The table of a lock is what a screen reads. Neither the code nor the way to it may stand there. */
    @Test
    fun `no table names the code or the clue`() {
        val pack = pack(good)
        val written = "${pack.tables}${pack.direction}"
        for (secret in listOf("1407", "1111", "moved in", "fourteenth", "clues")) assertFalse(secret in written, secret)
    }

    @Test
    fun `a door is one phone, one folder or one album`() {
        val lock = "before = { phone = \"found\" }"
        val both = good.bind(lock, "before = { phone = \"found\", album = \"trips\" }")
        assertEquals("[[lock]] before must name one phone, one folder or one album", both.refusal().text)
        val folder = pack(good.bind(lock, "before = { folder = \"garage\" }"))
        assertEquals(
            Door.Folder("garage"),
            LockTable.TABLE
                .of(folder)
                ?.locks
                ?.single()
                ?.before,
        )
        val album = pack(good.bind(lock, "before = { album = \"trips\" }"))
        assertEquals(
            Door.Album("trips"),
            LockTable.TABLE
                .of(album)
                ?.locks
                ?.single()
                ?.before,
        )
    }

    @Test
    fun `a title without an examination has neither table`() {
        val plain = ExamTitle(script = DAY_BEFORE, bind = "")
        val pack = pack(plain.copy(files = emptyMap()))
        assertEquals(emptySet(), pack.tables.keys)
        assertEquals(listOf(null, null), listOf(ExamTable.TABLE.of(pack), LockTable.TABLE.of(pack)))
    }
}
