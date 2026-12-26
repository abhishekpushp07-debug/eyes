package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import studio.script.model.ir.AssetRef
import studio.ui.kit.layout.safeBottom
import kotlin.math.roundToInt

private const val NO_PAGES = 0
private const val LAST_OFFSET = 1
private const val PAIR_SIZE = 2
private const val PAIR_RATIO = 2f
private const val SQUARE = 1f
private const val OVERLAY_ALPHA = 0.56f
private const val DIM = 0.44f

// Only label identity crosses into the grid. Decode failures stay live in SessionPhotos.
internal data class AlbumEntry(
    val id: String,
    val placeholder: Boolean,
)

internal fun List<AssetRef>.albumEntries(): ImmutableList<AlbumEntry> =
    map { AlbumEntry(it.id, it.placeholder) }.toPersistentList()

@Composable
internal fun SessionPhotos.album(
    target: PhotoPage,
    pages: ImmutableList<AlbumEntry>,
    bounds: IntSize,
    open: (Int) -> Unit,
) {
    val labeled = { index: Int ->
        val asset = pages[index]
        asset.placeholder || unavailable(asset.id)
    }
    albumGrid(pages.size, open, labeled = labeled) { index ->
        thumbnail(PhotoPage(target.thread, target.item, index), bounds)
    }
}

@Composable
internal fun albumGrid(
    count: Int,
    open: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labeled: (Int) -> Boolean = { false },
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
                val counted = item.hiddenCount > NO_PAGES
                imageTile(Modifier.fillMaxSize(), counted) { tile(item.index) }
                if (counted) albumCount(item.hiddenCount, labeled(item.index))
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

/** Only dim the center when the thumbnail itself carries a label. */
@Composable
private fun albumCount(
    hidden: Int,
    labeled: Boolean,
) {
    val shade = Color.Black.copy(alpha = OVERLAY_ALPHA)
    if (!labeled) Box(Modifier.fillMaxSize().background(shade))
    val badge =
        if (labeled) {
            Modifier
                .background(
                    shade,
                    MediaTokens.badge,
                ).padding(horizontal = MediaTokens.gap)
                .width(IntrinsicSize.Max)
        } else {
            Modifier
        }
    mediaText("+$hidden", badge, MediaTokens.title, Color.White)
}

@Composable
internal fun albumViewer(
    count: Int,
    initialPage: Int,
    kind: AlbumKind,
    controls: @Composable (PagerState) -> Unit = {},
    image: @Composable (Int) -> Unit,
) {
    if (count <= NO_PAGES) return
    val pager = rememberPagerState(initialPage.coerceIn(NO_PAGES, count - LAST_OFFSET)) { count }
    val contact = remember { PhotoContact() }
    Box(Modifier.fillMaxSize().background(Color.Black).then(contact.observer)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val treatment =
                    when (kind) {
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
                val active = kind == AlbumKind.PHOTO && pager.settledPage == page
                Box(treatment) { photoAtRest(active, { contact.idle(pager, page) }) { image(page) } }
            }
        }
        controls(pager)
        Row(
            Modifier.align(Alignment.BottomCenter).safeBottom().padding(MediaTokens.inset),
            horizontalArrangement = Arrangement.spacedBy(MediaTokens.small),
        ) {
            repeat(count) { page ->
                val shade = if (page == pager.currentPage) Color.White else Color.White.copy(alpha = DIM)
                Box(Modifier.size(MediaTokens.gap).background(shade, CircleShape))
            }
        }
    }
}
