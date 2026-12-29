package studio.engine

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
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AppDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Target
import studio.testkit.Bench
import java.util.Locale

class AppFilterTest {
    private val chat = AppDef(AppId("first"), "chat", "First", AssetId("round"))
    private val messages = AppDef(AppId("second"), "messages", "Second", AssetId("square"))
    private val files = AppDef(AppId("third"), "files", "Third")
    private val left = Conversation(2, ThreadId("left"))
    private val right = Conversation(2, ThreadId("right"))
    private val service = Conversation(2, ThreadId("service"))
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
            .plus(row(Conversation(2, ThreadId("other")), 5), "blue stone")
            .plus(row(Conversation(2, ThreadId("unknown")), 6), "blue stone")

    @Test
    fun customHostsSupplyLabelsAndGlyphsAndChipsIntersectExistingFilters() {
        val request = Query<Conversation>("“blue stone”")
        val results = filter.query(mini, request)
        assertEquals(listOf(messages, chat, messages), results.map { it.app })
        assertEquals(listOf(1, 2), results.first().hit.offsets)
        assertEquals(listOf(3L, 2L), filter.query(mini, request, messages.id).map { it.hit.entry.location.seq })
        assertEquals(chat.icon, filter.query(mini, request, chat.id).single().app.icon)
        assertTrue(filter.query(mini, request, AppId("messages")).isEmpty())
        val local = request.copy(filters = SearchFilters(contexts = setOf(left)))
        assertTrue(filter.query(mini, local, messages.id).isEmpty())
        val sent = request.copy(filters = SearchFilters(senders = setOf(ContactId("other"))))
        assertTrue(filter.query(mini, sent).isEmpty())
        val history = request.copy(filters = SearchFilters(fields = setOf(SearchField.HISTORY)))
        assertEquals(service, filter.query(mini, history).single().hit.entry.location.context)
    }

    @Test
    fun serviceLosesOnlyWithinTheSameRankAndNeverReordersTime() {
        val results = filter.query(mini, Query("blue stone"))
        assertEquals(listOf(3L, 1L, 2L, 4L), results.map { it.hit.entry.location.seq })
        assertEquals(Rank.PREFIX, results.last().hit.rank)
        val span = Query<Conversation>("", StoryInstant(1), StoryInstant(3))
        assertEquals(listOf(left, service, right), filter.query(mini, span).map { it.hit.entry.location.context })
        assertEquals(listOf(2L, 3L), filter.query(mini, span, messages.id).map { it.hit.entry.location.seq })
        assertTrue(filter.query(mini, span.copy(from = StoryInstant(4))).isEmpty())
    }

    @Test
    fun bothMessengersUseTheSameMessageTargetAndHeldPinForAnswerAndProof() {
        for ((app, room, seq) in listOf(Triple(messages, right, 3), Triple(chat, left, 1))) {
            val route = filter.query(mini, Query("\"blue stone\""), app.id).first().message()!!
            val save = route.save(2)!!
            assertEquals(Input.SavePin(room.thread, seq), save)
            val direct = route.answer(2, 7)!!
            assertEquals(Target.Message(room.thread, ""), direct.target)
            assertEquals(seq, direct.seq)
            val pin = PlayerPin(save.thread, save.seq, 2)
            assertNull(filter.open(pin, emptySet()))
            assertNull(filter.open(pin, setOf(pin.copy(episode = 1))))
            val reopened = filter.open(pin, setOf(pin))!!
            assertEquals(app, reopened.app)
            assertEquals(route, reopened)
            val answer = Input.Submit(7, reopened.source)
            assertEquals(direct.copy(saved = true, episode = 2), answer)
            assertEquals(pin, playerEvidence(Input.Present(8, reopened.source).pin.value))
        }
    }

    @Test
    fun earlierSnapshotsStayBlindAndArchivedSequencesNeverAddressLiveItems() {
        val archived = right.copy(episode = 1)
        val index = mini.withHistory { sequenceOf(row(archived, 3) to "old") }.plus(row(right, 7), "later")
        assertTrue(filter.query(mini, Query("later")).isEmpty())
        assertEquals(7, filter.query(index, Query("later")).single().message()!!.source.seq)
        val route = filter.query(index, Query("old")).single().message()!!
        assertEquals(PlayerPin(right.thread, 3, 1), route.source)
        assertNull(route.save(2))
        assertNull(route.answer(2, 7))
        val invalid = mini.plus(row(left, 9, SearchField.PILL), "invalid")
            .plus(row(right, Int.MAX_VALUE.toLong() + 1), "invalid")
        assertEquals(listOf(null, null), filter.query(invalid, Query("invalid")).map { it.message() })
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
        var count = 0
        val ms = Bench.medianMs(15, 31) { count = filter.query(season, Query("one two three")).size }
        assertEquals(5_000, count)
        System.out.printf(Locale.ROOT, "messenger_search_ms=%.5f%n", ms)
        assertTrue("Season median was $ms ms", ms < 10.0)
    }
}
