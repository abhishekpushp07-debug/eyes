package studio.apps.files.find

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.withContext
import studio.apps.files.doc.DocumentLocation
import studio.engine.find.Finds
import kotlin.coroutines.CoroutineContext

/** A paper to look in, and where to look so that no frame waits for it. */
@Immutable
internal data class Searched(
    val paper: Finds.Paper,
    val background: CoroutineContext,
)

/**
 * Searching inside the paper that [reader] draws. It gets the place to stand at, or null while nothing is looked for.
 * [actions] stand beside the result: keep it, or hand it in. "Nowhere" can be kept like any other result.
 */
@Composable
internal fun findable(
    searched: Searched,
    actions: @Composable RowScope.(FindView) -> Unit = {},
    reader: @Composable (DocumentLocation?) -> Unit,
) {
    val input = rememberTextFieldState()
    var view by remember(searched) { mutableStateOf<FindView?>(null) }
    val words = input.text.toString()
    LaunchedEffect(searched, words) {
        val from = view?.place?.line ?: FIRST_LINE
        view =
            withContext(searched.background) { searched.paper.find(words) }?.let { FindView(words, it, it.from(from)) }
    }
    findFrame(input, view, searched.paper.lines, actions, { view = it }) { reader(view?.location()) }
}

@Composable
@Suppress("LongParameterList")
internal fun findFrame(
    input: TextFieldState,
    view: FindView?,
    lines: Int,
    actions: @Composable RowScope.(FindView) -> Unit,
    change: (FindView) -> Unit,
    reader: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        findStrip(input, view, { view?.step(it)?.let(change) }, actions)
        Row(Modifier.weight(WHOLE)) {
            Column(Modifier.weight(WHOLE)) { reader() }
            findRail(view, lines) { view?.copy(at = it)?.let(change) }
        }
    }
}

internal fun FindView.location(): DocumentLocation? = place?.let { DocumentLocation(it.line, words) }

private const val FIRST_LINE = 1
private const val WHOLE = 1f
