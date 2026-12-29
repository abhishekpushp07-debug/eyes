package studio.apps.casefile

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChangedBy
import studio.engine.query.CaseFile
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.script.model.words.P72Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.TitlePictures

/** What he holds tonight, on one page. [read] makes the file from what one frame has revealed. */
public class CaseFilePlugin(
    private val session: TitleSession,
    private val pictures: TitlePictures,
    private val read: suspend (SessionState) -> CaseFile,
) : AppPlugin {
    private val state = CaseFileState()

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
                state.show(read(it))
            }
        }
        val page by state.page.collectAsState()
        val hands = remember { PageHands(state::fold, state::choose) }
        CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
            key(page.face) { TonightPage(page, hands, pictures, placeOf(page.face)) }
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
