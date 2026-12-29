package studio.apps.ledger

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.apps.ledger.book.NotebookMemory
import studio.apps.ledger.book.NotebookPage
import studio.apps.ledger.book.SignedNotebook
import studio.apps.ledger.page.PageBox
import studio.apps.ledger.page.PageRun
import studio.engine.query.NotebookPage as Archive
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

@Suppress("MagicNumber")
internal class SignedNotebookTest {
    val key = EpisodeKey(TitleId("test"), SeasonId("s1"), 6)

    // The public selector has an engine-only constructor. Never manufacture pages in the app.
    fun archive(
        day: Int,
        number: Int = 0,
        episode: EpisodeKey = key.copy(episode = day),
        words: List<String>? = listOf("Café $day", "?"),
        bank: List<String> = words.orEmpty(),
        lines: List<List<String?>> = listOf(listOf("A ", null), listOf("B ", null)),
        date: StoryDate = StoryDate(2032, 1, day),
    ): Archive {
        val ctor = Archive::class.java.declaredConstructors.single { it.parameterCount == 4 }
        val location = ctor.parameterTypes.first().declaredConstructors.single().newInstance(episode, number, date)
        return ctor.newInstance(
            location, lines.map { it.toPersistentList() }.toPersistentList(),
            bank.toPersistentList(), words?.toPersistentList(),
        ) as Archive
    }

    val all = listOf(3, 4, 6, 1, 5).map { archive(it) }
    val book = checkNotNull(SignedNotebook.from(key, all))

    @Test fun absentIsDistinctFromUnknownAndUnverified() {
        assertEquals(listOf(6, 5, 4, 3, 1), book.pages.map { it.episode })
        assertEquals("A Café 5\nB ?", book.previous()?.signed?.text)
        assertEquals(archive(5).text, book.previous()?.signed?.text)
        assertNull(SignedNotebook.from(key, null))
        assertNull(checkNotNull(SignedNotebook.from(key.copy(episode = 3), listOf(archive(1)))).previous())
        assertTrue(checkNotNull(SignedNotebook.from(key, emptyList())).pages.isEmpty())
    }

    @Test fun chipRequiresOriginalHandleAndExactAddress() {
        val multi = checkNotNull(SignedNotebook.from(key, all + archive(5, 10)))
        assertNull(multi.previous())
        assertNull(multi.previous(1))
        val target = checkNotNull(multi.previous(10))
        assertEquals("test/s1/5/10", target.signed.id)
        assertSame(target, multi.fromChip(target, 6, 5, target.signed.id))
        assertNull(multi.fromChip(target, 6, 5, "test/s1/5/0"))
        assertNull(multi.fromChip(target, 5, 5, target.signed.id))
        val old = checkNotNull(book.previous())
        assertNull(multi.fromChip(old, 6, 5, old.signed.id))
        book.withdraw()
        assertNull(book.fromChip(old, 6, 5, old.signed.id))
    }

    @Test fun rejectsDraftAmbiguityFutureWrongScopeAndUnselectedVocabulary() {
        for (page in listOf(
            archive(4, words = null), archive(3, -1), archive(7), archive(4, words = listOf("?")),
            archive(1, episode = key.copy(title = TitleId("other"))),
            archive(3, episode = key.copy(season = SeasonId("s2"))),
            archive(3, bank = listOf("other", "?")),
        )) assertNull(SignedNotebook.from(key, listOf(page)))
        assertNull(SignedNotebook.from(key, all + archive(5)))
    }

    @Test fun searchRefusesRewrittenMissingOrDuplicateSources() = runBlocking {
        for (replacement in listOf(
            all.dropLast(1), all.dropLast(1) + archive(3),
            all.dropLast(1) + archive(5, date = StoryDate(2032, 2, 1)),
            all.dropLast(1) + archive(5, words = listOf("5", "?"), lines = listOf(listOf("A Café ", null), listOf("B ", null))),
        )) {
            val visit = checkNotNull(SignedNotebook.from(key, all))
            assertTrue(visit.search("cafe") { if (it.isEmpty()) replacement else all }.isEmpty())
            assertTrue(visit.pages.isEmpty())
        }
    }

    @Test fun withdrawalDuringSearchStopsFurtherReadsAndInvalidatesOldLayout() = runBlocking {
        val old = checkNotNull(book.previous())
        var reads = 0
        repeat(2) {
            assertTrue(book.search("?") {
                reads++
                book.withdraw()
                all
            }.isEmpty())
        }
        assertEquals(1, reads)
        assertNull(book.layout(old, 320, 600, 40, { 12 }, { 60 }))
    }

