package studio.apps.chat.media

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import studio.script.model.LexKeys
import java.io.IOException
import java.nio.ByteBuffer
import java.util.WeakHashMap

private const val ANIMATED_API = 28
private const val EMPTY = 0
private const val NO_AREA = 0f
private const val FRAME_PAIR_BYTES = 8L

internal data class LoopSource(
    val id: Long,
    val clip: LoopClip,
    val target: IntSize,
    val worker: CoroutineDispatcher,
    val bytes: () -> ByteArray?,
)

internal class LoopPlayback {
    var retired = false
        private set
    var mode by mutableStateOf(LoopMode.FIRST_FRAME)
        private set
    var frame by mutableStateOf<Drawable?>(null)
        private set

    fun change(next: LoopMode) {
        if (next != LoopMode.PLAYING) {
            if (Build.VERSION.SDK_INT >= ANIMATED_API) (frame as? AnimatedImageDrawable)?.stop()
            frame = null
        }
        mode = next
    }

    fun retire() {
        retired = true
        change(LoopMode.PAUSED)
    }

    @RequiresApi(ANIMATED_API)
    fun install(drawable: AnimatedImageDrawable) {
        if (mode != LoopMode.PLAYING) return
        drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        frame = drawable
        drawable.start()
    }
}

/** Synchronous stop before handover ensures at most one Android drawable is running. */
internal class LoopRuntime(
    budget: LoopBudget,
) {
    // Keep a failed source quiet without retaining its pack reader or poisoning a later source at this row.
    private val failed = WeakHashMap<LoopSource, Unit>()
    private val rows = mutableMapOf<Long, LoopPlayback>()
    private val coordinator =
        LoopCoordinator(Build.VERSION.SDK_INT, budget) { id, mode ->
            rows[id]?.change(mode)
        }

    fun reduceMotion(enabled: Boolean) {
        coordinator.reduceMotion = enabled
    }

    fun visible(
        source: LoopSource,
        playback: LoopPlayback,
        fraction: Float,
    ) {
        if (playback.retired) return
        val prior = rows[source.id]
        if (prior != null && prior !== playback) remove(source.id, prior)
        if (source in failed) {
            playback.retire()
            return playback.change(LoopMode.UNAVAILABLE)
        }
        rows[source.id] = playback
        coordinator.visible(source.id, source.clip, fraction)
    }

    fun fail(
        source: LoopSource,
        playback: LoopPlayback,
    ) {
        if (rows[source.id] !== playback || playback.mode != LoopMode.PLAYING) return
        failed[source] = Unit
        remove(source.id, playback)
        playback.change(LoopMode.UNAVAILABLE)
    }

    fun remove(
        id: Long,
        playback: LoopPlayback,
    ) {
        playback.retire()
        if (rows[id] !== playback) return
        coordinator.remove(id)
        rows.remove(id)
    }
}

@Composable
internal fun loopClipView(
    source: LoopSource,
    runtime: LoopRuntime,
    unavailable: () -> Unit,
    modifier: Modifier = Modifier,
    firstFrame: @Composable () -> Unit,
) {
    val playback = remember(source, runtime) { LoopPlayback() }
    DisposableEffect(playback) {
        onDispose { runtime.remove(source.id, playback) }
    }
    LaunchedEffect(playback.mode, playback) {
        if (playback.mode == LoopMode.UNAVAILABLE) unavailable()
        if (Build.VERSION.SDK_INT >= ANIMATED_API && playback.mode == LoopMode.PLAYING) {
            val decoded = withContext(source.worker) { decodeLoop(source) }
            if (decoded == null) {
                runtime.fail(source, playback)
            } else {
                playback.install(decoded)
            }
        }
    }
    val visibility =
        modifier.onGloballyPositioned {
            val bounds = it.boundsInWindow()
            val total = it.size.width.toFloat() * it.size.height
            val fraction = if (total > NO_AREA) bounds.width * bounds.height / total else NO_AREA
            runtime.visible(source, playback, fraction)
        }
    Box(visibility) {
        val image = playback.frame
        if (image == null) {
            firstFrame()
            val badge = LocalMediaWords.current.text(LexKeys.MEDIA_LOOP_BADGE)
            mediaText(badge, Modifier.align(Alignment.BottomEnd).padding(MediaTokens.gap), MediaTokens.label)
        } else {
            AndroidView({ ImageView(it) }, Modifier.fillMaxSize()) { it.setImageDrawable(image) }
        }
    }
}

@RequiresApi(ANIMATED_API)
private fun decodeLoop(source: LoopSource): AnimatedImageDrawable? {
    val target = source.target
    if (target.width <= EMPTY || target.height <= EMPTY) return null
    val maxPixels = source.clip.decodedBytes / FRAME_PAIR_BYTES
    if (target.width.toLong() * target.height > maxPixels) return null
    return try {
        val bytes = source.bytes() ?: return null
        if (!LoopMetadata.matches(source.clip, bytes)) return null
        val encoded = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
        ImageDecoder.decodeDrawable(encoded) { decoder, _, _ ->
            decoder.setTargetSize(target.width, target.height)
        } as? AnimatedImageDrawable
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
