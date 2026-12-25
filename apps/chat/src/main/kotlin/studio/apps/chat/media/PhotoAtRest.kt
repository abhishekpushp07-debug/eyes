package studio.apps.chat.media

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize

/** Only the displayed full-screen photograph supplies this draw-time check. */
public val LocalPhotoAtRest: ProvidableCompositionLocal<(() -> Boolean)?> = staticCompositionLocalOf { null }

/** Dialogs have their own pointer root. Observe all contacts without competing with the viewer or pager. */
internal class PhotoContact {
    private var pressed by mutableStateOf(false)

    val observer =
        Modifier.pointerInput(this) {
            try {
                awaitPointerEventScope {
                    while (true) {
                        pressed = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                    }
                }
            } finally {
                pressed = false
            }
        }

    fun idle(state: ZoomState): Boolean =
        !pressed && state.layer.scale == FIT && state.layer.offset == ImagePoint.Origin

    fun idle(
        pager: PagerState,
        page: Int,
    ): Boolean =
        !pressed && !pager.isScrollInProgress && pager.currentPage == page && pager.currentPageOffsetFraction == ALIGNED
}

/** A single scan or screenshot shares the zoom viewer but must stay flat. */
@Composable
internal fun AlbumKind.photoContent(content: @Composable () -> Unit) {
    if (this == AlbumKind.PHOTO) {
        content()
    } else {
        CompositionLocalProvider(LocalPhotoAtRest provides null, content = content)
    }
}

@Composable
internal fun photoAtRest(
    active: Boolean,
    idle: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val check =
        if (active) {
            val mounted = remember { mutableStateOf(true) }
            DisposableEffect(mounted) { onDispose { mounted.value = false } }
            remember(mounted, idle) { { mounted.value && idle() } }
        } else {
            null
        }
    CompositionLocalProvider(LocalPhotoAtRest provides check, content = content)
}

private const val FIT = 1f
private const val ALIGNED = 0f

// The full-screen dialog may probe one extra pixel before its decor settles. Keep genuine resizes.
internal fun IntSize.photoWindow(container: IntSize): IntSize =
    if (width == container.width && container.height > EMPTY && height - container.height == PROBE) container else this

private const val EMPTY = 0
private const val PROBE = 1
