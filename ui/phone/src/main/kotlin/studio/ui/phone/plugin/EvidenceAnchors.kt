package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import studio.kernel.ThreadId

private const val NO_VIEWERS = 0

public val LocalEvidenceAnchors: ProvidableCompositionLocal<EvidenceAnchors?> = staticCompositionLocalOf { null }

/** One phone playback. Only placed rows and group pages can supply a flight origin. */
@Stable
public class EvidenceAnchors(
    private val hint: @Composable (ThreadId, Int?) -> Modifier = { _, _ -> Modifier },
) {
    private val sources = mutableMapOf<Pair<ThreadId, Int?>, Source>()
    internal var viewers by mutableIntStateOf(NO_VIEWERS)
    public val viewing: Boolean get() = viewers > NO_VIEWERS

    public fun source(
        thread: ThreadId,
        seq: Int?,
    ): LayoutCoordinates? = sources[thread to seq]?.placed?.takeIf { it.isAttached }

    @Composable
    internal fun anchor(
        thread: ThreadId,
        seq: Int?,
    ): Modifier {
        val key = remember(thread, seq) { thread to seq }
        val holder = remember(this, key) { Source() }
        DisposableEffect(holder) {
            sources[key] = holder
            onDispose {
                if (sources[key] === holder) sources.keys.remove(key)
            }
        }
        return Modifier.onPlaced { holder.placed = it }.then(if (viewing) Modifier else hint(thread, seq))
    }

    private class Source {
        var placed: LayoutCoordinates? = null
    }
}

@Composable
public fun Modifier.evidenceSource(
    thread: ThreadId,
    seq: Int? = null,
): Modifier = then(LocalEvidenceAnchors.current?.anchor(thread, seq) ?: Modifier)

@Composable
public fun evidenceViewer() {
    val anchors = LocalEvidenceAnchors.current ?: return
    DisposableEffect(anchors) {
        anchors.viewers++
        onDispose { anchors.viewers-- }
    }
}
