package studio.ui.phone.shell

import studio.kernel.Registry
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceStyle

internal data class SurfaceRequest<V>(
    val key: String,
    val view: V,
    val style: SurfaceStyle,
    val required: Boolean,
    val canPin: Boolean,
)

internal sealed interface SurfaceResult<out T> {
    data class Submit<T>(
        val target: T,
    ) : SurfaceResult<T>

    data class Choose(
        val index: Int,
    ) : SurfaceResult<Nothing>

    data object Dismiss : SurfaceResult<Nothing>
}

internal fun <V : Any> Registry<String, V>.renderer(
    kind: String,
    card: V,
): V = this[kind] ?: this["card"] ?: card

/** Each callback is bound to a single request, including callbacks retained across a transition. */
internal class SurfaceLayer<T, V>(
    private val request: SurfaceRequest<V>,
    private val options: Int,
    private val active: () -> Overlay?,
    private val dispatch: (PhoneAction<Nothing>) -> Unit,
    private val respond: (SurfaceResult<T>) -> Unit,
) : SurfaceHost<T> {
    private var finished = false

    fun present() {
        val overlay = Overlay(request.key, request.required, request.style == SurfaceStyle.Full)
        if (!finished) dispatch(PhoneAction.ShowOverlay(overlay))
    }

    fun pin(pinned: Boolean) {
        val overlay = active() ?: return
        if (request.canPin && !finished && overlay.key == request.key) {
            dispatch(PhoneAction.ShowOverlay(overlay.copy(pinned = pinned)))
        }
    }

    override fun submit(target: T) = finish(SurfaceResult.Submit(target))

    override fun choose(optionIndex: Int) {
        if (optionIndex in FIRST_OPTION until options) finish(SurfaceResult.Choose(optionIndex))
    }

    override fun dismiss() {
        if (!request.required) finish(SurfaceResult.Dismiss)
    }

    private fun finish(result: SurfaceResult<T>) {
        if (finished || active()?.key != request.key) return
        finished = true
        respond(result)
        dispatch(PhoneAction.HideOverlay(request.key))
    }
}

private const val FIRST_OPTION = 0
