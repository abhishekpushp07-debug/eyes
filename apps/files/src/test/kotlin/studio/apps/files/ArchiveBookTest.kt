package studio.apps.files

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import studio.apps.files.archive.ArchiveBook
import studio.apps.files.archive.ArchiveShelf
import studio.apps.files.archive.ArchiveShelves
import studio.apps.files.archive.ArchiveThread
import studio.apps.files.archive.BookRow
import studio.apps.files.archive.RevealedArchive
import studio.apps.files.archive.openSession
import studio.apps.files.list.FilesList
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import java.util.concurrent.Executors
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTimedValue

@Suppress("MagicNumber") // Dates, line numbers and limits written where they are read.
internal class ArchiveBookTest {
    private val date = StoryDate(2024, 1, 30)
    private val thread = ThreadId("older")
    private val file =
        FileDef(AssetId("box"), FileDetails("a", "A", date), FileContent.OldChat(thread), FileVisibility.Always)
    private val listed = FilesList.project(listOf(file), FileDef::id) { true }

    private fun entries(
        count: Int,
        gap: Long,
    ) = List(count) { index ->
        val at = StoryInstant(date, StoryClock(600)) + index * gap
        SeedEntry((index - count).toLong(), thread, at, ContactId("clerk"), "Entry $index")
    }

    private fun book(entries: List<SeedEntry>) = ArchiveBook(ArchiveThread(entries) { it.at.date }.days)

    private fun shelf(
        background: CoroutineDispatcher,
        bind: () -> Unit = {},
    ) = ArchiveShelf(background) { file, alive ->
        bind()
        RevealedArchive.open(file.id, { listed }, alive) { entries(8, 720) }
    }

    @Test
    fun rowsAreDaysAndMessagesInTheirOrderAndEveryKeyIsItsOwn() {
        val book = book(entries(8, 720))
        val drawn =
            book.rows.map { row ->
                when (row) {
                    is BookRow.Day -> row.date.format()
                    is BookRow.Message -> "${row.line} ${row.entry.text}"
                }
            }
        assertEquals(listOf("30 Jan 2024", "1 Entry 0", "2 Entry 1", "31 Jan 2024", "3 Entry 2"), drawn.take(5))
        assertEquals(book.rows.size, book.rows.distinctBy { it.key }.size)
        assertEquals(List(8) { "Entry $it" }, book.lines)
        assertEquals(4, book.row(3))
        assertNull(book.row(0))
        assertNull(book.row(9))
    }

    @Test
    fun theStripNamesEachMonthOnceAndKnowsWhereTheReaderIs() {
        val book = book(entries(8, 720))
        assertEquals(listOf("Jan 2024", "Feb 2024"), book.months.map { it.label })
        val second = book.months.last().row
        assertEquals("1 Feb 2024", (book.rows[second] as BookRow.Day).date.format())
        assertEquals(listOf(0, 0, 1, 1), listOf(0, second - 1, second, book.rows.lastIndex).map(book::month))
        assertEquals(2, book(entries(3, 200 * 1_440)).months.size.coerceAtMost(2))
        assertTrue(book(emptyList()).months.isEmpty())
    }

    @Test
    fun aBookOpensAtItsFirstPageAndLaterWhereItWasLeft() {
        val book = book(entries(8, 720))
        assertEquals(0, book.row(null as ScrollAnchor?))
        assertEquals(ScrollAnchor(-6, 12), book.place(4, 12))
        for (row in book.rows.indices) {
            val place = assertNotNull(book.place(row, 0))
            val back = book.row(place)
            assertTrue(back == row || (back == row - 1 && book.rows[back] is BookRow.Day))
            if (book.rows[row] is BookRow.Message) assertEquals(row, book.row(assertNotNull(book.place(row, 5))))
        }
        assertNull(book.place(book.rows.size, 0))
        assertEquals(0, book.row(ScrollAnchor(-99, 3)))
    }

