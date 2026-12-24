package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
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
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.surfaces.search.ConversationSearch
import studio.surfaces.search.FilterChip
import studio.surfaces.search.Handle
import studio.surfaces.search.SearchActions
import studio.surfaces.search.SearchResults
import studio.surfaces.search.SearchScope
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.TimeControls
import studio.surfaces.search.TimeSearch
import studio.surfaces.search.TimeStrip
import studio.surfaces.search.lookup
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SearchShotsTest {
    @Test
    fun recentRankedEmptyAndFilterStates() {
        searchFrame("recent")
        searchFrame("single", "gate")
        searchFrame("three", "north gate key")
        searchFrame("empty", "snow")
        searchFrame("filters", "gate", range = true)
    }
}

private const val YEAR = 2024
private const val MONTH = 4
private const val BEGIN = 0L
private val sampleDay = StoryDate(YEAR, MONTH, ONE)
private const val START = 1_080
private const val FINISH = 1_095
private const val DEBOUNCE = 80L

internal fun searchFrame(
    name: String,
    query: String = "",
    config: ShotConfig = ShotConfig.PhoneTall,
    range: Boolean = false,
) {
    val (title, pack) = searchPack()
    val run =
        VirtualDirector(
            { scope, time ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, time, dispatcher = dispatcher)
            },
            { it.state },
        )
    run.use {
        val session = run.director
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        for (thread in title.cast.threads) {
            session.intent(Intent.Focus(OpContext.InThread(thread.id)))
            run.advanceUntilIdle()
        }
        val page = SearchResults(session, SearchSurface { _, _ -> })
        val scope =
            if (range) {
                SearchScope(
                    from = StoryInstant(sampleDay, StoryClock(START)),
                    to = StoryInstant(sampleDay, StoryClock(FINISH)),
                )
            } else {
                SearchScope()
            }
        PhoneSearch(session, title).use { index ->
            for (text in listOf("courier", "key", query).filter { range || it.isNotBlank() }) {
                page.change(text, scope, BEGIN)
                runBlocking { check(page.refresh(DEBOUNCE) { index.lookup(it, session.state.value) }) }
            }
            if (range || query.isNotEmpty()) {
                check(page.rows.isEmpty() == (query == "snow")) {
                    "Search rows for '$query' at reveal ${session.state.value.view.revealed}: ${page.rows.size}"
                }
            }
            if (range && query.isBlank()) {
                check(
                    page.rows
                        .map { it.address.thread }
                        .distinct()
                        .size == THREE,
                )
            }
            page.drawSearch(name, config, index, scope, query)
        }
        page.close()
    }
}

private fun SearchResults.drawSearch(
    name: String,
    config: ShotConfig,
    index: PhoneSearch,
    scope: SearchScope,
    query: String,
) {
    val range = scope.from != null
    val actions =
        SearchActions(
            index,
            EmptyCoroutineContext,
            { thread -> Text(thread.value.take(ONE).uppercase()) },
            persistentListOf(
                FilterChip(if (range) "18:00–18:15" else "Any time", range) {},
                FilterChip("All chats", false) {},
                FilterChip("All types", false) {},
            ),
        )
    val input = TextFieldState(query)
    val controls =
        TimeControls(
            setOf(sampleDay),
            index::countBetween,
            {},
            { if (it == Handle.START) "From" else "Until" },
            { "$it messages" },
        )
    Shot.capture("search-$name", config) {
        StudioTheme(dark = config.dark) {
            Column(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space12)) {
                if (range) TimeStrip(TimeSearch(sampleDay, START, FINISH), controls)
                ConversationSearch(this@drawSearch, scope, actions, input)
            }
        }
    }
}

private fun searchPack(): Pair<TitlePack, EpisodePack> {
    val sender = Contact(ContactId("clerk"), "Clerk")
    val player = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
    val threads =
        listOf("Reception", "Courier", "Security").map { name ->
            ThreadDef(ThreadId(name.lowercase()), name, ThreadKind.CHAT, name, AppId("chat"), listOf(sender.id))
        }
    val manifest = TitleManifest(TitleId("sample"), "Sample", ONE, ONE, seasons = emptyList())
    val cast = Cast(listOf(player, sender), threads)
    val title = TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", sampleDay, "")
    val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, listOf(OptionDef("Done")))
    val lines = listOf("The north gate key is back.", "Courier at the side gate.", "North gate closed. Keep the key.")
    val ops =
        buildList {
            threads.forEachIndexed { i, thread ->
                add(Op.Enter(OpContext.InThread(thread.id)))
                add(Op.Say(sender.id, Body.Text(lines[i]), StoryInstant(sampleDay, StoryClock(START + i))))
            }
            add(Op.Ask(ZERO))
            add(Op.Lock("", true))
        }
    return title to EpisodePack(header, ops, listOf(ask))
}
