package studio.ui.phone.shell

import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
internal class SurfaceLayer<T, V> private constructor(
    private val request: SurfaceRequest<V>,
    private val options: Int,
    private val active: () -> Overlay?,
    private val dispatch: (PhoneAction<Nothing>) -> Unit,
    private val deliver: (SurfaceResult<T>, (Boolean) -> Unit) -> Unit,
) : SurfaceHost<T> {
    constructor(
        request: SurfaceRequest<V>,
        options: Int,
        active: () -> Overlay?,
        dispatch: (PhoneAction<Nothing>) -> Unit,
        respond: (SurfaceResult<T>) -> Boolean,
    ) : this(request, options, active, dispatch, { result, done -> done(respond(result)) })

    private val owner = OverlayOwner()
    private var finished = false
    private var ui: CoroutineScope? = null
    private var lifetime: Job? = null
    private var revalidate: (() -> Boolean)? = null

    fun onReopen(check: () -> Boolean) {
        revalidate = check
    }

    fun present() {
        prepare()
        observeOwner()
    }

    /** Install in the local controller without starting work for an uncommitted composition. */
    fun prepare() {
        if (finished || ui?.isActive == false) return
        val overlay = Overlay(request.key, request.required, request.style == SurfaceStyle.Full, owner = owner)
        dispatch(PhoneAction.ShowOverlay(overlay))
    }

    fun observeOwner() {
        val scope = ui ?: return
        if (scope.isActive && active()?.owner === owner && lifetime?.isActive != true) lifetime = watchOwner(scope)
    }

    // The UI dispatcher also owns disposal. A replacement must survive the previous scope's cancellation.
    private fun watchOwner(scope: CoroutineScope): Job =
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                snapshotFlow { active()?.owner }.first { it !== owner }
            } finally {
                if (!isActive) dispatch(PhoneAction.HideOverlay(request.key, owner))
            }
        }

    private fun readyToPin(): Boolean = request.canPin && !finished && ui?.isActive != false

    fun pin(pinned: Boolean) {
        val overlay = active() ?: return
        if (!readyToPin() || overlay.owner !== owner || overlay.pinned == pinned) return
        if (!pinned && revalidate?.invoke() == false) return
        dispatch(PhoneAction.ShowOverlay(overlay.copy(pinned = pinned)))
    }

    override fun submit(target: T) = finish(SurfaceResult.Submit(target))

    override fun choose(optionIndex: Int) {
        if (optionIndex in FIRST_OPTION until options) finish(SurfaceResult.Choose(optionIndex))
    }

    override fun dismiss() {
        if (!request.required) finish(SurfaceResult.Dismiss)
    }

    /** The same way out for a finger, and for what he has given while the story was busy. */
    internal fun finish(result: SurfaceResult<T>) {
        val overlay = active() ?: return
        if (finished || overlay.pinned || overlay.owner !== owner) return
        finished = true
        // Claim before the callback, which can synchronously publish the next request.
        deliver(result) { accepted ->
            if (accepted) {
                dispatch(PhoneAction.HideOverlay(request.key, owner))
            } else {
                finished = false
            }
        }
    }

    companion object {
        fun <T, V> awaiting(
            request: SurfaceRequest<V>,
            options: Int,
            controller: ShellController<*>,
            ui: CoroutineScope,
            deliver: (SurfaceResult<T>, (Boolean) -> Unit) -> Unit,
        ): SurfaceLayer<T, V> =
            SurfaceLayer(request, options, { controller.state.overlay }, controller::dispatch, deliver).also {
                it.ui =
                    ui
            }
    }
}

private const val FIRST_OPTION = 0
