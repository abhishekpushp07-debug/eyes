package studio.apps.casefile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.drop
import studio.script.model.LexKeys
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** What he typed and where he was reading. Both are still there when he comes back from a paper. */
@Stable
internal class SearchPlace(
    val box: TextFieldState = TextFieldState(),
    val list: LazyListState = LazyListState(),
)

/** The whole file as one list. Before he types it holds everything, the newest paper first. */
@Composable
internal fun SearchPage(
    search: CaseSearch,
    place: SearchPlace,
    hands: LeafHands,
) {
    val words = place.box.text.toString()
    val found = remember(search, words) { search.find(words) }
    val edge = Studio.dimens.space16
    LaunchedEffect(place) {
        snapshotFlow { place.box.text.toString() }.drop(TYPED).collect { place.list.requestScrollToItem(TOP) }
    }
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Row(
            Modifier.fillMaxWidth().padding(top = Studio.dimens.space8, end = edge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Back(hands.back)
            SearchField(place.box, Modifier.weight(FULL))
        }
        if (found.isEmpty()) {
            val nothing = Studio.lexicon.text(P72Words.NOTHING)
            Text(nothing, Modifier.padding(edge), color = Studio.colors.onSurfaceMedium)
        }
        LazyColumn(
            Modifier.weight(FULL),
            place.list,
            PaddingValues(edge),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        ) {
            items(found, Found::key, { Found::class }) { FoundLine(it, hands) }
        }
    }
}

@Composable
private fun FoundLine(
    found: Found,
    hands: LeafHands,
) {
    val leads = found.leads
    val label = leads.number?.let { numbered(it) } ?: Studio.lexicon.text(found.kind?.word ?: P72Words.OWED)
    val open = leads.leaf?.let { { hands.turn(it) } } ?: leads.day?.let { { hands.day(it) } }
    PaperLine(found.kind, label, found.words, open)
}

@Composable
private fun SearchField(
    box: TextFieldState,
    modifier: Modifier,
) {
    val label = Studio.lexicon.text(LexKeys.SEARCH_LABEL)
    val colors = Studio.colors
    BasicTextField(
        box,
        modifier.heightIn(min = Studio.dimens.minTouchTarget).semantics { contentDescription = label },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = Studio.type.body.copy(color = colors.onSurfaceHigh),
        cursorBrush = SolidColor(colors.accent),
        decorator = { edit ->
            Box(
                Modifier.background(colors.surface3, Studio.shapes.pill).padding(horizontal = Studio.dimens.space16),
                Alignment.CenterStart,
            ) {
                if (box.text.isEmpty()) Text(label, color = colors.onSurfaceMedium)
                edit()
            }
        },
    )
}

private const val FULL = 1f
private const val TOP = 0
private const val TYPED = 1
