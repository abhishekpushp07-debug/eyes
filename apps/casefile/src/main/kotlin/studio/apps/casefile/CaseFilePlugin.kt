package studio.apps.casefile

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChangedBy
import studio.engine.query.CaseFile
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.script.model.pack.TitlePack
import studio.script.model.words.P72Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.TitlePictures
import studio.ui.phone.shell.PageBackHandler

/** What he holds tonight, on one page. [read] makes the file from what one frame has revealed. */
public class CaseFilePlugin(
    private val session: TitleSession,
    private val title: TitlePack,
    private val pictures: TitlePictures,
    private val read: suspend (SessionState) -> CaseFile,
) : AppPlugin {
    private val state = CaseFileState()
    private val searched = SearchPlace()

    override val kind: String = KIND
    override val defaultIcon: ImageVector get() = Icons.Folder
    override val labelKey: String = P72Words.TITLE

    /** Nothing in here waits for him, so nothing calls him. */
    override fun badge(state: SessionState): Int = NOTHING

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        LaunchedEffect(Unit) {
            state.enter()
            session.state.distinctUntilChangedBy { it.view.revealed to it.committedInputs }.conflate().collect {
                state.show(read(it), it.view.storyClock?.date ?: it.view.episodeDate)
            }
        }
        val leaf by state.leaf.collectAsState()
        val hands = remember(host) { LeafHands(state::back, state::turn, state::day, host.nav::push) }
        CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
            key(leaf) { leaf?.let { Turned(it, hands) } ?: First() }
        }
    }

    @Composable
    private fun First() {
        val page by state.page.collectAsState()
        val hands =
            remember {
                PageHands(state::fold, state::choose, { state.turn(Leaf.Search) }) { moment ->
                    state.file.value
                        .leaf(moment)
                        ?.let(state::turn)
                }
            }
        key(page.face) { TonightPage(page, hands, pictures, placeOf(page.face)) }
    }

    @Composable
    private fun Turned(
        leaf: Leaf,
        hands: LeafHands,
    ) {
        PageBackHandler(hands.back)
        val file by state.file.collectAsState()
        when (leaf) {
            Leaf.Search -> {
                val search = remember(file) { CaseSearch(file) }
                SearchPage(search, searched, hands)
            }

            is Leaf.Held -> {
                file.fact(leaf)?.let { FactPage(file, it, hands) }
            }

            is Leaf.Paper -> {
                file.paper(leaf)?.let { Paper(file, it, hands) }
            }
        }
    }

    @Composable
    private fun Paper(
        file: CaseFile,
        exhibit: CaseFile.Exhibit,
        hands: LeafHands,
    ) {
        val origin by produceState<AppRoute?>(null, exhibit) { value = session.origin(exhibit, title) }
        ExhibitPage(file, exhibit, hands, origin) {
            Photograph(remember(exhibit) { session.selectors.pinOrigin(exhibit.pin)?.image }, pictures)
        }
    }

    /** Each face has its own place in the days. */
    @Composable
    private fun placeOf(face: ContactId?): LazyListState {
        val list = remember { state.page.value.at(state.place()) }
        DisposableEffect(list) {
            onDispose {
                val top =
                    list.layoutInfo.visibleItemsInfo
                        .firstOrNull()
                        ?.key as? String
                if (top != null) state.read(face, Place(top, list.firstVisibleItemScrollOffset))
            }
        }
        return list
    }

    public companion object {
        public const val KIND: String = "casefile"
        private const val NOTHING = 0
    }
}

/** The head of the page is the row before the sheets. */
internal fun Tonight.at(place: Place?): LazyListState {
    if (place == null) return LazyListState()
    val row = sheets.indexOfFirst { it.key == place.key }
    return LazyListState(row.inc(), place.offset)
}
