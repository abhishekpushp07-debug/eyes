package studio.surfaces.search

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import studio.engine.director.Pace
import studio.engine.query.ThreadRow
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Fold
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
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.anonymousThreads
import studio.surfaces.clockLabel
import studio.surfaces.forSearch
import studio.testkit.VirtualDirector
import studio.ui.kit.tokens.ColorTokens
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

internal class ConversationSearchTest {
    private val sender = Contact(ContactId("sender"), "A")
    private val player = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    private val chat = ThreadDef(ThreadId("one"), "A", ThreadKind.CHAT, "A", AppId("chat"), listOf(sender.id))
    private val context = OpContext.InThread(chat.id)
    private val date = StoryDate(YEAR, ONE, ONE)
    private val at = StoryInstant(date, StoryClock(MINUTE))
    private val jumps = mutableListOf<Pair<ThreadId, Long>>()
    private val nav = SearchSurface<ThreadId> { thread, seq -> jumps.add(thread to seq) }

    @Test
    fun anonymousMembersStayMaskedInFiltersResultsAndClocks() {
        val hidden = Contact(sender.id, "+1234567890", kind = ContactKind.UNKNOWN_NUMBER)
        val anonymous = Cast(listOf(player, hidden), listOf(chat)).anonymousThreads()
        val row = ThreadRow(chat.id, hidden.name, chat.kind, "", FIRST, at, false, null)
        check(row.forSearch(anonymous).title == "••••")
        check(row.forSearch(anonymous).kind == ThreadKind.UNKNOWN_NUMBER)
        check(row.copy(kind = ThreadKind.ARCHIVE).forSearch(anonymous).kind == ThreadKind.ARCHIVE)
        check(row.copy(kind = ThreadKind.UNKNOWN_NUMBER).forSearch(emptySet()).title == "••••")
        check(hidden.clockLabel("You") == "••••")
        check(player.clockLabel("You") == "You")
        check(sender.clockLabel("You") == sender.name)
    }

    @Test
    fun threeFoldedMatchesUseWholeOriginalGraphemesAndTheKitAccent() {
        val text = "“O’Neil” A\u0301𝐥pha 21.15 👩🏽‍🚀"
        val accent = ColorTokens.Dark.accent
        check(Fold.tokens(text) == listOf("oneil", "alpha", "21:15", "👩🏽‍🚀"))
        val three = matchedLine(text, setOf(FIRST, SECOND, THIRD), accent)
        check(three.text == text && three.spanStyles.all { it.item.color == accent })
        check(three.spanStyles.map { text.substring(it.start, it.end) } == listOf("O’Neil", "A\u0301𝐥pha", "21.15"))
        val emoji = matchedLine(text, setOf(FOURTH, Int.MAX_VALUE), accent).spanStyles.single()
        check(text.substring(emoji.start, emoji.end) == "👩🏽‍🚀")
        check(matchedLine(text, emptySet(), accent).spanStyles.isEmpty())
        val composed = "café résumÉ"
        val single = matchedLine(composed, setOf(SECOND), accent).spanStyles.single()
        check(composed.substring(single.start, single.end) == "résumÉ")
    }

    @Test
    fun projectionFiltersUnshownTextAndOnlyRoutesAResultFromTheCurrentPage() {
        playing().use { run ->
            val frame = run.director.state.value
            val page = SearchResults(run.director, nav)
            val addresses = candidates(frame)
            populate(page, SearchScope(), addresses)
            check(page.rows.size == TWO && page.recent.single() == TERM)
            val first = page.rows.first()
            check(first.current(frame)?.body?.displayText() == TERM && first.conversation == chat.title)
            val scope = SearchScope(chat.id, SearchKind.DOCUMENT, at, at)
            page.change(TERM, scope, START)
            check(page.rows.first() === first)
            runBlocking { check(page.refresh(DUE) { addresses }) }
            check(!page.open(first) && !nav.minimized)
            val visible = page.rows.single()
            check(visible.current(frame)?.at == at && visible.address.kind == SearchKind.DOCUMENT)
            verifySingleJumpAndRestore(page, visible)
        }
    }

    private fun verifySingleJumpAndRestore(
        page: SearchResults,
        visible: FoundRow,
    ) {
        check(page.open(visible))
        check(!page.open(visible))
        check(nav.minimized)
        check(jumps.single() == chat.id to visible.address.seq)
        page.restore()
        check(!page.minimized)
        check(!nav.minimized)
        check(page.rows.single() === visible)
        page.close()
        check(!page.open(visible))
        check(page.rows.isEmpty())
        check(page.recent.isEmpty())
    }

    @Test
    fun anOutstandingLookupCannotCrossPlaybackEvenAtIdenticalSequenceNumbers() {
        playing().use { run ->
            val page = SearchResults(run.director, nav)
            val addresses = candidates(run.director.state.value)
            populate(page, SearchScope(), addresses)
            val old = page.rows.first()
            page.change(TERM, SearchScope(), START)
            val completed =
                runBlocking {
                    page.refresh(DUE) {
                        run.director.intent(Intent.StartEpisode(ONE))
                        focus(run)
                        addresses
                    }
                }
            check(!completed && page.rows.isEmpty() && page.recent.isEmpty())
            check(!page.open(old) && jumps.isEmpty())
            val fresh = SearchResults(run.director, nav)
            populate(fresh, SearchScope(kind = SearchKind.MEDIA), addresses)
            check(fresh.emptyResponse && fresh.rows.isEmpty())
            check(!fresh.open(old))
        }
    }

