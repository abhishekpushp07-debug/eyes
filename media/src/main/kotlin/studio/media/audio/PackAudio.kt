package studio.media.audio

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.media.image.PackKey
import java.io.InputStream

/** UI subscribers never receive a player, stream, path, or ticking progress value. */
public data class ClipPlayback(
    public val clip: AssetId?,
    public val phase: ClipPhase,
    public val rate: Float,
)

/** A title-scoped player. The graph calls these methods on the application's main looper. */
@androidx.annotation.OptIn(UnstableApi::class)
public class PackAudio(
    context: Context,
    lifecycle: Lifecycle,
    private val title: TitleId,
    clips: Map<AssetId, ContentHash>,
    openAsset: (TitleId, AssetId, ContentHash) -> Outcome<InputStream>,
) : AutoCloseable {
    private val owner = ClipLifecycle.create(context, lifecycle, ClipAssets(title, clips, openAsset))
    private val current get() = owner.state.value
    public val playback: Flow<ClipPlayback> =
        owner.state.map {
            ClipPlayback(it.clip?.asset, it.phase, it.speed.rate)
        }

    public fun positionMs(clip: AssetId): Long = if (current.clip?.asset == clip) owner.positionMs else START

    public fun toggle(
        clip: AssetId,
        rate: Float,
        restart: Boolean = false,
    ) {
        val speed = ClipSpeed.entries.firstOrNull { it.rate == rate } ?: return
        if (restart && current.clip?.asset == clip) {
            owner.pause()
            owner.seek(START)
        }
        if (current.clip?.asset == clip && (current.phase == ClipPhase.PLAYING || current.phase == ClipPhase.LOADING)) {
            owner.pause()
        } else {
            owner.play(PackKey(title, clip))
            if (current.clip?.asset == clip) owner.speed(speed)
        }
    }

    internal fun volume(gain: Float) = owner.volume(gain)

    public fun pause() {
        owner.pause()
    }

    public fun seek(
        clip: AssetId,
        positionMs: Long,
    ) {
        if (current.clip?.asset == clip) owner.seek(positionMs)
    }

    public fun speed(
        clip: AssetId,
        rate: Float,
    ) {
        if (current.clip?.asset != clip) return
        ClipSpeed.entries.firstOrNull { it.rate == rate }?.let(owner::speed)
    }

    override fun close() {
        owner.close()
    }

    private companion object {
        const val START = 0L
    }
}
