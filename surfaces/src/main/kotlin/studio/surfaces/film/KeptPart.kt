package studio.surfaces.film

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import studio.engine.query.film
import studio.engine.query.wall
import studio.engine.session.SessionState
import studio.kernel.StoryInstant
import studio.script.model.ir.Moment
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.WallClock
import studio.script.model.words.P54Words
import studio.surfaces.wall.camera
import studio.surfaces.wall.rememberWallLook
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import kotlin.math.roundToInt

/** What was kept of a film or a wall, with all that its picture needs. */
@Immutable
internal sealed interface KeptLook {
    class Frame(
        val film: FilmDef,
        val frame: Int,
    ) : KeptLook

    class Part(
        val film: FilmDef,
        val from: Int,
        val to: Int,
    ) : KeptLook

    /** No camera had a picture from here to there. */
    class Hole(
        val wall: WallClock,
        val from: StoryInstant,
        val to: StoryInstant,
    ) : KeptLook
}

/** Null for everything else, and while the film or the wall has not come yet: then the row it lay in is all there is. */
internal fun SessionState.kept(part: Target): KeptLook? =
    when (part) {
        is Moment -> {
            film(part.clip)?.takeIf { part.frame < it.size.frames }?.let { KeptLook.Frame(it, part.frame) }
        }

        is Stretch -> {
            film(
                part.clip,
            )?.takeIf { part.to < it.size.frames }?.let { KeptLook.Part(it, part.from, part.to) }
        }

        is SpanTarget -> {
            part.lane?.let(::wall)?.let { KeptLook.Hole(it, part.from, part.to) }
        }

        else -> {
            null
        }
    }

/** On the board, in the picker and in a proof: the still, or the band, with its time below. */
@Composable
internal fun KeptPart(
    look: KeptLook,
    modifier: Modifier = Modifier,
) {
    Column(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Studio.dimens.space4)) {
        val shape = Modifier.fillMaxWidth().clip(Studio.shapes.card)
        when (look) {
            is KeptLook.Frame -> Stills(look.film, listOf(look.frame), shape.aspectRatio(look.film.size.shape))
            is KeptLook.Part -> Stills(look.film, look.cells(), shape.aspectRatio(look.film.size.shape * CELLS))
            is KeptLook.Hole -> HoleBand(look, shape.height(BAND.dp))
        }
        Text(look.time(), style = Studio.type.bodySmall)
    }
}

@Composable
private fun KeptLook.time(): String =
    when (this) {
        is KeptLook.Frame -> film.size.time(frame)
        is KeptLook.Part -> span()
        is KeptLook.Hole -> Studio.lexicon.text(P54Words.HOLE, "from" to "${from.clock}", "to" to "${to.clock}")
    }

private fun KeptLook.Part.span() = "${film.size.time(from)} – ${film.size.time(to)}"

/** The first and the last picture of the stretch, and what lies evenly between them. */
private fun KeptLook.Part.cells(): List<Int> = List(CELLS) { from + (to - from) * it / CELLS.dec() }

@Composable
private fun Stills(
    film: FilmDef,
    frames: List<Int>,
    modifier: Modifier,
) {
    val pictures = LocalFilmPictures.current
    val empty = Studio.colors.surface2
    val stills = remember(film, frames) { frames.map { film.still(it) } }
    Spacer(
        modifier.drawBehind {
            // Every cell begins on a whole pixel where the last one ends, so no line stands between two.
            val edges = List(stills.size.inc()) { (size.width * it / stills.size).roundToInt() }
            for ((at, still) in stills.withIndex()) {
                still(
                    film,
                    still,
                    pictures,
                    empty,
                    IntRect(edges[at], START, edges[at.inc()], size.height.roundToInt()),
                )
            }
        },
    )
}

/** The whole wall as one line, and the hole where it lies in it. */
@Composable
private fun HoleBand(
    hole: KeptLook.Hole,
    modifier: Modifier,
) {
    val line = Studio.colors.surface2
    val mark = Studio.colors.accent
    Spacer(
        modifier.background(line).drawBehind {
            val span = hole.wall.wall.span
            val place = { at: StoryInstant -> (at - span.starts) * MINUTE_MS * size.width / span.lengthMs }
            val from = place(hole.from).coerceIn(TOP, size.width - LEAST.dp.toPx())
            val wide = (place(hole.to) - from).coerceIn(LEAST.dp.toPx(), size.width - from)
            drawRect(Color.Black, Offset(from, TOP), Size(wide, size.height))
            val edge = Size(EDGE.dp.toPx(), size.height)
            for (x in listOf(from, from + wide - edge.width)) drawRect(mark, Offset(x, TOP), edge)
        },
    )
}

/** A film in the conversation: its first picture, a play sign and its length. The time of the message goes on the right. */
@Composable
internal fun FilmRow(
    film: FilmDef,
    modifier: Modifier = Modifier,
) {
    val length = film.size.time(film.size.frames).substringBefore('.')
    Box(modifier, Alignment.Center) {
        Stills(film, listOf(START), Modifier.fillMaxWidth().aspectRatio(film.size.shape))
        Box(Modifier.size(SIGN.dp).background(shade, Studio.shapes.pill), Alignment.Center) {
            Icon(Icons.Play, null, Modifier.size(PLAY.dp), Color.White)
        }
        Label(Modifier.align(Alignment.BottomStart)) { Text(length, style = Studio.type.meta, color = Color.White) }
    }
}

/** A wall in the conversation: four small pictures as they are at [place], where he left it, and its time. */
@Composable
internal fun WallRow(
    clock: WallClock,
    place: Long,
    open: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val span = clock.wall.span
    val ends = span.starts + -(-span.lengthMs).floorDiv(MINUTE_MS)
    val feeds = clock.wall.feeds
    val words =
        Studio.lexicon.text(
            P54Words.CAMERAS,
            "count" to "${feeds.size}",
            "from" to "${span.starts.clock}",
            "to" to "${ends.clock}",
        )
    val look = rememberWallLook()
    Pressable(open, modifier.clip(Studio.shapes.card)) {
        Box(contentAlignment = Alignment.BottomStart) {
            Spacer(
                Modifier.fillMaxWidth().aspectRatio(WIDE).background(Studio.colors.surface2).drawBehind {
                    val gap = GAP.dp.toPx()
                    val cell = Size((size.width - gap) / PAIR, (size.height - gap) / PAIR)
                    for ((at, feed) in feeds.take(PAIR * PAIR).withIndex()) {
                        val corner = Offset(at % PAIR * (cell.width + gap), at / PAIR * (cell.height + gap))
                        camera(look, clock, feed, place, Rect(corner, cell))
                    }
                },
            )
            Label { Text(words, style = Studio.type.meta, color = Color.White) }
        }
    }
}

/** Words on a picture have a ground of their own, dark enough for every film. */
@Composable
private fun Label(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val space = Studio.dimens
    Row(
        modifier
            .padding(space.space8)
            .background(shade, Studio.shapes.pill)
            .padding(space.space8, space.space4),
        Arrangement.spacedBy(space.space4),
        Alignment.CenterVertically,
        content = content,
    )
}

private const val CELLS = 4
private const val BAND = 45
private const val TOP = 0f
private const val START = 0

/** A hole of a minute in a whole night is still seen. */
private const val LEAST = 6
private const val EDGE = 2
private const val MINUTE_MS = 60_000L
private const val SIGN = 48
private const val PLAY = 24
private const val WIDE = 16f / 9
private const val PAIR = 2
private const val GAP = 2
private val shade = Color.Black.copy(alpha = 0.7f)