    @Test
    fun aPausedActorHidesThePageAndAnEmptyResponseStaysVisibleWhileTyping() {
        playing().use { run ->
            val page = SearchResults(run.director, nav)
            val addresses = candidates(run.director.state.value)
            populate(page, SearchScope(), emptyList())
            check(page.emptyResponse)
            page.change(TERM, SearchScope(), START)
            check(page.emptyResponse)
            runBlocking { check(page.refresh(DUE) { addresses }) }
            check(!page.emptyResponse)
            val saved = page.rows.first()
            run.director.intent(Intent.Pause)
            run.advanceUntilIdle()
            check(page.rows.isEmpty() && page.recent.isEmpty() && !page.open(saved))
            run.director.intent(Intent.Resume)
            run.advanceUntilIdle()
            check(page.rows.first() === saved && page.recent.single() == TERM)
            check(page.open(saved) && jumps.single().second == saved.address.seq)
        }
    }

    private fun populate(
        page: SearchResults,
        scope: SearchScope,
        addresses: List<SearchAddress>,
    ) {
        page.change(TERM, scope, START)
        runBlocking { check(page.refresh(DUE) { addresses }) }
    }

    private fun candidates(state: SessionState): List<SearchAddress> {
        val items = state.view.items(context)
        val positions = mutableListOf(FIRST)
        val text = SearchAddress(chat.id, items.first().seq.toLong(), positions)
        positions.clear()
        check(text.positions.single() == FIRST)
        return listOf(
            text,
            text,
            SearchAddress(chat.id, items[SECOND].seq.toLong(), positions, SearchKind.MEDIA),
            SearchAddress(chat.id, items.last().seq.toLong(), positions, SearchKind.DOCUMENT),
            SearchAddress(chat.id, Long.MAX_VALUE, positions),
            SearchAddress(ThreadId("other"), items.first().seq.toLong(), positions),
        )
    }

    @Test
    fun theLiveIndexReturnsOnlyVisibleFieldsAndCountsUntitledMediaByTime() {
        val title = title()
        playing(title).use { run ->
            val session = run.director
            PhoneSearch(session, title).use { index ->
                val page = SearchResults(session, nav)
                page.change(TERM, SearchScope(), START)
                runBlocking { check(page.refresh(DUE) { index.lookup(it, session.state.value) }) }
                check(page.rows.map { it.address.kind }.toSet() == setOf(SearchKind.MESSAGE, SearchKind.DOCUMENT))
                check(page.rows.all { it.address.positions == setOf(FIRST) })
                page.change("", SearchScope(from = at, to = at), START)
                runBlocking { check(page.refresh(DUE) { index.lookup(it, session.state.value) }) }
                check(page.rows.size == index.countBetween(at, at) && page.rows.size == THIRD.inc())
                check(runBlocking { index.days() } == listOf(date))
                check(index.countBetween(at, at) == THIRD.inc())
                check(index.countBetween(at + ONE.toLong(), at) == FIRST)
                check(page.rows[SECOND].address.kind == SearchKind.MEDIA)
                session.intent(Intent.StartEpisode(ONE))
                focus(run)
                check(index.query(TERM).isEmpty())
                check(page.rows.isEmpty())
            }
        }
    }

    @Test
    fun confirmationIsTheOnlyWriteAndAMissLeavesTheCurrentPublicationIntact() {
        val title = title()
        playing(title, bind = true).use { run ->
            val session = run.director
            PhoneSearch(session, title).use { index ->
                val frame = session.state.value
                val items = frame.view.items(context)
                check(index.acceptsMessages(frame))
                var misses = FIRST
                val completed = mutableListOf<Boolean>()
                check(index.confirm(frame, chat.id, items.last().seq, { misses++ }, completed::add))
                run.advanceUntilIdle()
                check(frame === session.state.value && misses == ONE && completed.isEmpty())
                check(index.confirm(frame, chat.id, items.first().seq, { misses++ }, completed::add))
                run.advanceUntilIdle()
                check(completed.single() && session.state.value.view.ended && misses == ONE)
                check(!index.confirm(frame, chat.id, items.first().seq, { misses++ }, completed::add))
            }
        }
    }

    private fun title(): TitlePack {
        val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList())
        val cast = Cast(listOf(player, sender), listOf(chat))
        return TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    }

    private fun playing(
        title: TitlePack = title(),
        bind: Boolean = false,
    ): VirtualDirector<TitleSession, SessionState> {
        val header = PackHeader(title.manifest.id, SeasonId("s"), ONE, "", date, "")
        val targets = if (bind) listOf(Target.Message(chat.id, TERM)) else emptyList()
        val option = OptionDef("B", targets = targets)
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "A", null, listOf(option))
        val ops =
            listOf(
                Op.Enter(context),
                Op.Say(sender.id, Body.Text(TERM), at),
                Op.Say(sender.id, Body.Media("audio", transcript = TERM), at),
                Op.Say(sender.id, Body.Doc(if (bind) "receipt" else TERM), at),
                Op.Ask(FIRST),
                Op.Lock("", true),
            )
        val episode = EpisodePack(header, ops, listOf(ask))
        return VirtualDirector(
            { scope, time ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, time, dispatcher = dispatcher)
            },
            { it.state },
        ).also(::focus)
    }

    private fun focus(run: VirtualDirector<TitleSession, SessionState>) {
        run.director.intent(Intent.SetPace(Pace.INSTANT))
        run.director.intent(Intent.Unlock())
        run.director.intent(Intent.Focus(context))
        run.advanceUntilIdle()
    }

    private companion object {
        const val TERM = "token"
        const val YEAR = 2024
        const val MINUTE = 1275
        const val ONE = 1
        const val TWO = 2
        const val FIRST = 0
        const val SECOND = 1
        const val THIRD = 2
        const val FOURTH = 3
        const val START = 0L
        const val DUE = SearchState.DEBOUNCE_MS
    }
}
