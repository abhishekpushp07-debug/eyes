package studio.ui.phone.plugin

import kotlinx.coroutines.flow.Flow
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef

/** The exact revealed bubble remains necessary even when an asset ID is reused. */
public class VoiceTarget(
    public val thread: ThreadId,
    public val item: Item.Bubble,
    public val asset: AssetRef,
)

/** Only the selected row consumes position updates. Position is sampled at draw time. */
public data class VoicePlayback(
    public val selected: Boolean = false,
    public val playing: Boolean = false,
    public val unavailable: Boolean = false,
    public val rate: Float = NORMAL,
) {
    private companion object {
        const val NORMAL = 1f
    }
}

/** Playback for a verified voice note in the active episode. No paths or player objects cross this boundary. */
public interface AudioSlot {
    public fun updates(target: VoiceTarget): Flow<VoicePlayback>

    public fun positionMs(target: VoiceTarget): Long

    public fun toggle(
        target: VoiceTarget,
        rate: Float,
    )

    public fun seek(
        target: VoiceTarget,
        positionMs: Long,
    )

    public fun speed(
        target: VoiceTarget,
        rate: Float,
    )
}

public interface AudioServices : PlaybackServices {
    public val audio: AudioSlot
}
