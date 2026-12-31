package studio.apps.files.play

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import studio.apps.files.fileActionButton
import studio.apps.files.withFileVisit
import studio.engine.session.SessionState
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.PageBackHandler
import kotlin.coroutines.CoroutineContext

/** The rows for the [list] of files, or in its place the paper he has opened. */
internal class LaidPapers(
    val shelf: PaperShelf,
    val background: CoroutineContext,
    val open: (key: String, line: Int?) -> Unit,
)

internal val LocalLaidPapers: ProvidableCompositionLocal<LaidPapers?> = staticCompositionLocalOf { null }

/**
 * Which paper lies open is kept where the phone keeps his tables: the settings, the library and an ended app give it back as he
 * left it. The list itself remembers what it always did.
 */
@Composable
internal fun paperDesk(
    frame: SessionState,
    background: CoroutineContext,
    list: @Composable () -> Unit,
) {
    val papers = LocalPlayPapers.current ?: return list()
    val phone = LocalSaveableStateRegistry.current
    val shelf = papers.shelf(frame)
    val desk: @Composable () -> Unit = {
        var open by rememberSaveable { mutableStateOf<String?>(null) }
        var line by rememberSaveable { mutableStateOf<Int?>(null) }
        val key = open?.takeIf(shelf::mayHold)
        if (key == null) {
            val laid =
                remember(shelf, background) {
                    LaidPapers(shelf, background) { paper, found ->
                        line = found
                        open = paper
                    }
                }
            CompositionLocalProvider(
                LocalSaveableStateRegistry provides phone,
                LocalLaidPapers provides laid,
                content = list,
            )
        } else {
            openPaper({ papers.Page(key, line, it) }) { open = null }
        }
    }
    LocalToolMemory.current?.Page(frame, NAME, desk) ?: desk()
}

/** One of an earlier evening may still be on its way. He waits at its page and not at the list. */
private fun PaperShelf.mayHold(key: String): Boolean = !whole || rows.any { it.key == key }

@Composable
private fun openPaper(
    page: @Composable (Modifier) -> Unit,
    close: () -> Unit,
) {
    PageBackHandler(close)
    withFileVisit {
        Column(Modifier.fillMaxSize()) {
            fileActionButton(Studio.lexicon.text(LexKeys.FILES_TITLE), null, click = close)
            page(Modifier.weight(REST).fillMaxWidth())
        }
    }
}

private const val NAME = "files:written"
private const val REST = 1f
