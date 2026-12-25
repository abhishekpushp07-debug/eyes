package studio.ui.phone.scene

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.StoryClock

/** Only already-revealed beats and granted pins enter the view. */
@Immutable
internal data class SceneUi(
    val place: PlaceId,
    val heading: String?,
    val time: StoryClock?,
    val beats: ImmutableList<String>,
    val pins: ImmutableList<PinId>,
)
