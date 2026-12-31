package studio.apps.photos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import studio.apps.photos.view.clips
import studio.apps.photos.view.rememberStoryLinks
import studio.engine.phone.Phones
import studio.engine.query.galleries
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.PhoneId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.script.model.words.P58Words
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.VideoSlot
import kotlin.coroutines.CoroutineContext

private const val SILENT = 0

/** What the pictures and films of one episode are drawn with. Without [video] a film is its poster and its words. */
public class GalleryMedia(
    internal val pack: EpisodePack,
    internal val images: PhotoSlot?,
    internal val video: VideoSlot?,
)

/** The photos app of one playback. It reads in [background], because a phone can hold thousands of pictures. */
public fun photosApp(
    session: TitleSession,
    title: TitlePack,
    media: GalleryMedia,
    background: CoroutineContext,
): AppPlugin = PhotosPlugin(session, title, media, background)

private class PhotosPlugin(
    private val session: TitleSession,
    private val title: TitlePack,
    private val media: GalleryMedia,
    private val background: CoroutineContext,
) : AppPlugin {
    private val seats = Seats()
    private val clips by lazy { media.pack.clips(media.video) }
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
        val galleries =
            remember(run) { session.galleries(title).map { it to Gallery(it, clips) }.flowOn(background) }
        val (view, gallery) = galleries.collectAsState(null).value ?: return
        photosScreen(
            gallery,
            seats.of(run, view.phone, view.visit).kept(),
            media.images,
            rememberStoryLinks(session, host),
        )
    }
}

/** The settings, the library and an ended app take the whole app away. The picture and the row come back by their names. */
@Composable
private fun Seat.kept(): Seat {
    val saver =
        remember(this) {
            listSaver<Seat, Any?>({ it.now().names() }, { names -> also { it.move { visit -> visit.found(names) } } })
        }
    return rememberSaveable(this, saver = saver) { this }
}

/**
 * A visit outlives the screen, but not the playback it belongs to. Each phone in the player's hand keeps its own, and an
 * examined one a new one each time: a picture that opens by itself would cost him a minute.
 */
internal class Seats {
    private val seats = mutableMapOf<Pair<PhoneId, Phones.Hand?>, Seat>()
    private var playback: Long? = null

    fun of(
        run: Long,
        phone: PhoneId,
        visit: Phones.Hand? = null,
    ): Seat {
        if (playback != run) seats.clear()
        playback = run
        return seats.getOrPut(phone to visit, ::Seat)
    }
}
