package studio.apps.files.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.flow.collectLatest
import studio.apps.files.fileActionButton
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** The search of one open conversation. Every change of the finds brings the current one into the middle of the page. */
@Composable
internal fun bookSearchBar(
    reading: ArchiveReading,
    list: LazyListState,
) {
    val search = reading.search
    val input = remember(search) { TextFieldState() }
    val finds by search.finds.collectAsState()
    val depth by rememberUpdatedState(glyphDepth())
    val page =
        remember(reading, list) { FindPage(reading.book, list) { text, glyph, width -> depth(text, glyph, width) } }
    LaunchedEffect(search, input, page) {
        snapshotFlow { input.text.toString() }.collectLatest { search.ask(it, page.from()) }
    }
    LaunchedEffect(finds, page) { finds.current?.let { page.show(it) } }
    Column(Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(horizontal = Studio.dimens.space16)) {
        searchField(input)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                Studio.lexicon.found(finds),
                Modifier.weight(FILL).semantics { liveRegion = LiveRegionMode.Polite },
                Studio.type.label,
                Studio.colors.onSurfaceMedium,
            )
            // They stay without a find too. A row that comes and goes would move the page under the reader.
            val some = finds.marks.isNotEmpty()
            fileActionButton(Studio.lexicon.text(LexKeys.COMPARE_EARLIER), null, some) { search.step(-STEP) }
            fileActionButton(Studio.lexicon.text(LexKeys.COMPARE_LATER), null, some) { search.step(STEP) }
        }
    }
}

/** "7 results" while typing, "3 / 7" once the reader walks from one to the next. No find is said as plainly as seven. */
private fun Lexicon.found(finds: BookFinds): String {
    val count = finds.marks.size.toString()
    return when {
        finds.words.isBlank() -> ""
        finds.empty -> text(LexKeys.SEARCH_EMPTY)
        finds.stepped -> text(LexKeys.FILES_PAGE, "page" to finds.position.toString(), "count" to count)
        finds.marks.size == STEP -> text(LexKeys.SEARCH_COUNT_ONE, "count" to count)
        else -> text(LexKeys.SEARCH_COUNT, "count" to count)
    }
}

@Composable
private fun searchField(input: TextFieldState) {
    val hint = Studio.lexicon.text(LexKeys.CHAT_SEARCH_THREAD)
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    BasicTextField(
        state = input,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = Studio.dimens.space12)
                .focusRequester(focus)
                .semantics { contentDescription = hint },
        textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
        decorator = { field ->
            Box {
                if (input.text.isEmpty()) Text(hint, color = Studio.colors.onSurfaceMedium)
                field()
            }
        },
    )
}

private const val STEP = 1
private const val FILL = 1f