    @Test fun measuredReadOnlyLayoutKeepsThirteenBlanksInOrder() {
        val words = List(13) { if (it == 12) "?" else "unit $it" }
        val lines = words.chunked(4).map { row -> row.flatMap { listOf("A ", null) } }
        val view = checkNotNull(SignedNotebook.from(key, listOf(archive(5, words = words, lines = lines))))
        val page = view.pages.single()
        val boxes = checkNotNull(view.layout(page, 320, 600, 40, { 16 }, { it.length * 10 }))
        val blanks = boxes.filter { it.run is PageRun.Blank }
        assertEquals(words.indices.toList(), blanks.map { (it.run as PageRun.Blank).position })
        assertEquals(setOf(70), blanks.map { it.widthPx }.toSet())
        assertEquals(words, page.words)
        assertNull(view.layout(page, 320, 600, 40, { view.withdraw(); 16 }, { 60 }))
    }

    private val past = all.filter { it.episode != key }.sortedByDescending { it.episode.episode }
    private val live = all.filter { it.episode == key }
    private val history = (1..5).associate { day ->
        val episode = key.copy(episode = day)
        episode to { past.filter { it.episode == episode } }
    }

    @Test fun oneReadingPerEpisodeIncludingTheEmptyDay() = runBlocking {
        val calls = mutableListOf<Int>()
        val sources = history.mapValues { (episode, read) -> { calls.add(episode.episode); read() } }
        val visit = checkNotNull(SignedNotebook.corrected(key, past, live, sources) { true })
        assertEquals(listOf(5, 4, 3, 2, 1), calls)
        assertEquals(listOf(6, 5, 4, 3, 1), visit.pages.map { it.episode })
        val page = checkNotNull(visit.previous())
        assertSame(page, visit.fromChip(page, 6, 5, page.signed.id))
        assertEquals("A Café 5\nB ?", page.signed.text)
        assertSame(page, visit.search("cafe 5") { if (it.isEmpty()) all else listOf(past.first()) }.single())
        assertEquals(5, calls.size)
    }

    @Test fun rejectMissingUnverifiedOrForeignEmptyDayAndPastPageAsLive() {
        val empty = key.copy(episode = 2)
        assertNull(SignedNotebook.corrected(key, past, live, history - empty) { true })
        assertNull(SignedNotebook.corrected(key, past, live, history + (empty to { null })) { true })
        val wrong = history - empty + (empty.copy(season = SeasonId("s2")) to { emptyList<Archive>() })
        assertNull(SignedNotebook.corrected(key, past, live, wrong) { true })
        assertNull(SignedNotebook.corrected(key, past, past, history) { true })
    }

    @Test fun correctionCannotReplaceDropRepeatOrMoveASignature() {
        val day = key.copy(episode = 5)
        val original = past.first()
        for (pages in listOf(
            listOf(archive(5)), listOf(archive(5, words = listOf("changed", "?"))),
            emptyList(), listOf(original, original), listOf(past[1]),
        )) assertNull(SignedNotebook.corrected(key, past, live, history + (day to { pages })) { true })
        assertNull(SignedNotebook.corrected(key, past + archive(1, 1), live, history) { true })
    }

    @Test fun losingSelectionDuringFirstOrFinalReadRefusesTheWholeVisit() {
        for (stop in listOf(5, 1)) {
            var active = true
            val calls = mutableListOf<Int>()
            val sources = history.mapValues { (episode, read) ->
                {
                    calls.add(episode.episode)
                    if (episode.episode == stop) active = false
                    read()
                }
            }
            assertNull(SignedNotebook.corrected(key, past, live, sources) { active })
            assertEquals((5 downTo stop).toList(), calls)
        }
    }

    @Test fun selectorGraphHasNoResultOrAnswerKey() {
        val allowed = setOf(
            SignedNotebook::class.java, SignedNotebook.Companion::class.java,
            NotebookMemory::class.java, NotebookMemory.Companion::class.java, NotebookMemory.Page::class.java,
            NotebookPage::class.java, PageRun::class.java, PageBox::class.java,
            PageRun.Blank::class.java, PageRun.LineBreak::class.java, PageRun.Text::class.java,
        )
        val seen = mutableSetOf<Type>()
        fun visit(type: Type) {
            if (!seen.add(type) || type == String::class.java) return
            if (type is ParameterizedType) {
                assertTrue(type.rawType == List::class.java || type.rawType == Map::class.java)
                type.actualTypeArguments.forEach(::visit)
                return
            }
            val klass = type as Class<*>
            if (klass.isPrimitive || klass == Unit::class.java) return
            assertTrue(klass.name, klass in allowed)
            klass.declaredFields.filterNot { it.isSynthetic }.forEach {
                assertFalse(it.name.contains(Regex("correct|score|answer|result", RegexOption.IGNORE_CASE)))
                visit(it.genericType)
            }
            klass.declaredMethods.filterNot { it.isSynthetic }.forEach {
                if (it.returnType == Any::class.java && it.name == "search") {
                    assertTrue(it.genericParameterTypes.last().typeName.contains("NotebookMemory\$Page>"))
                } else visit(it.genericReturnType)
            }
        }
        visit(SignedNotebook::class.java)
        PageRun::class.java.declaredClasses.forEach(::visit)
        assertTrue(seen.containsAll(allowed))
    }
}
