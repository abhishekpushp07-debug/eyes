package studio.ui.phone.shell

import studio.kernel.AppId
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

/** One UI-thread owner for the decorative keyboard and status mark. Read both from one frame. */
internal class WatchSurface(private val plainLabel: String) {
    data class Frame(val spaceBarLabel: String, val indicatorId: String?)

    private val plain = Frame(plainLabel, null)
    private var current: Visit? = null
    var frame = plain
        private set

    /** Project each committed shell change. Covered apps can still be at the top of the stack. */
    fun bind(
        state: PhoneUiState<*>,
        appearance: WatchAppearance<AppId>?,
        active: Boolean,
        legacyLabel: String = plainLabel,
    ): Visit? {
        val route = state.current as? PhoneRoute.App
        if (route == null || state.locked || state.scene != null || state.modal?.coversContext == true) {
            current?.interrupt()
            return null
        }
        return show(route.app, appearance, legacyLabel, active)
    }

    /** Capture this visit in the condition subscription, including on re-entry to the same app. */
    fun <AppId : Any> show(
        app: AppId,
        appearance: WatchAppearance<AppId>?,
        legacyLabel: String = plainLabel,
        active: Boolean = false,
    ): Visit {
        val off = if (appearance == null) Frame(legacyLabel, null) else plain
        val on = when (val skin = WatchSkin.resolve(appearance, app, active = true)) {
            WatchSkin.Plain -> off
            is WatchSkin.Watched -> Frame(skin.spaceBarLabel, skin.indicatorId)
        }
        return Visit(off, on).also {
            current = it
            it.update(active)
        }
    }

    inner class Visit internal constructor(private val off: Frame, private val on: Frame) {
        fun update(active: Boolean) {
            if (current === this) frame = if (active) on else off
        }

        fun interrupt() {
            if (current !== this) return
            current = null
            frame = plain
        }
    }
}
