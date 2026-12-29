package studio.surfaces.film

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import studio.engine.query.FilmQuestion
import studio.engine.query.InteractionView
import studio.engine.query.filmQuestion
import studio.engine.query.routeAnswer
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.WallClock
import studio.surfaces.wall.WallAnswers
import studio.surfaces.wall.WallPage
import studio.surfaces.wall.WallState
import studio.surfaces.wall.rememberWallLook
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/**
 * One tool for films and for walls. It keeps where he left each of them, so there is one for as long as the phone is
 * there. Without a film that can be shown, [fallback] asks the same question.
 */
public class FilmPlugin(
    private val session: TitleSession,
    private val engine: VideoEngine,
    private val fallback: SurfacePlugin,
    private val image: @Composable (String) -> ImageBitmap?,
) : SurfacePlugin {
    override val kind: String = "film"
    private val places = FilmPlaces()
    private val walls = mutableMapOf<Int, WallState>()
    private val list = AsList()

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val asked = request.interaction
        val open = remember(asked.index) { OpenQuestion() }
        val question = open.of(if (frame.interaction?.index == asked.index) session.filmQuestion(frame) else null)
        val miss = LocalAnswerMiss.current
        val give = { target: Target ->
            session.routeAnswer(session.state.value, Input.Submit(asked.index, target), miss) { host.submit(it.target) }
            Unit
        }
        val wall = question?.wall
        val films = question?.films.orEmpty()
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            when {
                wall != null -> {
                    Wall(wall, asked, give)
                }

                question != null && films.isNotEmpty() -> {
                    key(films.map { it.id }) { Films(question, asked, give) { fallback.Surface(request, host) } }
                }

                question != null || frame.decisionContext != null -> {
                    fallback.Surface(request, host)
                }
            }
        }
    }

    @Composable
    private fun Films(
        question: FilmQuestion,
        asked: InteractionView,
        give: (Target) -> Unit,
        broken: @Composable () -> Unit,
    ) {
        val films = question.films
        val film = films.first()
        val playback =
            remember(engine) {
                if (films.size > ONE) BothTakes(engine, film, films.last()) else engine.open(film.clip())
            }
        DisposableEffect(playback) { onDispose(playback::close) }
        val state by playback.state.collectAsState()
        if (state is PlaybackState.Failed) return broken()
        val stills = remember(films) { films.flatMap(FilmDef::stills) }.associateWith { key(it) { image(it.value) } }
        val page = rememberFilmPage(playback, film, places)
        val answer = remember(page, question.asks, asked.index) { FilmAnswer(page, question.asks, asked.index) }
        val pictures = remember(stills) { FilmPictures(stills::get) }
        CompositionLocalProvider(LocalFilmPictures provides pictures, LocalAsList provides list) {
            FilmPage(page, answer = answer, above = { Question(asked.prompt) }) { FilmAnswerBar(answer, give) }
        }
    }

    @Composable
    private fun Wall(
        wall: WallClock,
        asked: InteractionView,
        give: (Target) -> Unit,
    ) {
        val state =
            remember(wall, asked.index) {
                val earlier = walls.values.lastOrNull { it.wall.id == wall.wall.id }
                walls.getOrPut(asked.index) { WallState(wall, earlier) }
            }
        DisposableEffect(state) { onDispose(state::pause) }
        val stills = remember(wall) { wall.stills() }.associateWith { key(it) { image(it.value) } }
        val pictures = remember(stills) { FilmPictures(stills::get) }
        CompositionLocalProvider(LocalFilmPictures provides pictures, LocalAsList provides list) {
            WallPage(asked.prompt, state, rememberWallLook(engine), answers = WallAnswers(give))
        }
    }
}

/** While an answer is on its way there is no question for a moment. The page stays as it is. */
private class OpenQuestion {
    private var last: FilmQuestion? = null

    fun of(now: FilmQuestion?): FilmQuestion? = now?.also { last = it } ?: last
}

@Composable
private fun Question(words: String) {
    Text(
        words,
        Modifier.padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space4),
        style = Studio.type.body,
    )
}

/** Only the small film is ever installed. */
internal fun FilmDef.clip() = ClipRef(id, hasSmall = true, hasLarge = false, frameCount = size.frames, fps = size.fps)

private fun FilmDef.stills(): List<AssetId> =
    listOf(stills.poster, stills.strip.sheet) + words.seen.mapNotNull { it.still }

private fun WallClock.stills(): List<AssetId> =
    (
        films.values.map { it.stills.strip.sheet } +
            wall.feeds.map { it.camera.quiet }
    ).distinct()

private const val ONE = 1
