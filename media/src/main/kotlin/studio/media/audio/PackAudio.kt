package studio.media.audio

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.coroutineScope
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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
public class PackAudio private constructor(
    lifecycle: Lifecycle,
    private val title: TitleId,
    private val sound: TitleSound?,
    private val owner: ClipLifecycle,
) : AutoCloseable {
    public constructor(
        context: Context,
        lifecycle: Lifecycle,
        title: TitleId,
        clips: Map<AssetId, ContentHash>,
        openAsset: (TitleId, AssetId, ContentHash) -> Outcome<InputStream>,
    ) : this(lifecycle, title, null, ClipLifecycle.create(context, lifecycle, ClipAssets(title, clips, openAsset)))

    public constructor(
        mixer: TitleSound,
        lifecycle: Lifecycle,
        title: TitleId,
        clips: Map<AssetId, ContentHash>,
        openAsset: (TitleId, AssetId, ContentHash) -> Outcome<InputStream>,
    ) : this(
        lifecycle,
        title,
        mixer,
        ClipLifecycle.create(mixer.app, lifecycle, ClipAssets(title, clips, openAsset), ownFocus = false),
    )

    private val listener =
        sound?.let { mixer ->
            mixer.voice.attach(owner, owner::volume)
            lifecycle.coroutineScope.launch {
                try {
                    owner.state.map { it.phase }.distinctUntilChanged().collect {
                        if (mixer.voice.owns(owner)) mixer.speaking(it == ClipPhase.PLAYING)
                    }
                } finally {
                    mixer.detach(owner)
                }
            }
        }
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
            pause()
            owner.seek(START)
        }
        if (current.clip?.asset == clip && (current.phase == ClipPhase.PLAYING || current.phase == ClipPhase.LOADING)) {
            pause()
        } else {
            if (sound?.prepareVoice(owner) == false) return
            owner.play(PackKey(title, clip))
            if (current.clip?.asset == clip) owner.speed(speed)
        }
    }

    public fun pause() {
        sound?.voice?.takeIf { it.owns(owner) }?.cancel()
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
        listener?.cancel()
        sound?.detach(owner)
        owner.close()
    }

    private companion object {
        const val START = 0L
    }
}
