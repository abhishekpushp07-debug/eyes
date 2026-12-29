package studio.script.compiler

import org.junit.Test
import studio.script.compiler.bind.BindingEdit
import studio.script.compiler.bind.BindingWriter
import studio.script.compiler.bind.Stroke
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the pen writes, letter for letter, and what it refuses. */
class BindingWriterTest {
    private fun put(
        text: String,
        row: String,
        cells: String,
    ) = BindingWriter.put(text, BindingEdit(row, dataOf(cells)))

    private fun check(
        text: String,
        row: String,
        cells: String,
        expected: String,
    ) {
        val outcome = put(text, row, cells)
        assertEquals(expected, outcome.getOrNull(), outcome.problemsOrEmpty().joinToString { it.message })
        assertEquals(text, Stroke.between(text, expected).undo(expected).getOrNull())
    }

    private fun refused(
        text: String,
        row: String,
        cells: String,
        words: String,
        line: Int,
    ) {
        val outcome = put(text, row, cells)
        assertNull(outcome.getOrNull())
        val problem = outcome.problemsOrEmpty().single()
        assertContains(problem.message, words)
        assertEquals(line, problem.ref?.line)
    }

    @Test
    fun everyRowOfEveryFilePutBackAsItIsChangesNothing() {
        val files = bindingFiles()
        val rows =
            files.flatMap { file ->
                val text = Files.readString(file)
                rowsOf(dataOf(text)).onEach { (path, row) ->
                    assertTrue(text == BindingWriter.put(text, BindingEdit(path, row)).getOrNull(), "$file $path")
                }
            }
        assertTrue(files.size >= FILES && rows.size > files.size, "${files.size} files, ${rows.size} rows")
    }

    @Test
    fun oneCellChangesAndItsNeighboursStay() {
        check("a = 1 # one\nb = 0.10\n", "", "a = 2", "a = 2 # one\nb = 0.10\n")
        check("[[art]]\nat = 'pin(P01)'  # x\n", "art[0]", "at = 'pin(P02)'", "[[art]]\nat = 'pin(P02)'  # x\n")
        check("[[art]]\nat = 'one'\n", "art[0]", "at = \"it's\"", "[[art]]\nat = \"it's\"\n")
        check("[[art]]\nat = \"#1\" # 2", "art[0]", "at = 'a \"b\"'", "[[art]]\nat = 'a \"b\"' # 2")
        check("t = '''\na'b\n''' # n\n", "", "t = \"c\\nd\"", "t = \"c\\nd\" # n\n")
        check("t = \"\"\"a\\\"\"\"\"\"\nu = 1\n", "", "u = 2", "t = \"\"\"a\\\"\"\"\"\"\nu = 2\n")
        check("d = 2028-02-29 06:00:00 # day\nu = 1\n", "", "d = 'x'", "d = \"x\" # day\nu = 1\n")
        check("[ choice . 'x y' ]\n'a.b' = 1\n", "choice.x y", "'a.b' = 2", "[ choice . 'x y' ]\n'a.b' = 2\n")
    }

    @Test
    fun aListChangesItemByItem() {
        val coords = "coords = [0.10, 0.18, 0.28] # drawn\n"
        check(coords, "", "coords = [0.1, 0.2, 0.28]", "coords = [0.10, 0.2, 0.28] # drawn\n")
        check("t = ['a', 'b']\n", "", "t = ['a', 'b', 'c']", "t = ['a', 'b', 'c']\n")
        check("t = ['a', 'b',]\n", "", "t = ['a']", "t = ['a',]\n")
        check("t = ['a', 'b']\n", "", "t = ['b']", "t = ['b']\n")
        check("t = []\n", "", "t = ['a']", "t = [\"a\"]\n")
        check("t = ['a']\n", "", "t = []", "t = []\n")
        check("t = ['b']\n", "", "t = ['a', 'b']", "t = ['a', 'b']\n")
    }

    @Test
    fun theNotesInsideAListStayWithTheirItems() {
        val list = "t = [ # all\n  \"a\", # x\n  \"b\" # y\n]\n"
        check(list, "", "t = ['a', 'b', 'c']", "t = [ # all\n  \"a\", # x\n  \"b\", # y\n  \"c\"\n]\n")
        check(list, "", "t = ['a', 'n', 'b']", "t = [ # all\n  \"a\", # x\n  \"n\",\n  \"b\" # y\n]\n")
        check(list, "", "t = ['c', 'b']", "t = [ # all\n  \"c\", # x\n  \"b\" # y\n]\n")
        refused(list, "", "t = ['a']", "A note stands inside", FIRST)
        refused(list, "", "t = 'a'", "A note stands inside", FIRST)
        refused(list, "", "t = ['b', 'c']", "A note stands inside", FIRST)
        check("t = [\n  1, # x\n  2,\n]\n", "", "t = [1]", "t = [\n  1, # x\n]\n")
        check(
            "t = [\r\n  1, # x\r\n  2,\r\n]\r\n",
            "",
            "t = [1]",
            "t = [\r\n  1, # x\r\n]\r\n",
        )
    }

