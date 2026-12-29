package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.bindFiles
import studio.script.compiler.checkBoundSeason
import studio.script.compiler.emit.AssetManifest
import studio.script.model.ir.FileContent
import studio.script.model.ir.LogRowTarget
import studio.script.model.story.LaneId
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

internal class CallRecordBookTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val title by lazy { SmallTitle(temp.root.toPath(), listOf(SCRIPT), files = FILES) }
    private val start = StoryInstant(StoryDate(YEAR, MONTH, DAY), StoryClock(EVENING))

    @Test
    fun sixtyRowsGiveSixtyLogRowsAndSixtyFacts() {
        val rows = List(MANY) { row(it, "out", ", length = \"$it:59\"", if (it.even()) "Tower 1" else "Tower 2") }
        val book = title.book(record(rows))
        val tree = book.papers(title.tree)
        val season = checkBoundSeason(title.source, tree, SeedBinding.compileTitle(title.source, listOf(tree)))
        val pack = book.bind(season.episodes.single().pack)
        val log = assertNotNull(FileContent.Log.Table.read(pack.direction["log.red-calls"]))
        assertEquals(listOf("Number", "Length", "Tower"), log.columns)
        assertEquals(List(MANY) { start.plus(it * STEP).clock }, log.rows.map { it.time })
        assertEquals("out · +44 001 · 4:59 · Tower 1", log.rows[FIFTH].label)
        val files = title.source.bindFiles(listOf(season), AssetManifest.collect(title.source), false)
        val file = assertNotNull(files.getOrNull()).files.single()
        assertEquals("red-calls", assertIs<FileContent.Log>(file.source).id)

        val facts = assertNotNull(book.table(title.episode(NEXT))).facts
        assertEquals(List(MANY) { LogRowTarget(AssetId("red-list"), it.inc()) }, facts.map { it.source })
        assertEquals(List(MANY) { start + it * STEP }, facts.map { it.at })
        assertEquals(List(MANY) { it }, facts.map { it.lasts })
        assertEquals(List(MANY) { PlaceId("west-library").takeIf { _ -> it.even() } }, facts.map { it.place })
        assertEquals(setOf(LaneId("red-phone")), facts.map { it.lane }.toSet())
    }

    @Test
    fun aRecordVouchesForWholeMinutesAndPassesMidnightOnce() {
        val rows =
            listOf(
                "{ time = \"23:50\", way = \"in\", number = \"+44 001\", length = \"4:32\", tower = \"Tower 1\" }",
                "{ time = \"23:59\", way = \"missed\", number = \"+44 001\" }",
                "{ time = \"00:10\", way = \"out\", number = \"+44 001\", length = \"0:40\" }",
                "{ time = \"9:10\", way = \"out\", number = \"+44 001\", length = \"1:04:32\" }",
            )
        val facts = assertNotNull(title.book(record(rows)).table(title.episode(NEXT))).facts
        val said = facts.joinToString { "${it.at.date.day} ${it.at.clock} for ${it.lasts}" }
        assertEquals("28 23:50 for 4, 28 23:59 for 0, 29 00:10 for 0, 29 09:10 for 64", said)
        assertEquals(listOf(PlaceId("west-library"), null, null, null), facts.map { it.place })
    }

    @Test
    fun aRecordThatCannotBeTrueIsNamedAtItsRow() {
        val good = List(LATE) { row(it, "out", MINUTE, "Tower 1") }
        val wrong =
            listOf(
                Triple(
                    record(good).replace("of = \"red-phone\"", "of = \"nell\""),
                    "of = \"nell\"",
                    "speaks for a phone",
                ),
                Triple(record(good).replace("id = \"red-calls\"", "id = \"gone\""), "id = \"gone\"", "log = \"gone\""),
                Triple(
                    record(good).replace("\"Tower 1\" =", "\"Tower1\" ="),
                    "\"Tower1\" =",
                    "No row names \"Tower1\"",
                ),
            ) +
                listOf(
                    row(NEXT, "out", MINUTE, "Tower 1") to "Put the rows in the order of time",
                    row(LATE, "missed", MINUTE, "Tower 1") to "has no length",
                    row(LATE, "sent", MINUTE, "Tower 1") to "out, in or missed",
                    row(LATE, "out", ", length = \"1:60\"", "Tower 1") to "as in 4:32",
                    row(LATE, "out", "", "Tower 1") to "length = \"4:32\"",
                ).map { (last, words) -> Triple(record(good + last), last, words) }
        for ((book, line, words) in wrong) {
            val problem = title.read(book).problemsOrEmpty().single()
            assertEquals(TimelineCodes.INVALID, problem.code)
            assertContains(problem.at(book).first, words)
            assertContains(problem.at(book).second, line)
        }
    }

    private fun Int.even() = this and NEXT != NEXT

    private fun row(
        index: Int,
        way: String,
        length: String,
        tower: String,
    ) = "{ time = \"${start.plus(
        index * STEP,
    ).clock}\", way = \"$way\", number = \"+44 001\"$length, tower = \"$tower\" }"

    private fun record(rows: List<String>) =
        """
        [[lane]]
        id = "red-phone"
        name = "The red phone"
        [[calls]]
        id = "red-calls"
        of = "red-phone"
        places = { "Tower 1" = "West Library" }
        rows = [
        """.trimIndent() +
            rows.joinToString("") {
                "\n$it,"
            } + "\n]\n"

    private companion object {
        const val MINUTE = ", length = \"1:00\""
        const val MANY = 60
        const val NEXT = 1
        const val LATE = 3
        const val STEP = 11L
        const val FIFTH = 4
        const val YEAR = 2028
        const val MONTH = 2
        const val DAY = 28
        const val EVENING = 1080
        const val SCRIPT = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 20:00 · You are at West Library · the lamps go out
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val FILES = """
            [[folder]]
            id = "papers"
            name = "Papers"
            [[file]]
            id = "red-list"
            folder = "papers"
            name = "Calls of the red phone"
            kind = "log"
            date = "28 Feb 2028"
            log = "red-calls"
            visibleFrom = "always"
        """
    }
}
