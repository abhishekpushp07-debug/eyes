package studio.apps.photos.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import studio.script.model.ir.AssetRef
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.media.ImagePoint
import studio.ui.phone.media.PictureRegion
import studio.ui.phone.media.Regions
import studio.ui.phone.media.ZoomState
import studio.ui.phone.media.activeRegions
import studio.ui.phone.media.displaySize
import studio.ui.phone.media.photoGestures
import studio.ui.phone.media.viewerTransform
import studio.ui.phone.plugin.AnswerPrompt
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.rememberAnswerPrompt

/** Close enough to read a clock on a wall. */
internal const val CLOSEST = 6f

/** Where a picture is drawn, and the size of its print in the grid, which is in memory already. */
internal class Prints(
    val images: PhotoSlot,
    val small: IntSize?,
)

/** One frame of a picture, as large as the page. */
internal class Sight(
    val art: AssetRef,
    val said: String,
    val prints: Prints,
    /** Takes the marked thing under the finger, or null when nothing is marked there. Null: nobody asks. */
    val spot: ((String?) -> Unit)?,
    /** The film that runs in the place of the picture. Whoever takes it away gives its decoder back. */
    val film: Clip? = null,
)

/** A question can want a place in the picture. Until then a finger only moves it, and no mark is ever drawn first. */
@Composable
internal fun pictureView(
    sight: Sight,
    zoom: ZoomState,
    flight: Flight,
) {
    val prompt = rememberAnswerPrompt()
    val finger = rememberFinger(sight, zoom, prompt)
    val inset = with(LocalDensity.current) { Studio.dimens.space4.toPx() }
    Box(
        Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = sight.said
                role = Role.Image
                if (sight.spot != null) customActions = finger.spoken()
            }.photoGestures(zoom, flight::leave, finger.touch),
    ) {
        val content = zoom.geometry.contentSize
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                viewerTransform(
                    zoom,
                    flight.from(content, inset),
                    flight.progress,
                )
            },
        ) {
            photograph(sight, zoom.viewport)
        }
        if (prompt.visible && !flight.leaving) {
            ring(finger, zoom)
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Studio.colors.surface2),
            ) { prompt.Show() }
        }
    }
}

/** The small print from the grid is there at once. The large one takes its place as soon as it is read. */
@Composable
private fun photograph(
    sight: Sight,
    window: IntSize,
) {
    val images = sight.prints.images
    val small = sight.prints.small
    val image = remember(sight.art) { PhoneImage(sight.art) }
    val large = remember(images, window, sight.art) { images.viewerSize(window, sight.art.displaySize()) }
    if (small != null) images.Image(image, small, Modifier.fillMaxSize(), null)
    images.Image(image, large ?: window, Modifier.fillMaxSize(), null)
    val film = sight.film ?: return
    val size = sight.art.displaySize()
    val shape =
        Modifier.aspectRatio(
            size.width.toFloat() / size.height,
            matchHeightConstraintsFirst =
                size.height > size.width,
        )
    Box(Modifier.fillMaxSize(), Alignment.Center) { film.player?.Clip(film.film, running = true, shape, null) }
}

/** What the player shows with a finger, or by its name when he cannot see it. */
private class Finger(
    private val regions: List<PictureRegion>,
    private val map: Regions,
    private val choose: (String?) -> Unit,
) {
    var place by mutableStateOf<ImagePoint?>(null)
        private set

    val touch: (Offset) -> Unit = { at -> show(ImagePoint(at.x, at.y)) }

    private fun show(at: ImagePoint) {
        val point = map.image(at)?.takeIf { it.x in INSIDE && it.y in INSIDE } ?: return
        place = point
        choose(map.hit(at, regions))
    }

    fun spoken(): List<CustomAccessibilityAction> =
        regions.mapNotNull { region ->
            CustomAccessibilityAction(region.altLabel ?: return@mapNotNull null) {
                place = null
                choose(region.id)
                true
            }
        }

    private companion object {
        const val START = 0f
        const val END = 1f
        val INSIDE = START..END
    }
}

@Composable
private fun rememberFinger(
    sight: Sight,
    zoom: ZoomState,
    prompt: AnswerPrompt,
): Finger {
    val density = LocalDensity.current.density
    val words by rememberUpdatedState(Studio.lexicon)
    return remember(sight, zoom, prompt, density) {
        val spot = sight.spot
        val regions =
            sight.art.picture
                ?.activeRegions(comparing = spot != null)
                .orEmpty()
        Finger(regions, Regions(zoom.geometry, density)) { region ->
            if (spot != null) prompt.select(words.text(P58Words.SPOT)) { spot(region) }
        }
    }
}

/** It lies on the picture and moves with it. Two rings, so that one of them is seen on any picture. */
@Composable
private fun ring(
    finger: Finger,
    zoom: ZoomState,
) {
    val colors = Studio.colors
    val dimens = Studio.dimens
    val density = LocalDensity.current.density
    val map = remember(zoom, density) { Regions(zoom.geometry, density) }
    Canvas(Modifier.fillMaxSize()) {
        val center = finger.place?.let(map::screen)?.let { Offset(it.x, it.y) } ?: return@Canvas
        val line = Stroke(dimens.space2.toPx())
        drawCircle(colors.surface0, dimens.space16.toPx() + line.width, center, style = line)
        drawCircle(colors.onSurfaceHigh, dimens.space16.toPx(), center, style = line)
    }
}

/** The file is there and its details can be read. Only the picture cannot be seen. */
@Composable
internal fun unopened(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(Studio.dimens.space24),
        Arrangement.spacedBy(Studio.dimens.space12, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Image, null, Modifier.size(Studio.dimens.space32), Studio.colors.onSurfaceMedium)
        Text(
            Studio.lexicon.text(P58Words.UNOPENED),
            style = Studio.type.body.copy(textAlign = TextAlign.Center),
            color = Studio.colors.onSurfaceMedium,
        )
    }
}
