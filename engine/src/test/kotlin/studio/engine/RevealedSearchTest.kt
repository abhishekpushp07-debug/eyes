package studio.engine

import studio.engine.director.RevealedWorld
import studio.engine.search.DisplayedText
import studio.engine.search.Query
import studio.engine.search.RevealedSearch
import studio.engine.search.SearchField
import studio.engine.search.SearchFilters
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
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
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RevealedSearchTest {
    private val a = OpContext.InThread(ThreadId("a"))
    private val b = OpContext.InThread(ThreadId("b"))
    private val contexts = setOf<Ctx>(a, b)
    private val actor = ContactId("other")
    private val date = StoryDate(YEAR, ONE, ONE)
    private val at = StoryInstant(date, StoryClock(MINUTE))
    private val pin = PinId("sample")
    private val title = makeTitle()
    private val episode = makeEpisode()
    private val left = takeBranch(ZERO)
    private val right = takeBranch(ONE)
    private val full = view(left)
    private val other = view(right)
    private val empty = RevealedSearch.empty()

    private fun makeTitle(): TitlePack {
        val manifest = TitleManifest(TitleId("screen"), "A", ONE, ONE, seasons = emptyList(), showActions = false)
        val contacts = listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME), Contact(actor, "Sender"))
        val threads = listOf(a, b).map { ThreadDef(it.id, it.id.value, ThreadKind.CHAT, "A", AppId("chat")) }
        return TitlePack(
            manifest,
            Cast(contacts, threads),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )
    }

    private fun makeEpisode(): EpisodePack {
        val route = listOf(OptionDef("A", flags = listOf(FlagId("LEFT"))), OptionDef("B"))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, route)
        val target = OptionDef("X", targets = listOf(Target.Message(a.id, "left")))
        val end = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "", null, listOf(target))
        val header = PackHeader(title.manifest.id, SeasonId("s"), ONE, "", date, "")
        val condition = assertNotNull(FlagExpr.parse("LEFT").getOrNull())
        val ops =
            listOf(
                Op.Ask(ZERO),
                Op.Enter(a),
                Op.Say(actor, Body.Text("early")),
                Op.JumpUnless(condition, RIGHT_OP),
                Op.Say(actor, Body.Text("left"), at),
                Op.Jump(JOIN_OP),
                Op.Say(actor, Body.Text("right"), at),
                Op.Enter(b),
                Op.Say(actor, Body.Media("voice", caption = "caption", transcript = "transcript"), at + ONE.toLong()),
                Op.Enter(a),
                Op.Narrate(listOf("visible", "later")),
                Op.Sys(SysEvent("ledger.open", mapOf("raw" to "internal"))),
                Op.Grant(pin, GrantMode.AUTO),
                Op.Say(actor, Body.Doc("document")),
                Op.Ask(ONE),
                Op.Lock("", true),
            )
        return EpisodePack(header, ops, listOf(ask, end), pins = listOf(PinDef(pin, "subject", "description")))
    }

    private fun takeBranch(option: Int): World {
        val initial = Vm.run(episode, World.start(title, episode))
        return assertNotNull(Vm.apply(episode, initial.world, Input.Choose(ZERO, option)).getOrNull()).world
    }

    private fun view(
        world: World,
        limit: Int = world.seq,
    ) = RevealedWorld(world, limit, episode)

    @Test
    fun extendingEachRevealIsEquivalentToRestoringAndDoesNotLeakAcrossForks() {
        var live = empty
        for (limit in ZERO..left.seq) {
            val view = view(left, limit)
            live = live.update(view, contexts)
            val rebuilt = empty.update(view, contexts)
            for (key in listOf("early", "left", "caption", "document", "right")) {
                assertEquals(rebuilt.query(Query(key)), live.query(Query(key)))
            }
            if (limit < left.seq) assertTrue(live.query(Query("document")).isEmpty())
            assertTrue(live.query(Query("right")).isEmpty())
        }
        val fork = live.update(other, contexts)
        assertTrue(fork.query(Query("left")).isEmpty())
        assertEquals(ONE, fork.query(Query("right")).size)
        assertEquals(ONE, live.query(Query("left")).size)
        assertTrue(live.update(view(left, ONE), contexts).query(Query("left")).isEmpty())
        assertTrue(live.update(full, setOf(a)).query(Query("caption")).isEmpty())
        assertTrue(live.update(full, emptySet()).query(Query("early")).isEmpty())
    }

    @Test
    fun undatedTextHasNoClockAndTimeRangesPreserveChronology() {
        val live = empty.update(full, contexts)
        val end = at + ONE.toLong()
        assertNull(
            live
                .query(Query("early"))
                .single()
                .entry.at,
        )
        assertTrue(live.query(Query("early", to = end)).isEmpty())
        val fields = listOf(SearchField.MESSAGE, SearchField.CAPTION, SearchField.FILE_NAME)
        val timed = live.query(Query("", from = at, to = end))
        assertEquals(fields, timed.map { it.entry.location.field })
        assertEquals(fields.size, live.countBetween(at, end))
        val filter = SearchFilters<Ctx>(contexts = setOf(b), senders = setOf(actor))
        assertEquals(
            SearchField.CAPTION,
            live
                .query(Query("cap", filters = filter))
                .single()
                .entry.location.field,
        )
        assertTrue(live.query(Query("left", filters = filter)).isEmpty())
    }

    @Test
    fun aVoiceThatWasTakenDownIsFoundNeitherByItsCaptionNorByTheWordsThatStoodOnTheScreen() {
        val media = full.items(b).filterIsInstance<Item.Bubble>().single()
        val shown = listOfNotNull(DisplayedText.transcript(b, media))
        val rows = contexts.associateWith(full::items)
        val before = empty.update(rows, shown)
        val down = mapOf<Ctx, Map<Int, String?>>(b to mapOf(media.seq to null))
        for (word in listOf("cap", "transcript")) {
            assertEquals(ONE, before.query(Query(word)).size)
            assertTrue(before.update(rows, shown, down).query(Query(word)).isEmpty())
        }
    }

    @Test
    fun partialNarrationAndReviewedLabelsRequireTheExactDisplayedRows() {
        val items = full.items(a)
        val row = items.filterIsInstance<Item.Narration>().single()
        val pill = items.filterIsInstance<Item.Pill>().single()
        val pinDrop = items.filterIsInstance<Item.PinDrop>().single()
        val media = full.items(b).filterIsInstance<Item.Bubble>().single()
        val labels =
            DisplayedText.pin(a, pinDrop, "subject", "description") +
                DisplayedText.pill(a, pill, "localized") +
                assertNotNull(DisplayedText.transcript(b, media))
        val initial = empty.update(full, contexts)
        for (hidden in listOf("visible", "localized", "transcript", "description", "subject", "internal")) {
            assertTrue(initial.query(Query(hidden)).isEmpty())
        }
        val first = assertNotNull(DisplayedText.narration(a, row, ONE))
        val both = assertNotNull(DisplayedText.narration(a, row, row.beats.size))
        val partial = initial.update(full, contexts, labels + first)
        assertTrue(partial.query(Query("later")).isEmpty())
        assertEquals(ONE, partial.query(Query("visible")).size)
        assertTrue(partial.query(Query("internal")).isEmpty())
        for (shown in listOf("localized", "transcript", "subject", "description")) {
            assertEquals(ONE, partial.query(Query(shown)).size)
        }
        val finished = partial.update(full, contexts, labels + both)
        assertEquals(ONE, finished.query(Query("visible later")).size)
        assertTrue(finished.update(other, contexts, labels + both).query(Query("visible")).isEmpty())
        assertTrue(finished.update(view(left, ONE), contexts, labels).query(Query("subject")).isEmpty())
        assertTrue(finished.update(full, contexts).query(Query("transcript")).isEmpty())
        assertTrue(finished.update(full, contexts, listOf(first, both)).query(Query("later")).isEmpty())
        assertNull(DisplayedText.narration(a, row, row.beats.size.inc()))
    }

    @Test
    fun messageSubmissionRequiresTheCurrentVisibleInteractionAndExactRow() {
        val live = empty.update(full, contexts)
        val location =
            live
                .query(Query("left"))
                .single()
                .entry.location
        val partial = view(left, left.seq.dec())
        assertNull(partial.interaction)
        assertNull(live.messageAnswer(partial, location) { error("interaction was hidden") })
        assertNull(live.messageAnswer(other, location) { error("stale branch") })
        assertNull(live.messageAnswer(full, location) { false })
        val input = assertNotNull(live.messageAnswer(full, location) { it.tool == "search" })
        assertEquals(Input.Submit(ONE, a.id, location.seq.toInt()), input)
        val step = assertNotNull(Vm.apply(episode, left, input).getOrNull())
        assertNull(view(step.world).interaction)
        assertEquals(
            ZERO,
            step.world.pending
                .attempt(ONE)
                .settled,
        )
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val RIGHT_OP = 6
        const val JOIN_OP = 7
        const val YEAR = 2024
        const val MINUTE = 60
    }
}
