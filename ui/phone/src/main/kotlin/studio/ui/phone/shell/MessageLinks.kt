package studio.ui.phone.shell

import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppRoute

/** A result can navigate only while its playback and the exact revealed row are still on this phone. */
public class MessageLinks {
    private var active: InstalledMount? = null
    private var navigate: ((ThreadId, Int, Boolean) -> Unit)? = null

    internal fun attach(
        installation: PhoneInstallation,
        mount: InstalledMount,
    ) {
        active = mount
        val owner = installation.owner
        val playback = owner.state.value.playback
        navigate = follow@{ thread, seq, fromChat ->
            val state = owner.state.value
            if (state.playback != playback || !mount.host.attachedTo(owner)) return@follow
            val context = OpContext.InThread(thread)
            if (!state.delivered(context, seq)) return@follow
            val app = installation.routes.destination(context)?.app ?: return@follow
            if (!mount.leaveSearch(fromChat, state)) return@follow
            mount.host.nav.open(app, AppRoute(app, thread, seq.toLong()))
        }
    }

    internal fun detach(mount: InstalledMount) {
        if (mount === active) {
            active = null
            navigate = null
        }
    }

    public fun open(
        thread: ThreadId,
        seq: Int,
    ) {
        navigate?.invoke(thread, seq, false)
    }

    /** Transfer an attachment only after the exact conversation and revealed line have opened. */
    public fun openEvidence(
        thread: ThreadId,
        seq: Int,
    ): Boolean {
        val mount = active ?: return false
        val before = mount.controller.state.current
        openFromChat(thread, seq)
        val after = mount.controller.state.current as? PhoneRoute.App ?: return false
        return active === mount && before != after && after.route.thread == thread && after.route.at == seq.toLong()
    }

    public fun openFromChat(
        thread: ThreadId,
        seq: Int,
    ) {
        navigate?.invoke(thread, seq, true)
    }
}

private fun SessionState.delivered(
    context: OpContext.InThread,
    seq: Int,
): Boolean {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return false
    val items = view.items(context)
    return items.getOrNull(items.binarySearchBy(seq) { it.seq }) is Item.Bubble
}

private fun InstalledMount.leaveSearch(
    fromChat: Boolean,
    state: SessionState,
): Boolean {
    val phone = controller.state
    if (phone.locked || phone.scene != null) return false
    if (fromChat) return phone.modal == null && phone.current is PhoneRoute.App
    val overlay = phone.modal ?: return false
    if (overlay.required || overlay.key != state.interaction?.index?.toString()) return false
    controller.dispatch(PhoneAction.HideOverlay(overlay.key, overlay.owner))
    return true
}
