package studio.apps.files

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.apps.files.archive.ArchiveThread
import studio.apps.files.archive.focusLine
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.highlighted
import studio.apps.files.doc.savedLines
import studio.apps.files.list.FileHit
import studio.apps.files.list.FileQueries
import studio.apps.files.list.FilesList
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogTable
import studio.apps.files.log.withMatch
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.Target
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FileRouteTest {
    private val date = StoryDate(YEAR, FIRST, FIRST)
    private val origin = FileOrigin(SeasonId("s"), FIRST)
    private val thread = ThreadId("desk")
    private val document = file("notes", FileContent.Document("doc", origin, FOUR))
    private val archive = file("dispatch", FileContent.OldChat(thread))
    private val log = file("register", FileContent.Log("ledger", origin))
    private val directory = FileDirectory(listOf(FileFolder("work", "Work")), listOf(document, archive, log))

    private val template = DocTemplates.resolve("typewriter")
    private val pages = listOf("First\nSecond", "Arrival desk\nArrival").map { TypedPage(template, listOf(it)) }
    private val start = StoryInstant(date, StoryClock(NOON))
    private val history =
        listOf("First", "Arrival receipt", "Arrival").mapIndexed { index, text ->
            val time = start + index * DAY
            SeedEntry((index - THREE).toLong(), thread, time, ContactId("clerk"), text)
        }
    private val days = ArchiveThread(history) { it.at.date }.days
    private val rows = listOf(LogEntry(start.clock, "Open"), LogEntry(StoryClock(NOON.inc()), "Arrival"))
    private val lookup =
        FileQueries(EmptyCoroutineContext) { file ->
            when (file) {
                document -> pages.flatMap { page -> page.lines.map { it.text } }
                archive -> days.flatMap { day -> day.messages.map { it.text } }
                log -> rows.map { it.time.format() + " " + it.text }
                else -> error("unknown file")
            }
        }.forDirectory(directory)

    @Test
    fun logSearchIncludesEveryDisplayedCellButDiscardsAnIncompleteRow() =
        runBlocking {
            val legacy = """{"rows":[{"time":"12:00","text":"Open"}]}"""
            val before = LogTable.read(Json.parseToJsonElement(legacy).jsonObject)
            assertTrue(before.columns.isEmpty())
            assertEquals(listOf(rows.first()), before.rows.toList())
            val data =
                """{"columns":["Gate","Desk"],"rows":[
                    |{"time":"12:00","text":"Open","cells":["West","Red"]},
                    |{"time":"12:01","text":"Arrival","cells":["East","Blue"]}]}
                """.trimMargin()
            val table = LogTable.read(Json.parseToJsonElement(data).jsonObject)
            assertEquals(listOf("Gate", "Desk"), table.columns.toList())
            assertEquals(
                listOf("East", "Blue"),
                table.rows
                    .last()
                    .columns
                    .toList(),
            )
            val search = FileQueries(EmptyCoroutineContext) { file -> if (file === log) table.lines else emptyList() }
            val hit =
                search
                    .forDirectory(directory)("east blue")
                    .values
                    .flatten()
                    .single()
            assertEquals(log.id, hit.file.id)
            assertEquals(rows.size, hit.line)
            val broken = data.replace(",\"Blue\"", "")
            assertTrue(LogTable.read(Json.parseToJsonElement(broken).jsonObject).rows.isEmpty())
        }

    @Test
    fun savedRowsAreFrozenAndOnlySuppressActionsInTheMatchingFile() {
        val pins = mutableListOf(Target.Line(document.id, FIRST), Target.Line(AssetId("other"), THREE))
        val saved = pins.savedLines(document.id)
        pins.add(Target.Line(document.id, THREE))
        assertEquals(setOf(FIRST), saved.toSet())
        assertEquals(setOf(FIRST, THREE), pins.savedLines(document.id).toSet())
    }

    @Test
    fun contentSearchOpensFirstLogicalMatchWithoutSelectingAnAnswer() =
        runBlocking {
            val matches = lookup("arrival").values.flatten()
            assertEquals(THREE, matches.size)
            val chosen = mutableMapOf<AssetId, FileHit>()
            val projected = FilesList.project(directory.files, FileDef::id) { true }
            val page =
                FilesPlugin.Page(projected) {
                    chosen[it.file.id] = it
                    true
                }
            assertFalse(page.open(FileHit(document.copy(), FIRST, "arrival")))
            assertTrue(matches.all(page::open))
            val where = checkNotNull(chosen.getValue(document.id).documentLocation())
            assertEquals(THREE, where.line)
            assertEquals("arrival", where.search)
            val focus = checkNotNull(days.focusLine(chosen.getValue(archive.id).line))
            assertEquals(history[FIRST].seq, focus.seq)
            assertEquals(THREE, focus.index)
            val marked = rows.withMatch(chosen.getValue(log.id).line)
            assertEquals(rows[FIRST].text, marked.single { it.matched }.text)
            assertTrue(rows.none { it.matched })
            assertNull(
                lookup("register")
                    .values
                    .flatten()
                    .single()
                    .line,
            )
            assertTrue(lookup("concealed").isEmpty())
        }

    @Test
    fun foldedTermsHighlightOnlyMatchingWordsAndPreserveThePagePrefix() {
        val line = TypedPage(template, listOf("Café at noon")).lines.single()
        val display = line.highlighted("cafe no", Color.Cyan)
        assertEquals(line.prefix + line.text, display.text)
        val marked = display.spanStyles.map { display.text.substring(it.start, it.end) }
        assertEquals(listOf("Café", "noon"), marked)
        assertTrue(line.highlighted(null, Color.Cyan).spanStyles.isEmpty())
    }

    private fun file(
        id: String,
        source: FileContent,
    ) = FileDef(AssetId(id), FileDetails("work", id, date), source, FileVisibility.Always)

    private companion object {
        const val YEAR = 2026
        const val FIRST = 1
        const val THREE = 3
        const val FOUR = 4
        const val NOON = 720
        const val DAY = 1_440L
    }
}
