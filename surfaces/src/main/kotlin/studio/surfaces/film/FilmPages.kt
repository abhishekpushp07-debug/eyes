package studio.surfaces.film

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import studio.engine.query.film
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.host.stillVideo
import studio.script.model.story.FilmDef
import studio.ui.phone.plugin.FilmDoor

/**
 * The films of one playing phone: the tool asks with them, and the conversation opens what a message brought. Both have
 * one player and one [memory], so a film stands wherever he left it, whichever page that was.
 */
@Stable
public class FilmPages(
    internal val session: TitleSession,
    internal val engine: VideoEngine,
    internal val memory: FilmMemory,
    private val image: @Composable (String) -> ImageBitmap?,
) : FilmDoor {
    /** The conversation's page lies over the question's. One film is open at a time, so the one below waits for it. */
    internal var covered: Boolean by mutableStateOf(false)
        private set

    override fun shape(
        thread: ThreadId,
        seq: Int,
    ): Float? = film(thread, seq)?.size?.shape

    private fun film(
        thread: ThreadId,
        seq: Int,
    ): FilmDef? {
        val film = session.state.value.film(thread, seq) ?: return null
        return film.takeIf { it.size.clock != null && it.size.shape > FLAT }
    }

    @Composable
    override fun Row(
        thread: ThreadId,
        seq: Int,
        modifier: Modifier,
    ) {
        val film = remember(thread, seq) { film(thread, seq) } ?: return
        Pictured(listOfNotNull(film.still(START).sharp)) { FilmRow(film, modifier) }
    }

    @Composable
    override fun Page(
        thread: ThreadId,
        seq: Int,
        asked: Boolean,
        modifier: Modifier,
    ) {
        val film = remember(thread, seq) { film(thread, seq) } ?: return
        DisposableEffect(this) {
            covered = true
            onDispose { covered = false }
        }
        Pictured(film.stills()) { Opened(film, asked, modifier) }
    }

    /** A film that cannot run at all is seen in its stills, with all its words. */
    @Composable
    private fun Opened(
        film: FilmDef,
        asked: Boolean,
        modifier: Modifier,
    ) {
        val opened = remember(engine, film) { engine.open(film.clip()) }
        DisposableEffect(opened) { onDispose(opened::close) }
        val state by opened.state.collectAsState()
        val gone = state is PlaybackState.Failed
        val playback = remember(opened, gone) { if (gone) stillVideo().open(film.clip()) else opened }
        val page = rememberFilmPage(playback, film, memory.places)
        LaunchedEffect(page) { if (asked && page.frame == START && !page.playing) page.toggle() }
        FilmPage(page, modifier)
    }

    /** With the pictures of these assets, each as soon as it is there. */
    @Composable
    internal fun Pictured(
        stills: List<AssetId>,
        content: @Composable () -> Unit,
    ) {
        val here = stills.associateWith { key(it) { image(it.value) } }
        val pictures = remember(here) { FilmPictures(here::get) }
        CompositionLocalProvider(
            LocalFilmPictures provides pictures,
            LocalAsList provides memory.list,
            content = content,
        )
    }
}

private const val FLAT = 0f
private const val START = 0
