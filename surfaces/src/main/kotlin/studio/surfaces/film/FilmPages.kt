package studio.surfaces.film

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import studio.engine.query.film
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.host.stillVideo
import studio.script.model.story.FilmDef
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.SecondaryButton
import studio.ui.phone.plugin.FilmDoor
import studio.ui.phone.plugin.OpenFilm
import studio.ui.phone.shell.LocalToolMemory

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
    override var open: OpenFilm? by memory::open

    /** The conversation's page lies over the question's. One film is open at a time, so the one below waits for it. */
    internal var covered: Boolean by mutableStateOf(false)
        private set

    /**
     * Hands the [memory] to the shell, which keeps it for the evening. The phone draws it once, before anything that
     * asks for a film. It is kept under a name: its place lies below the count of the playbacks, and that is another
     * one in each process.
     */
    @Composable
    public fun Kept() {
        val shell = LocalToolMemory.current ?: return
        val evening = remember(session) { session.state.value }
        shell.Page(evening, KEPT) {
            val table = LocalSaveableStateRegistry.current ?: return@Page
            remember(table, memory) { (table.consumeRestored(KEPT) as? List<*>)?.let(memory::load) }
            DisposableEffect(table, memory) {
                val entry = table.registerProvider(KEPT, memory::saved)
                onDispose(entry::unregister)
            }
        }
    }

    override fun shape(
        thread: ThreadId,
        seq: Int,
    ): Float? = film(thread, seq)?.size?.shape

    private fun film(
        thread: ThreadId,
        seq: Int,
    ): FilmDef? {
        val film = session.state.value.film(thread, seq) ?: return null
        return film.takeIf(FilmDef::runs)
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
        Pictured(film.stills()) { Opened(film, OpenFilm(thread, seq), asked, modifier) }
    }

    @Composable
    private fun Opened(
        film: FilmDef,
        message: OpenFilm,
        asked: Boolean,
        modifier: Modifier,
    ) {
        val shown = shown(film) { it.open(film.clip()) }
        val page = rememberFilmPage(shown.playback, film, memory.places, message)
        LaunchedEffect(page) { if (asked && page.frame == START && !page.playing) page.toggle() }
        FilmPage(page, modifier, trouble = shown.trouble()) { shown.Again() }
    }

    /**
     * A film whose file cannot be read is seen in its stills, with all its words, until he has it tried once more. One
     * page goes on through every try, so nothing jumps, and what is said of the last one stays until this one shows.
     * Of two takes both go on in stills, or he would compare a film with a picture that stands.
     */
    @Composable
    internal fun shown(
        film: FilmDef,
        open: (VideoEngine) -> ClipPlayback,
    ): ShownFilm {
        var opened by remember(engine, film) { mutableStateOf(open(engine)) }
        DisposableEffect(opened) { onDispose(opened::close) }
        val takes = remember(opened) { (opened as? BothTakes)?.takes?.map(FilmTake::playback) ?: listOf(opened) }
        val states = takes.map { take -> key(take) { take.state.collectAsState().value } }
        val gone = states.any { it is PlaybackState.Failed }
        var failed by remember(engine, film) { mutableIntStateOf(NEVER) }
        LaunchedEffect(opened, gone) {
            if (gone) {
                failed++
            } else {
                opened.shows()
                failed = NEVER
            }
        }
        val stills = remember(opened, gone) { if (gone) open(stillVideo()) else null }
        if (stills != null) DisposableEffect(stills) { onDispose(stills::close) }
        return ShownFilm(stills ?: opened, failed) { opened = open(engine) }
    }

    /** Until there is a picture, or this phone has no decoder and asks for no file. */
    private suspend fun ClipPlayback.shows() {
        combine(live, engine.decoders) { live, free -> live || free == NONE }.first { it }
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

/** The film, or its stills after it has [failed] so many times. */
internal class ShownFilm(
    val playback: ClipPlayback,
    private val failed: Int,
    private val again: () -> Unit,
) {
    /** What is true of a film that did not run. The phone is not to blame, so the sentence about the phone is another. */
    @Composable
    fun trouble(): String? =
        when (failed) {
            NEVER -> null
            ONCE -> Studio.lexicon.text(P54Words.NOT_RUN)
            else -> Studio.lexicon.text(P54Words.NOT_RUN_AGAIN, "count" to "$failed")
        }

    @Composable
    fun Again() {
        if (failed == NEVER) return
        Box(Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space8), Alignment.Center) {
            SecondaryButton(Studio.lexicon.text(P54Words.AGAIN), again)
        }
    }
}

/** A film with impossible numbers is no film: there is no frame of it to stand on. */
internal fun FilmDef.runs(): Boolean = size.clock != null && size.shape > FLAT

/** One name for every film and every wall of an evening. */
private const val KEPT = "films"
private const val FLAT = 0f
private const val START = 0
private const val NEVER = 0
private const val ONCE = 1
private const val NONE = 0
