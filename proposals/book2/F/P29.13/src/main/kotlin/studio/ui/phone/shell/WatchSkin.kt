package studio.ui.phone.shell

import studio.script.model.WatchAppearance

/** One immutable decoration for the simulated phone. Plain clears both fields on every redraw. */
internal sealed interface WatchSkin {
    val spaceBarLabel: String?
    val indicatorId: String?

    data object Plain : WatchSkin {
        override val spaceBarLabel: String? = null
        override val indicatorId: String? = null
    }

    data class Watched(override val spaceBarLabel: String, override val indicatorId: String) : WatchSkin

    companion object {
        fun <AppId> resolve(appearance: WatchAppearance<AppId>?, app: AppId, active: Boolean): WatchSkin =
            if (active && appearance != null && !appearance.isClean(app)) {
                Watched(appearance.spaceBarLabel, appearance.indicatorId)
            } else {
                Plain
            }
    }
}
