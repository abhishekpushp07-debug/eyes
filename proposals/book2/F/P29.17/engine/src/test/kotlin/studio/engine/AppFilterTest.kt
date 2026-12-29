package studio.engine

import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.search.AppFilter
import studio.engine.search.Conversation
import studio.engine.search.Location
import studio.engine.search.Query
import studio.engine.search.Rank
import studio.engine.search.SearchEntry
import studio.engine.search.SearchField
import studio.engine.search.SearchFilters
import studio.engine.search.SearchIndex
import studio.engine.vm.Input
import studio.engine.vm.playerEvidence
import studio.engine.world.EpisodeKey
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.ThreadState
import studio.engine.world.drop
import studio.engine.world.save
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.Target
import studio.testkit.Bench
import java.util.Locale

class AppFilterTest {
    private val chat = AppDef(AppId("first"), "chat", "First", AssetId("round"))
    private val messages = AppDef(AppId("second"), "messages", "Second", AssetId("square"))
    private val files = AppDef(AppId("third"), "files", "Third")
    private val current = EpisodeKey(TitleId("example"), SeasonId("sample"), 2)
    private val left = Conversation(current, ThreadId("left"))
    private val right = Conversation(current, ThreadId("right"))
    private val service = Conversation(current, ThreadId("service"))
    private val sender = ContactId("peer")
    private val filter =
        AppFilter(
            listOf(chat, messages, files),
            listOf(
                ThreadDef(left.thread, "A", ThreadKind.CHAT, "A", chat.id),
                ThreadDef(right.thread, "B", ThreadKind.UNKNOWN_NUMBER, "B", messages.id),
                ThreadDef(service.thread, "C", ThreadKind.SMS, "C", messages.id),
                ThreadDef(ThreadId("other"), "D", ThreadKind.APP, "D", files.id),
            ),
            setOf(service.thread),
        )

    private fun row(room: Conversation, n: Long, field: SearchField = SearchField.MESSAGE) =
        SearchEntry(Location(room, n, field), StoryInstant(n), sender)

    private val mini =
        SearchIndex.empty<Conversation>()
            .plus(row(left, 1), "blue stone")
            .plus(row(service, 2, SearchField.HISTORY), "blue stone")
            .plus(row(right, 3), "a blue stone")
            .plus(row(left, 4), "blue stoner")
            .plus(row(Conversation(current, ThreadId("other")), 5), "blue stone")
            .plus(row(Conversation(current, ThreadId("unknown")), 6), "blue stone")

    private fun bubble(n: Int) = Item.Bubble(n, StoryInstant(n.toLong()), sender, Body.Text("blue stone"))

    private val threads = mapOf(
        left.thread to ThreadState(persistentListOf(bubble(1), bubble(4))),
        right.thread to ThreadState(persistentListOf(bubble(3), bubble(7))),
        service.thread to ThreadState(persistentListOf(bubble(2))),
    )
    private val view = filter.View(mini, current, Inventory(), threads)

    @Test
    fun customHostsSupplyLabelsAndGlyphsAndChipsIntersectExistingFilters() {
        val request = Query<Conversation>("“blue stone”")
        val results = view.query(request)
        assertEquals(listOf(messages, chat, messages), results.map { it.app })
        assertEquals(listOf(1, 2), results.first().hit.offsets)
        assertEquals(listOf(3L, 2L), view.query(request, messages.id).map { it.hit.entry.location.seq })
        assertEquals(chat.icon, view.query(request, chat.id).single().app.icon)
        assertTrue(view.query(request, AppId("messages")).isEmpty())
        val local = request.copy(filters = SearchFilters(contexts = setOf(left)))
        assertTrue(view.query(local, messages.id).isEmpty())
        val sent = request.copy(filters = SearchFilters(senders = setOf(ContactId("other"))))
        assertTrue(view.query(sent).isEmpty())
        val history = request.copy(filters = SearchFilters(fields = setOf(SearchField.HISTORY)))
        assertEquals(service, view.query(history).single().hit.entry.location.context)
    }

    @Test
    fun serviceLosesOnlyWithinTheSameRankAndNeverReordersTime() {
        val results = view.query(Query("blue stone"))
        assertEquals(listOf(3L, 1L, 2L, 4L), results.map { it.hit.entry.location.seq })
        assertEquals(Rank.PREFIX, results.last().hit.rank)
        val span = Query<Conversation>("", StoryInstant(1), StoryInstant(3))
        assertEquals(listOf(left, service, right), view.query(span).map { it.hit.entry.location.context })
        assertEquals(listOf(2L, 3L), view.query(span, messages.id).map { it.hit.entry.location.seq })
        assertTrue(view.query(span.copy(from = StoryInstant(4))).isEmpty())
    }

