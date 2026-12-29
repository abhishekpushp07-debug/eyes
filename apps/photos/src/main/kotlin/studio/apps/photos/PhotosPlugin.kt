package studio.apps.photos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.words.P58Words
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.coroutines.CoroutineContext

private const val SILENT = 0

/** The photos app of one playback. [read] runs in [background], because a phone can hold thousands of pictures. */
internal class PhotosPlugin(
    private val session: TitleSession,
    private val background: CoroutineContext,
    private val read: (SessionState) -> Gallery?,
) : AppPlugin {
    private var seat: Seat? = null
    override val kind = "photos"
    override val labelKey = P58Words.TITLE
    override val defaultIcon get() = Icons.Image

    /** A new picture is announced by the chat it came through. The gallery stays silent. */
    override fun badge(state: SessionState) = SILENT

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        if (host !is SessionPhoneHost<*, *, *> || !host.attachedTo(session)) return
        val run by remember { session.state.map { it.playback }.distinctUntilChanged() }
            .collectAsState(session.state.value.playback)
        // Null comes from a frame that was overtaken while it was read. The next one is already on its way.
        val galleries =
            remember(run) {
                session.state
                    .map(read)
                    .filterNotNull()
                    .flowOn(background)
            }
        val gallery by galleries.collectAsState(null)
        val shown = gallery ?: return
        photosScreen(shown, seat(run), (host.services as? PhotoServices)?.images)
    }

    /** The visit outlives the screen, but not the playback it belongs to. */
    private fun seat(run: Long): Seat = seat?.takeIf { it.playback == run } ?: Seat(run).also { seat = it }
}
