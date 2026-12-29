package studio.app.book3

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.app.RootHost
import studio.app.RootState
import studio.kernel.TitleId
import studio.panel.PanelDesk
import studio.panel.PanelWords
import studio.panel.PanelYes
import studio.script.model.words.P57PageWords
import studio.ui.settings.panel.PageActions
import studio.ui.settings.panel.PageState
import studio.ui.settings.panel.YourPage
import java.io.IOException

/** His page, over the settings from which he opened it. What he was about to do stays here when he turns the phone. */
internal class PanelPage(
    val title: TitleId,
    val desk: PanelDesk,
    private val writer: CoroutineScope,
    private val leavePanel: suspend () -> Boolean,
) : PageActions {
    val state = PageState(this)

    /** The app that stands now, and not the one from before he turned the phone, closes the story and clears its save. */
    var clearStory: suspend () -> Boolean = { false }

    /** He asked for the file dialog. */
    val saving = MutableStateFlow(false)

    @Volatile var left = false
        private set

    override fun agree(yes: PanelYes) = atDesk { it.agree(yes) }

    override fun say(words: PanelWords) = atDesk { it.say(words) }

    override fun erase() = atDesk(PanelDesk::erase)

    override fun save(text: String) {
        saving.value = true
    }

    /** The key goes last. Until then he can come back to this page and try once more. A turned phone stops nothing. */
    override suspend fun leave(): Boolean =
        writer
            .async {
                left = clearStory() && leavePanel()
                left
            }.await()

    private fun atDesk(work: (PanelDesk) -> Unit) {
        writer.launch { work(desk) }
    }
}

@Composable
internal fun PanelPageScreen(
    host: RootHost,
    panel: PanelHost,
    page: PanelPage,
) {
    val activity = LocalActivity.current
    SideEffect { page.clearStory = { host.clearStory(page.title) } }
    val back = {
        panel.closePage()
        // Nothing that is still in memory belongs to him any more. The app begins again, before its door.
        if (page.left) activity?.recreate()
    }
    BackHandler(onBack = back)
    val file by page.desk.page.collectAsStateWithLifecycle()
    InWordsOf(host, page.title) { YourPage(file, page.state, back) }
}

/**
 * The phone's own file dialog. It stands here and not on the page, because a phone that is short of memory ends the
 * app behind the dialog: the answer then comes to a new start of the app, and the file must not stay empty.
 */
@Composable
internal fun PanelSaver(
    host: RootHost,
    panel: PanelHost,
    page: PanelPage?,
) {
    var whose by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dialog =
        rememberLauncherForActivityResult(CreateDocument("text/plain")) { place ->
            val id = whose?.let(::TitleId)
            whose = null
            if (place != null && id != null) scope.launch { save(host, panel, context, id, place) }
        }
    LaunchedEffect(page) {
        page?.saving?.collect { asked ->
            if (!asked) return@collect
            page.saving.value = false
            whose = page.title.value
            dialog.launch("panel-${page.desk.page.value.mark.shown}.txt")
        }
    }
}

private suspend fun save(
    host: RootHost,
    panel: PanelHost,
    context: Context,
    id: TitleId,
    place: Uri,
) {
    if (panel.save(id) { context.write(place, it) }) return
    val words = host.wordsOf(id)
    Toast.makeText(context, words.text(P57PageWords.PAGE_SAVE_FAILED), Toast.LENGTH_LONG).show()
}

private fun Context.write(
    place: Uri,
    text: String,
): Boolean =
    try {
        contentResolver.openOutputStream(place, "wt")?.use { it.write(text.encodeToByteArray()) } != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

/** Closes the story if it is open and deletes its save. */
private suspend fun RootHost.clearStory(id: TitleId): Boolean {
    if (state.value !is RootState.Hub) {
        exit()
        state.first { it is RootState.Hub }
    }
    // The library is there one step before the app allows a reset, and this may run in between. So: in the next turn.
    return withContext(graph.dispatchers.main) {
        try {
            reset(id)
        } catch (_: IOException) {
            false
        }
    }
}
