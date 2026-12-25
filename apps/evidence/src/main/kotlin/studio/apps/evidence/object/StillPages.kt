package studio.apps.evidence.objectviewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import studio.kernel.AssetId
import studio.script.model.ir.ImageRegion
import kotlin.math.abs
import kotlin.math.hypot

private const val ZERO = 0f
private const val BASE = 1f
private const val LIMIT = 5f
private const val HALF = 0.5f
private const val FIRST = 0
private const val X = 0
private const val Y = 1
private const val STEP = 2
private const val RECT = 4
private const val CIRCLE = 3
private const val POLYGON = 6
private const val ORIGIN = 0.0
private const val UNIT = 1.0

internal class StillPages(
    val images: List<ObjectStill>,
    private val parts: Set<String>,
    private val state: ObjectViewerState<AssetId, String, HotspotQuestion>,
) {
    private val stills =
        StillsViewer(
            images.associate { image -> image.asset to image.metadata.regions.mapTo(mutableSetOf()) { it.id } },
            state,
        )

    var index by mutableIntStateOf(FIRST)
        private set
    var zoom by mutableFloatStateOf(BASE)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var viewport = IntSize.Zero
        set(next) {
            if (field == next) return
            val previous = field
            field = next
            if (offset == Offset.Zero) return
            // Keep the same image point at the centre across rotation, within the new pan limits.
            val previousWidth = extent(previous).width
            val size = extent()
            val ratio = if (previousWidth > ZERO) size.width / previousWidth else ZERO
            offset = clamped(offset * ratio, size)
        }
    val activeQuestion: HotspotQuestion? get() = state.activeQuestion

    init {
        images.firstOrNull()?.let { stills.visibleImage(it.asset) }
    }

    fun page(next: Int) {
        if (next !in images.indices || next == index) return
        index = next
        reset()
        stills.visibleImage(images[next].asset)
    }

    fun reveal(part: String) {
        fun depicts(image: ObjectStill) = image.metadata.regions.any { it.id == part }
        if (images.isEmpty() || depicts(images[index])) return
        page(images.indexOfFirst(::depicts))
    }

    fun move(step: CameraStep) {
        when (step) {
            CameraStep.LEFT, CameraStep.UP -> page(index.dec().mod(images.size))
            CameraStep.RIGHT, CameraStep.DOWN -> page(index.inc().mod(images.size))
            CameraStep.CLOSER, CameraStep.FARTHER -> transform(Offset.Zero, BASE / step.distanceFactor.toFloat())
            CameraStep.RESET -> reset()
        }
    }

    private fun reset() {
        zoom = BASE
        offset = Offset.Zero
    }

    fun transform(
        pan: Offset,
        factor: Float,
        anchor: Offset = Offset.Zero,
    ) {
        if (!factor.isFinite() || factor <= ZERO) return
        val next = (zoom * factor).coerceIn(BASE, LIMIT)
        val pivot = if (anchor.isSpecified) anchor else Offset.Zero
        val translated = pivot + (offset - pivot) * (next / zoom) + pan
        zoom = next
        offset = clamped(translated, extent())
    }

    private fun clamped(
        value: Offset,
        size: Size,
    ): Offset {
        val x = maxOf(ZERO, (size.width - viewport.width) * HALF)
        val y = maxOf(ZERO, (size.height - viewport.height) * HALF)
        return Offset(value.x.coerceIn(-x, x), value.y.coerceIn(-y, y))
    }

    private fun extent(bounds: IntSize = viewport): Size {
        val image = images[index].image
        val size = IntSize(image.width, image.height).toSize()
        val fit = minOf(bounds.width / size.width, bounds.height / size.height)
        return size * (fit * zoom)
    }

    fun tap(
        page: Int,
        point: Offset,
    ) {
        if (page != index || viewport == IntSize.Zero) return
        val extent = extent()
        val local = point - offset - viewport.toSize().center
        val x = (local.x / extent.width + HALF).toDouble()
        val y = (local.y / extent.height + HALF).toDouble()
        if (x !in ORIGIN..UNIT || y !in ORIGIN..UNIT) return
        val image = images[page]
        val region =
            image.metadata.regions
                .filter { it.id in parts }
                .mapNotNull { part -> part.hit(x, y, extent)?.let { area -> part.id to area } }
                .minByOrNull { it.second }
        state.dismissAnswer()
        if (region != null) stills.tapped(image.asset, region.first)
    }
}

private fun ImageRegion.hit(
    x: Double,
    y: Double,
    size: Size,
): Double? {
    if (coords.any { it !in ORIGIN..UNIT }) return null
    return when {
        shape == "rect" && coords.size == RECT -> {
            val (left, top, width, height) = coords
            (width * height).takeIf { x in left..left + width && y in top..top + height }
        }

        shape == "circle" && coords.size == CIRCLE -> {
            val (cx, cy, r) = coords
            val distance = hypot((x - cx) * size.width, (y - cy) * size.height)
            val radius = r * size.minDimension
            (Math.PI * radius * radius / size.width / size.height).takeIf { distance <= radius }
        }

        shape == "polygon" -> {
            polygon(x, y)
        }

        else -> {
            null
        }
    }?.takeIf { it > ORIGIN }
}

private fun ImageRegion.polygon(
    x: Double,
    y: Double,
): Double? {
    if (coords.size < POLYGON || coords.size % STEP != FIRST) return null
    var inside = false
    var area = ORIGIN
    var previous = coords.size - STEP
    for (i in coords.indices step STEP) {
        val ax = coords[previous + X]
        val ay = coords[previous + Y]
        val bx = coords[i + X]
        val by = coords[i + Y]
        if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) inside = !inside
        area += ax * by - bx * ay
        previous = i
    }
    return (abs(area) * HALF).takeIf { inside }
}

@Composable
internal fun Stills(current: () -> StillPages) {
    val pages = current()
    val pager = rememberPagerState(initialPage = pages.index) { pages.images.size }
    LaunchedEffect(pages.index) {
        if (pager.currentPage != pages.index) pager.scrollToPage(pages.index)
    }
    val settled = pager.settledPage
    SideEffect(settled, pages) { pages.page(settled) }
    val canSwipe by remember(pages) { computedStateOf { pages.zoom == BASE } }
    HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = canSwipe) { page ->
        val image = pages.images[page]
        val question = pages.activeQuestion
        val transform =
            rememberTransformableState { anchor, zoom, pan, _ ->
                pages.transform(pan, zoom, anchor - pages.viewport.toSize().center)
            }
        val controls =
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { pages.viewport = it }
                .pointerInput(pages, page, question) {
                    detectTapGestures { if (question === pages.activeQuestion) pages.tap(page, it) }
                }.transformable(transform, canPan = { pages.zoom > BASE })
        Image(
            image.image,
            image.metadata.alt,
            controls.graphicsLayer {
                if (page == pages.index) {
                    scaleX = pages.zoom
                    scaleY = pages.zoom
                    translationX = pages.offset.x
                    translationY = pages.offset.y
                }
            },
        )
    }
}
