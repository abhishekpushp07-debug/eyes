package studio.app.book3

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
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

    /** How the app that stands now closes the story and clears its save. */
    val story = MutableStateFlow<(suspend () -> Boolean)?>(null)

    /** He asked for the file dialog. */
    val saving = MutableStateFlow(false)

    override fun agree(yes: PanelYes) = atDesk { it.agree(yes) }

    override fun say(words: PanelWords) = atDesk { it.say(words) }

    override fun erase() = atDesk(PanelDesk::erase)

    override fun save(text: String) {
        saving.value = true
    }

    /**
     * The key goes last. Until then he can come back to this page and try once more. When the app is built anew in this
     * second, the old one does not finish what it began, and the new one does it again.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun leave(done: (Boolean) -> Unit) {
        writer.launch {
            var gone = false
            try {
                gone = story.filterNotNull().mapLatest { clear -> clear() }.first() && leavePanel()
            } finally {
                done(gone)
            }
        }
    }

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
    LaunchedEffect(host, page) { page.story.value = { host.clearStory(page.title) } }
    val back = {
        if (!page.state.going) {
            panel.closePage()
            // Nothing that is still in memory belongs to him any more. The app begins again, before its door.
            if (page.state.gone) activity?.recreate()
        }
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
            try {
                dialog.launch("panel-${page.desk.page.value.mark.shown}.txt")
            } catch (_: ActivityNotFoundException) {
                host.sayNotSaved(context, page.title)
            }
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
    if (!panel.save(id) { context.write(place, it) }) host.sayNotSaved(context, id)
}

private suspend fun RootHost.sayNotSaved(
    context: Context,
    id: TitleId,
) = Toast.makeText(context, wordsOf(id).text(P57PageWords.PAGE_SAVE_FAILED), Toast.LENGTH_LONG).show()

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
    graph.closingHost?.join()
    if (state.value !is RootState.Hub) {
        exit()
        state.first { it is RootState.Hub }
    }
    // The library is there one step before the app allows a reset, and this may run in between. So: in the next turn.
    return withContext(graph.dispatchers.main) {
        // An app that is being taken down clears nothing. The next one is asked as well.
        if (exiting) awaitCancellation()
        try {
            reset(id)
        } catch (_: IOException) {
            false
        }
    }
}
