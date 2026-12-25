package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import studio.ui.kit.layout.safeBottom
import kotlin.math.roundToInt

private const val NO_PAGES = 0
private const val WHOLE = 1f
private const val PAIR_SIZE = 2
private const val PAIR_RATIO = 2f
private const val SQUARE = 1f
private const val OVERLAY_ALPHA = 0.56f
private const val DIM = 0.44f

@Composable
internal fun albumGrid(
    count: Int,
    open: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tile: @Composable (Int) -> Unit,
) {
    if (count <= NO_PAGES) return
    val ratio = if (count == PAIR_SIZE) PAIR_RATIO else SQUARE
    val tiles = remember(count) { Album.tiles(count) }
    Layout(modifier = modifier.fillMaxWidth().aspectRatio(ratio).clip(MediaTokens.rounded), content = {
        for (item in tiles) {
            Box(
                Modifier
                    .padding(MediaTokens.small)
                    .clip(MediaTokens.badge)
                    .clickable { open(item.index) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxSize(), propagateMinConstraints = true) { tile(item.index) }
                if (item.hiddenCount > NO_PAGES) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = OVERLAY_ALPHA)))
                    mediaText("+${item.hiddenCount}", style = MediaTokens.title, color = Color.White)
                }
            }
        }
    }) { children, limits ->
        val width = limits.maxWidth
        val height = limits.maxHeight
        val cells =
            children.mapIndexed { index, child ->
                val frame = tiles[index].bounds
                val right = ((frame.left + frame.width) * width).roundToInt()
                val bottom = ((frame.top + frame.height) * height).roundToInt()
                val w = right - (frame.left * width).roundToInt()
                val h = bottom - (frame.top * height).roundToInt()
                child.measure(Constraints.fixed(w, h))
            }
        layout(width, height) {
            for (index in cells.indices) {
                val frame = tiles[index].bounds
                cells[index].placeRelative((frame.left * width).roundToInt(), (frame.top * height).roundToInt())
            }
        }
    }
}

/** The pictures of one message in the viewer: how large each is in this window, and where its tile lies. */
@Immutable
internal class OpenedAlbum(
    val pictures: List<ZoomState>,
    val first: Int,
    val kind: AlbumKind,
    val places: List<PhotoPlace> = emptyList(),
)

@Composable
internal fun albumViewer(
    album: OpenedAlbum,
    close: () -> Unit,
    controls: @Composable (PagerState, () -> Unit) -> Unit = { _, _ -> },
    image: @Composable (Int) -> Unit,
) {
    val pictures = album.pictures
    if (pictures.isEmpty()) return
    val pager = rememberPagerState(album.first.coerceIn(pictures.indices)) { pictures.size }
    val flight = rememberFlight(pager, { album.places.getOrNull(pager.currentPage) }, close)
    val leave = remember(flight) { flight::leave }
    val glides = rememberGlides(pictures)
    val contact = remember { PhotoContact() }
    // An enlarged picture has the finger for itself. The pager gets it back at its first size.
    val paging by remember(pictures) { derivedStateOf { pictures[pager.currentPage].geometry.scale == WHOLE } }
    Box(Modifier.fillMaxSize().then(contact.observer)) {
        Box(viewerBackdrop(glides[pager.currentPage]) { flight.part })
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = paging) { page ->
            val state = pictures[page]
            val glide = glides[page]
            val idle = { flight.still && !glide.moving && contact.idle(pager, page) && contact.idle(state) }
            Box(
                Modifier
                    .fillMaxSize()
                    .photoGestures(state, leave, {}, glide)
                    .graphicsLayer { viewerTransform(state.geometry, glide.layer, flight.origin, flight.part) },
                contentAlignment = Alignment.Center,
            ) {
                val active = album.kind == AlbumKind.PHOTO && pager.settledPage == page
                Box(album.kind.treatment()) { photoAtRest(active, idle) { image(page) } }
            }
        }
        controls(pager, leave)
        pageDots(pager, Modifier.align(Alignment.BottomCenter).safeBottom().padding(MediaTokens.inset))
    }
}

@Composable
private fun AlbumKind.treatment(): Modifier =
    when (this) {
        AlbumKind.PHOTO -> {
            Modifier
        }

        AlbumKind.SCREENSHOT -> {
            Modifier.clip(MediaTokens.rounded)
        }

        AlbumKind.SCAN -> {
            Modifier
                .shadow(MediaTokens.small)
                .background(LocalMediaPalette.current.paper)
                .padding(MediaTokens.inset)
        }
    }

@Composable
private fun pageDots(
    pager: PagerState,
    modifier: Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(MediaTokens.small)) {
        repeat(pager.pageCount) { page ->
            val shade = if (page == pager.currentPage) Color.White else Color.White.copy(alpha = DIM)
            Box(Modifier.size(MediaTokens.gap).background(shade, CircleShape))
        }
    }
}