    @Test
    fun aBookIsBoundOnceAndNeverOnTheThreadThatDraws() {
        val threads = mutableListOf<String>()
        Executors.newSingleThreadExecutor { Thread(it, "binder") }.asCoroutineDispatcher().use { background ->
            val shelf = shelf(background) { threads.add(Thread.currentThread().name) }
            runBlocking {
                assertNull(shelf.ready(file.id))
                val first = assertNotNull(shelf.open(file))
                first.place = ScrollAnchor(-3, 1)
                assertSame(first, shelf.open(file))
                assertSame(first, shelf.ready(file.id))
                assertSame(first, shelf.read(file))
                val shelves = ArchiveShelves { shelf(background) }
                assertSame(shelves.of(1), shelves.of(1).also { it.open(file) })
                assertNull(shelves.of(2).ready(file.id))
            }
        }
        assertEquals(1, threads.size)
        assertTrue(threads.single().startsWith("binder"))
    }

    @Test
    fun aBookClosedBeforeItIsReadyDropsItsWork() =
        runTest {
            var asked = 0
            val waiting = shelf(StandardTestDispatcher(testScheduler)) { asked++ }
            val reader = launch { waiting.open(file) }
            testScheduler.runCurrent()
            assertEquals(1, asked)
            val late = shelf(StandardTestDispatcher(testScheduler)) { asked++ }
            val gone = launch { late.open(file) }
            gone.cancel()
            testScheduler.advanceUntilIdle()
            assertEquals(1, asked)
            assertNull(late.ready(file.id))
            reader.join()
            // Half way through, the next day of messages is not bound any more.
            val pages = ArchiveThread(entries(8, 720)) { it.at.date }.days
            var days = 0
            assertFailsWith<CancellationException> {
                ArchiveBook(pages) { if (++days == 2) throw CancellationException() }
            }
            assertEquals(2, days)
        }

    @Test
    fun twoThousandMessagesAreReadyLongBeforeTheReaderNotices() {
        val times =
            List(5) { round ->
                val history = entries(2_000, 263 + round.toLong())
                playing(history).use { run ->
                    val session = run.director
                    val shelf =
                        ArchiveShelf(Dispatchers.Default) { file, alive ->
                            RevealedArchive.openSession(file.id, session, alive) { listed }
                        }
                    val (reading, time) = measureTimedValue { runBlocking { shelf.open(file) } }
                    assertEquals(2_000, assertNotNull(reading).book.lines.size)
                    time
                }
            }
        System.out.appendLine(
            "\nmedian ${times.sorted()[2]} of five books of 2,000 messages, the first ${times.first()}",
        )
        assertTrue(times.max() < 300.milliseconds)
    }

    private fun playing(history: List<SeedEntry>): VirtualDirector<TitleSession, *> {
        val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList(), apps = emptyList())
        val people = listOf(Contact(ContactId("self"), "P", kind = ContactKind.ME), Contact(ContactId("clerk"), "C"))
        val cast = Cast(people, listOf(ThreadDef(thread, "A", ThreadKind.ARCHIVE, "A", AppId("chat"))))
        val title =
            TitlePack(
                manifest,
                cast,
                emptyMap(),
                CatalogEntry.from(manifest),
                emptyMap(),
                emptyMap(),
                false,
                seeds = SeedHistory(history),
            )
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("B")))
        val header = PackHeader(manifest.id, SeasonId("s"), 1, "", date, "")
        val pack = EpisodePack(header, listOf(Op.Ask(0), Op.Lock("", true)), listOf(ask))
        val run =
            VirtualDirector(
                { scope, time ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, pack, time, dispatcher = dispatcher)
                },
                { it.state },
            )
        run.director.intent(Intent.SetPace(Pace.INSTANT))
        run.director.intent(Intent.Unlock())
        run.advanceUntilIdle()
        return run
    }
}
