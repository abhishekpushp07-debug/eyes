package studio.apps.ledger

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.apps.ledger.book.NotebookHost
import studio.apps.ledger.book.SignedNotebook
import studio.ui.phone.lock.EpisodeOpening
import studio.ui.phone.lock.EpisodeOpening.*

internal class NotebookHostTest {
    private val host = NotebookHost()
    private val fixture = SignedNotebookTest()
    private val key = fixture.key.copy(episode = 2)
    private val page = fixture.archive(1)
    private val pages = listOf(page)
    private val history = mapOf(page.episode to { pages })

    private fun open() = checkNotNull(host.begin().publish(key, pages, emptyList(), history) { true })

    @Test fun delayedDuplicateAndFailedReadCannotPublish() {
        val stale = host.begin()
        val next = host.begin()
        assertNull(stale.publish(key, pages, emptyList(), history) { error("stale lookup") })
        val failed = mapOf(page.episode to {
            assertNull(next.publish(key, pages, emptyList(), history) { error("duplicate lookup") })
            null
        })
        assertNull(next.publish(key, pages, emptyList(), failed) { true })
        assertNull(next.publish(key, pages, emptyList(), history) { error("retry") })
        val current = open()
        stale.withdraw()
        assertEquals(page.text, current.previous()?.signed?.text)
    }

    @Test fun replacementDuringFinalCheckKeepsOnlyTheNestedBook() {
        var checks = 0
        lateinit var nested: SignedNotebook
        val stale = host.begin().publish(key, pages, emptyList(), history) {
            if (++checks == 3) nested = open()
            true
        }
        assertNull(stale)
        assertEquals(page.text, nested.previous()?.signed?.text)
        host.withdraw()
        assertTrue(nested.pages.isEmpty())
    }

    @Test fun failedReplacementDuringMeasurementRetiresOpeningAndLayout() {
        val old = open()
        val shown = checkNotNull(old.previous())
        val opening = EpisodeOpening(
            2, "2032-01-02", Finished(1, null, PageKey(1, shown.signed.id)),
            Lexicon("prior", "page"), Notice("start", 1),
        )
        val target = checkNotNull(opening.openPage(opening.screen as Lock)).target
        assertSame(shown, old.fromChip(shown, 2, target.episode, target.id))
        var measures = 0
        assertNull(old.layout(shown, 320, 600, 40, { error("late measurement") }, {
            measures++
            assertNull(host.begin().publish(key, pages, emptyList(), history) { false })
            60
        }))
        assertEquals(1, measures)
        assertNull(old.fromChip(shown, 2, target.episode, target.id))
        val fresh = open()
        assertNull(fresh.fromChip(shown, 2, target.episode, target.id))
        val newPage = checkNotNull(fresh.previous())
        assertSame(newPage, fresh.fromChip(newPage, 2, target.episode, target.id))
    }

    @Test fun replacementDuringEitherSearchReadSuppressesStaleHits() = runBlocking {
        for (stop in 1..2) {
            val old = open()
            var reads = 0
            lateinit var next: SignedNotebook
            assertTrue(old.search("cafe") {
                if (++reads == stop) next = open()
                pages
            }.isEmpty())
            assertEquals(stop, reads)
            assertTrue(old.search("cafe") { error("retired lookup") }.isEmpty())
            assertSame(next.previous(), next.search("cafe") { pages }.single())
        }
    }

    @Test fun hostOnlyLeadsToTheCheckedSignedSelector() {
        val types = setOf(NotebookHost::class.java, NotebookHost.Visit::class.java)
        val allowed = types + SignedNotebook::class.java
        for (type in types) {
            val refs = type.declaredFields.map { it.type } + type.declaredMethods.map { it.returnType }
            for (ref in refs) assertTrue(ref.name, ref.isPrimitive || ref in allowed)
        }
    }
}
