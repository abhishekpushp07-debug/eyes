package studio.ui.phone.shell

import androidx.compose.runtime.Stable
import studio.kernel.AppId
import studio.kernel.PlaceId

private const val HALF_VISIBLE = 0.5f
private const val FULLY_VISIBLE = 1f

/** The session supplies the context mapping, so the shell cannot inspect app-specific route payloads. */
@Stable
internal class FocusReporter<R, C : Any>(
    private val route: (AppId, R) -> C?,
    private val scene: (PlaceId) -> C,
    private val send: (C?) -> Unit,
) {
    private var reported = false
    private var previous: C? = null

    fun observe(
        phone: PhoneUiState<R>?,
        resumed: Boolean,
        opening: Float = FULLY_VISIBLE,
    ) {
        publish(if (resumed) visibleContext(phone, opening) else null)
    }

    fun publish(next: C?) {
        if (reported && previous == next) return
        previous = next
        reported = true
        send(next)
    }

    /** Somebody else has moved him since. The next page is told again, also when it is the same one. */
    fun forget() {
        reported = false
    }

    fun visibleContext(
        phone: PhoneUiState<R>?,
        opening: Float,
    ): C? {
        if (phone == null || phone.locked || phone.modal?.coversContext == true) return null
        phone.scene?.let { return scene(it) }
        if (!opening.isFinite() || opening < HALF_VISIBLE) return null
        return when (val top = phone.current) {
            is PhoneRoute.App -> route(top.app, top.route)
            PhoneRoute.Home -> null
        }
    }
}
