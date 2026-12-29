package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import studio.script.model.ir.AssetRef

/** A revealed film and the picture that stands for it while nothing moves. */
@Immutable
public data class PhoneClip(
    val film: AssetRef,
    val poster: AssetRef,
    val frames: Int,
    val fps: Int,
)

/**
 * A film in a page that does not see the player, such as a conversation or a paper. The page says which film and
 * whether it runs. Files, decoders and sound stay with the host, and one film moves at a time: the last that was asked.
 */
@Stable
public interface VideoSlot {
    @Composable
    @Suppress("ktlint:standard:function-naming") // Clip is the public Compose slot contract.
    public fun Clip(
        clip: PhoneClip,
        running: Boolean,
        modifier: Modifier,
        contentDescription: String?,
    )
}

/** Hosts that can show a film include this capability in PhoneHost.services. Null or missing: the poster is the page. */
public interface VideoServices {
    public val video: VideoSlot?
}
