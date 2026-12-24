package studio.app

import studio.kernel.TitleId

internal val soloTitle: TitleId? = null

internal data class TitleLink(
    val id: TitleId,
    val episode: Int? = null,
)

internal val StudioActivity.launchLink: TitleLink? get() = null
