package studio.surfaces.film

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import studio.media.video.api.VideoEngine
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.WallClock
import studio.surfaces.bench.goesOn
import studio.surfaces.wall.WallAnswers
import studio.surfaces.wall.WallPage
import studio.surfaces.wall.rememberWallLook
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** One tool for films and for walls. When there is no film to speak of, [fallback] asks the same question. */
public class FilmPlugin(
    private val pages: FilmPages,
    private val fallback: SurfacePlugin,
) : SurfacePlugin {
    /** A tool alone, without a conversation that opens the same films. */
    public constructor(
        session: TitleSession,
        engine: VideoEngine,
        fallback: SurfacePlugin,
        image: @Composable (String) -> ImageBitmap?,
    ) : this(FilmPages(session, engine, FilmMemory(), image), fallback)

    override val kind: String = "film"
    private val session = pages.session
    private val engine = pages.engine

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
            if (pages.covered) return@Box
            when {
                wall != null -> {
                    Wall(wall, asked, give)
                }

                question != null && films.isNotEmpty() && films.all(FilmDef::runs) -> {
                    key(films.map { it.id }) { Films(question, asked, give) }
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
    ) {
        val films = question.films
        val film = films.first()
        val shown =
            pages.shown(film) { if (films.size > ONE) BothTakes(it, film, films.last()) else it.open(film.clip()) }
        val page = rememberFilmPage(shown.playback, film, pages.memory.places)
        val answer = remember(page, question.asks, asked.index) { FilmAnswer(page, question.asks, asked.index) }
        pages.Pictured(remember(films) { films.flatMap(FilmDef::stills) }) {
            FilmPage(page, answer = answer, trouble = shown.trouble(), above = { Question(asked.prompt) }) {
                FilmAnswerBar(answer, give)
                shown.Again()
            }
        }
    }

    @Composable
    private fun Wall(
        wall: WallClock,
        asked: InteractionView,
        give: (Target) -> Unit,
    ) {
        val state = remember(wall, asked.index) { pages.memory.wall(wall, asked.index) }
        DisposableEffect(state) { onDispose(state::pause) }
        pages.Pictured(remember(wall) { wall.stills() }) {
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
    val scroll = remember(words) { ScrollState(TOP) }
    Text(
        words,
        Modifier
            .goesOn(scroll)
            .verticalScroll(scroll)
            .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space4),
        style = Studio.type.body,
    )
}

/** Only the small film is ever installed. */
internal fun FilmDef.clip() = ClipRef(id, hasSmall = true, hasLarge = false, frameCount = size.frames, fps = size.fps)

internal fun FilmDef.stills(): List<AssetId> =
    listOf(stills.poster, stills.strip.sheet) + words.seen.mapNotNull { it.still }

private fun WallClock.stills(): List<AssetId> =
    (
        films.values.map { it.stills.strip.sheet } +
            wall.feeds.map { it.camera.quiet }
    ).distinct()

private const val ONE = 1
private const val TOP = 0
