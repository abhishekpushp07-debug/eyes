package studio.app.book3

import studio.surfaces.unlock.unlockSurface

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
}
