package studio.app.book3

import androidx.compose.runtime.Composable
import studio.surfaces.unlock.unlockSurface
import studio.ui.phone.examine.examinedPhone

/** Phase 58: pictures and a phone under examination. */
internal object P58Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle) =
        listOf(
            unlockSurface(
                at.owner,
                at.title,
                at.tools.media
                    ?.images
                    ?.forTitle(at.title)
                    ?.images,
            ),
        )

    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) = examinedPhone(at.owner, at.title, content)
}
