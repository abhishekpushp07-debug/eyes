package studio.apps.photos.view

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LifecycleResumeEffect
import studio.apps.photos.Open
import studio.apps.photos.PhotoRows
import studio.apps.photos.Picture
import studio.apps.photos.Visit
import studio.engine.query.GalleryView
import studio.script.model.ir.Target
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Icon
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.examine.mayShow
import studio.ui.phone.media.ImagePoint
import studio.ui.phone.media.PhotoBounds
import studio.ui.phone.media.ZoomState
import studio.ui.phone.media.displaySize
import studio.ui.phone.media.pictureSheet
import studio.ui.phone.media.pictureSheetState
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.evidenceViewer
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.reportPhoneHeader

private const val FILL = 1f
private const val FIRST = 0

/** What an open picture needs from the page it came out of. */
internal class Table(
    val images: PhotoSlot?,
    /** The size at which the grid has read its pictures, and where a tile lies in the window now. */
    val small: () -> IntSize?,
    val tile: (String) -> PhotoBounds?,
    val links: StoryLinks,
    /** Turns the page, starts a film or puts the picture back. */
    val move: ((Visit) -> Visit) -> Unit,
)

/** The pictures of one page of the app, one behind the other, in the order of the grid. */
@Composable
internal fun pictureDeck(
    rows: PhotoRows,
    open: Open,
    table: Table,
) {
    val shown = rows.page(open.picture)?.let(rows.pictures::get) ?: return
    val frame = shown.frame(open.frame)
    if (!mayShow(Target.File(frame.asset))) {
        // The time with this phone is over. The grid may be read on, without a picture that hides it from the ear.
        LaunchedEffect(open) { table.move { it.look(null) } }
        return
    }
    var details by key(open.picture, open.frame) { rememberSaveable { mutableStateOf(false) } }
    val flight = rememberFlight({ table.tile(open.picture) }) { table.move { it.look(null) } }
    evidenceViewer()
    PageBackHandler(flight::leave)
    LifecycleResumeEffect(table.move) { onPauseOrDispose { table.move { it.run(false) } } }
    val sheet = if (details) detailsSheet(shown, frame, table.links) else null
    OverlayHost(sheet, { details = false }) {
        val ground = Studio.colors.surface0
        // The page under it lies there still, and no finger falls through to it.
        val whole = Modifier.fillMaxSize().pointerInput(Unit) {}
        Column(whole.drawBehind { drawRect(ground, alpha = flight.cover) }) {
            deckBar(flight) {
                details = true
                table.links.read(frame.asset)
            }
            pages(rows, open, table, flight)
            val foot = Modifier.graphicsLayer { alpha = flight.progress }.safeBottom()
            val clip = shown.clip
            if (clip == null) {
                burstStrip(shown, open.frame, table, foot)
            } else {
                clipFoot(clip, open.running, foot) { film -> table.move { it.run(film) } }
            }
        }
    }
}

@Composable
private fun deckBar(
    flight: Flight,
    details: () -> Unit,
) {
    val words = Studio.lexicon
    Row(
        Modifier
            .reportPhoneHeader()
            .graphicsLayer { alpha = flight.progress }
            .fillMaxWidth()
            .minimumTouchTarget()
            .padding(horizontal = Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pressable(flight::leave, Modifier.minimumTouchTarget(), description = words.text(P58Words.BACK)) {
            Icon(Icons.Back, null)
        }
        Spacer(Modifier.weight(FILL))
        QuietButton(words.text(P58Words.DETAILS), details)
    }
}

/** The same five lines as in a chat, about the frame that is seen and no other. */
@Composable
private fun detailsSheet(
    picture: Picture,
    frame: GalleryView.Frame,
    links: StoryLinks,
): BottomSheet {
    val words = Studio.lexicon
    val state =
        remember(picture, frame, links, words) { pictureSheetState(frame.facts, words, links.origins(picture.held)) }
    val answers = remember(frame, links) { links.sheet(frame.asset) }
    return BottomSheet(words.text(P58Words.DETAILS)) { pictureSheet(state, answers = answers) }
}

/** A swipe turns the page. While a picture is enlarged, its own gestures keep every finger for themselves. */
@Composable
private fun ColumnScope.pages(
    rows: PhotoRows,
    open: Open,
    table: Table,
    flight: Flight,
) {
    val pictures by rememberUpdatedState(rows.pictures)
    val current by rememberUpdatedState(open)
    val move by rememberUpdatedState(table.move)
    val pager = remember { PagerState(rows.page(open.picture) ?: FIRST) { pictures.size } }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            val turned = pictures.getOrNull(page)?.key
            if (turned != null && turned != current.picture) move { it.look(Open(turned)) }
        }
    }
    val place = Modifier.onPlaced { it.positionInRoot().run { flight.area = ImagePoint(x, y) } }
    BoxWithConstraints(Modifier.weight(FILL).fillMaxWidth().then(place)) {
        val window = IntSize(constraints.maxWidth, constraints.maxHeight)
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = Studio.dimens.space16,
            key = { pictures.getOrNull(it)?.key ?: it },
        ) { page ->
            val picture = pictures.getOrNull(page) ?: return@HorizontalPager
            onePage(picture, open.takeIf { picture.key == open.picture }, window, table, flight)
        }
    }
}

/**
 * [open] is null on the pages beside the open one. The frames of a burst share one zoom, so that the same corner
 * can be compared from one to the next.
 */
@Composable
private fun onePage(
    picture: Picture,
    open: Open?,
    window: IntSize,
    table: Table,
    flight: Flight,
) {
    val frame = picture.frame(open?.frame ?: FIRST)
    val art = frame.art?.takeUnless { it.placeholder }
    val images = table.images
    if (art == null || images == null) {
        unopened(Modifier.graphicsLayer { alpha = flight.progress })
        return
    }
    val size = art.displaySize()
    val zoom = remember(size, window) { ZoomState(size, window, CLOSEST) }
    if (open != null) SideEffect { flight.front = zoom }
    val film = picture.clip?.takeIf { open?.running == true && !flight.leaving }
    // Nobody is asked about a film that moves. The question waits where it stands still, with a player and without.
    val asked = table.links.spot.takeIf { film == null }
    val words = Studio.lexicon
    val sight =
        remember(frame, table, words, film, asked) {
            val spot = asked?.let { answer -> { region: String? -> answer(frame.asset, region) } }
            val said = listOfNotNull(picture.described(frame, words), picture.clip?.seen).joinToString()
            Sight(art, said, Prints(images, table.small()), spot, film)
        }
    // A region answers only the frame it is seen in, and only the question it was chosen for.
    key(frame.asset, asked, film) { pictureView(sight, zoom, flight) }
}