    @Test
    fun aNewCellStandsUnderTheLastOneOfItsRow() {
        val two = "[[choice]]\n  at = \"A\"\n  # why\n  nth = 2 # two\n  # below\n\n[[choice.option]]\nat = \"B\"\n"
        val placed = two.replace("# below\n", "# below\n  weight = \"heavy\"\n")
        check(two, "choice[0]", "weight = 'heavy'", placed)
        val next = "[[choice]]\nat = \"A\"\n# of B\n[[choice]]\nat = \"B\""
        check(next, "choice[0]", "nth = 2", "[[choice]]\nat = \"A\"\nnth = 2\n# of B\n[[choice]]\nat = \"B\"")
        check(next, "choice[1]", "nth = 2", "$next\nnth = 2")
        check("[[a]]\r\nb = 1\r\n", "a[0]", "c = 2", "[[a]]\r\nb = 1\r\nc = 2\r\n")
        check("a = [{ b=1, c=2 }] # n\n", "a[0]", "d = 3", "a = [{ b=1, c=2, d=3 }] # n\n")
        check("a = {}\n", "a", "b = 1", "a = { b = 1 }\n")
        check("a.b = 1\nc = 2\n", "a", "b = 3", "a.b = 3\nc = 2\n")
    }

    @Test
    fun aNewRowStandsBehindItsSisters() {
        val a = "at = 'A'"
        check("", "art[0]", a, "[[art]]\nat = \"A\"\n")
        check("# only a note", "art[0]", a, "# only a note\n\n[[art]]\nat = \"A\"")
        check("[[choice]]\nat = \"Q\"\n", "art[0]", a, "[[choice]]\nat = \"Q\"\n\n[[art]]\nat = \"A\"\n")
        val rows = "[[art]]\nat = \"1\"\n\n[[art]]\nat = \"2\" # n\n# of art\n\n# of doc\n[[doc]]\nid = \"d\"\n"
        val placed = rows.replace("# of art\n", "# of art\n\n[[art]]\nat = \"A\"\n")
        check(rows, "art[2]", a, placed)
        val option = "[[choice]]\nat = \"Q\"\n  [[choice.option]]\n    at = \"1\"\n[[choice]]\nat = \"R\"\n"
        val added = option.replace("\"1\"\n", "\"1\"\n  [[choice.option]]\n    at = \"A\"\n")
        check(option, "choice[0].option[1]", a, added)
        check(option, "choice[1].option[0]", a, "$option[[choice.option]]\nat = \"A\"\n")
        val rowsInRow = "regions = [{ id = 'r' }]"
        check(
            "[[art]]\nid = \"a\"\n",
            "art[1]",
            rowsInRow,
            "[[art]]\nid = \"a\"\n\n[[art]]\n[[art.regions]]\nid = \"r\"\n",
        )
        check("a = [\n  { b = 1 }, # n\n]\n", "a[1]", "b = 2", "a = [\n  { b = 1 }, # n\n  { b = 2 },\n]\n")
    }

    @Test
    fun theTopOfTheFileTakesCellsAndNamedBlocks() {
        val file = "# head\n\n# of a\n[[a]]\nb = 1\n"
        check(file, "", "c = 1", "# head\n\nc = 1\n\n# of a\n[[a]]\nb = 1\n")
        check("# of a\n[[a]]\nb = 1\n", "", "c = 1", "c = 1\n\n# of a\n[[a]]\nb = 1\n")
        check("[tone.anna]\na = 1\n", "tone.zoe", "a = 2", "[tone.anna]\na = 1\n[tone.zoe]\na = 2\n")
        check("[tone]\nanna = 1\n", "tone", "zoe = 2", "[tone]\nanna = 1\nzoe = 2\n")
    }

    @Test
    fun whatHasNoPlaceIsRefusedInWords() {
        val file = "# head\n[[choice]]\nat = \"A\"\n[[choice.option]]\nat = \"B\"\n[tone.anna]\na = 1\n"
        refused(file, "choice[2]", "at = 'C'", "There is no row 'choice[2]'", FIRST)
        refused(file, "choice[0].at", "x = 1", "There is no row", LINE_OF_AT)
        refused(
            file,
            "choice[0]",
            "option = []",
            "takes nothing out of 'choice.option'",
            LINE_OF_ROW,
        )
        refused(file, "choice[0]", "option = 1", "takes nothing out", LINE_OF_ROW)
        refused(file, "tone", "a = 1", "'tone' has no line of its own", LINE_OF_TONE)
        refused(file, "choice[0]", "nth = 2028-02-29", "This has no place", LINE_OF_ROW)
        assertEquals(
            LINE_OF_ROW,
            put("a = 1\nb =\n", "", "a = 2")
                .problemsOrEmpty()
                .first()
                .ref
                ?.line,
        )
    }

    @Test
    fun aStrokeRefusesAFileThatChangedAboveIt() {
        val old = "[[a]]\nb = 1\n[[a]]\nb = 1\n"
        val new = put(old, "a[1]", "b = 2").getOrNull().orEmpty()
        val stroke = Stroke.between(old, new)
        assertEquals("1" to "2", stroke.old to stroke.new)
        assertEquals(new, stroke.on(old).getOrNull())
        assertEquals("$old# more\n", stroke.undo("$new# more\n").getOrNull())
        assertNull(stroke.undo("\n$new").getOrNull())
        assertNull(stroke.undo(old).getOrNull())
        assertEquals(
            LAST_LINE,
            stroke
                .undo(old)
                .problemsOrEmpty()
                .single()
                .ref
                ?.line,
        )
    }

    private companion object {
        const val FILES = 6
        const val FIRST = 1
        const val LINE_OF_ROW = 2
        const val LINE_OF_AT = 3
        const val LAST_LINE = 4
        const val LINE_OF_TONE = 6
    }
}