    @Test
    fun bothMessengersUseTheSameMessageTargetAndHeldPinForAnswerAndProof() {
        for ((app, room, seq) in listOf(Triple(messages, right, 3), Triple(chat, left, 1))) {
            val hit = view.query(Query("\"blue stone\""), app.id).first()
            val route = view.message(hit)!!
            val save = view.save(route)!!
            assertEquals(Input.SavePin(room.thread, seq), save)
            val direct = view.answer(route, 7)!!
            assertEquals(Target.Message(room.thread, ""), direct.target)
            assertEquals(seq, direct.seq)
            val pin = PlayerPin(save.thread, save.seq, 2)
            assertNull(view.open(pin))
            assertNull(view.present(route, 8))
            val held = Inventory().save(pin)
            val board = filter.View(mini, current, held, threads)
            assertNull(board.open(pin.copy(episode = 1)))
            val reopened = board.open(pin)!!
            assertEquals(app, reopened.app)
            assertEquals(route.source, reopened.source)
            assertNull(board.save(reopened))
            assertEquals(direct.copy(saved = true, episode = 2), board.answer(reopened, 7))
            assertEquals(pin, playerEvidence(board.present(reopened, 8)!!.pin.value))
            val dropped = filter.View(mini, current, held.drop(pin), threads)
            assertNull(dropped.open(pin))
            assertNull(dropped.present(reopened, 8))
            assertNull(dropped.answer(reopened, 7))
        }
    }

    @Test
    fun earlierSnapshotsStayBlindAndArchivedSequencesNeverAddressLiveItems() {
        val archived = right.copy(episode = current.copy(episode = 1))
        val index = mini.withHistory { sequenceOf(row(archived, 3) to "old") }.plus(row(right, 7), "later")
        val pin = PlayerPin(right.thread, 3, 1)
        val after = filter.View(index, current, Inventory().save(pin), threads)
        assertTrue(view.query(Query("later")).isEmpty())
        assertEquals(7, after.message(after.query(Query("later")).single())!!.source.seq)
        val route = after.message(after.query(Query("old")).single())!!
        assertEquals(pin, route.source)
        assertEquals(pin, after.open(pin)!!.source)
        assertNull(after.save(route))
        assertNull(after.answer(route, 7))
        assertNull(after.present(route, 8))
        val invalid = mini.plus(row(left, 9, SearchField.PILL), "invalid")
            .plus(row(right, Int.MAX_VALUE.toLong() + 1), "invalid")
        val bad = filter.View(invalid, current, Inventory(), threads)
        assertEquals(listOf(null, null), bad.query(Query("invalid")).map { bad.message(it) })
    }

    @Test
    fun restoreRetiresBothHitsAndActionsEvenWhenTheSameCoordinatesAreHeldAgain() {
        val pin = PlayerPin(right.thread, 3, 2)
        val held = Inventory().save(pin)
        val before = filter.View(mini, current, held, threads)
        val old = before.query(Query("stone"), messages.id).first()
        val route = before.message(old)!!
        val direct = view.message(view.query(Query("stone")).first())!!
        val restored = filter.View(mini, current, held, threads)
        assertNull(restored.message(old))
        assertNull(filter.View(mini, current, Inventory(), threads).save(direct))
        assertNull(restored.answer(route, 7))
        assertNull(restored.present(route, 8))
        assertEquals(Input.Present(8, pin), restored.present(restored.open(pin)!!, 8))
        val branch = SearchIndex.empty<Conversation>().plus(row(right, 3), "different")
        val replaced = filter.View(branch, current, held, threads)
        assertNull(replaced.message(old))
        assertNull(replaced.present(route, 8))
        assertTrue(replaced.query(Query("stone")).isEmpty())
    }

    @Test
    fun inventoryAloneCannotOpenAnUnrevealedAmbiguousOrDeletedMessage() {
        val pin = PlayerPin(right.thread, 3, 2)
        val held = Inventory().save(pin)
        val hidden = SearchIndex.empty<Conversation>()
        assertNull(filter.View(hidden, current, held, threads).open(pin))
        val duplicate = mini.plus(row(right, 3, SearchField.HISTORY), "duplicate")
        assertNull(filter.View(duplicate, current, held, threads).open(pin))
        for (items in listOf(
            ThreadState(),
            ThreadState(persistentListOf(bubble(1))),
            ThreadState(persistentListOf(Item.Deleted(bubble(3)))),
            ThreadState(persistentListOf(bubble(3), bubble(3))),
        )) {
            val board = filter.View(mini, current, held, threads + (right.thread to items))
            assertNull(board.open(pin))
            assertNull(board.message(board.query(Query("stone"), messages.id).first()))
        }
    }

    @Test
    fun anotherTitleSeasonOrFutureEpisodeCannotBackTheSamePin() {
        val pin = PlayerPin(right.thread, 3, 2)
        val foreign = listOf(
            current.copy(title = TitleId("other")),
            current.copy(season = SeasonId("other")),
            current.copy(episode = 3),
            current.copy(episode = 0),
        )
        val index = SearchIndex.rebuild(foreign.asSequence().map { row(right.copy(episode = it), 3) to "stone" })
        val board = filter.View(index, current, Inventory().save(pin), threads)
        assertTrue(board.query(Query("stone")).isEmpty())
        assertNull(board.open(pin))
    }

    @Test
    fun seasonQueryIncludesRankingAndAppProjection() {
        val rooms = listOf(left, right, service)
        val season = SearchIndex.rebuild(
            (1L..5_000L).asSequence().map {
                row(rooms[(it % rooms.size).toInt()], it) to
                    "one two three four five six seven eight nine ten eleven twelve item $it"
            },
        )
        val all = filter.View(season, current, Inventory(), threads)
        var count = 0
        val ms = Bench.medianMs(15, 31) { count = all.query(Query("one two three")).size }
        assertEquals(5_000, count)
        System.out.printf(Locale.ROOT, "messenger_search_ms=%.5f%n", ms)
        assertTrue("Season median was $ms ms", ms < 10.0)
    }
}
