package studio.ui.phone.shell

import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppRoute

/** A result can navigate only while its playback and the exact revealed row are still on this phone. */
public class MessageLinks {
    private var active: InstalledMount? = null
    private var navigate: ((ThreadId, Int) -> Unit)? = null

    internal fun attach(
        installation: PhoneInstallation,
        mount: InstalledMount,
    ) {
        active = mount
        val owner = installation.owner
        val playback = owner.state.value.playback
        navigate = open@{ thread, seq ->
            val state = owner.state.value
            if (state.playback != playback || state.status != SessionStatus.PLAYING ||
                !mount.host.attachedTo(owner)
            ) {
                return@open
            }
            if (state.director.locked || state.director.gate != null) return@open
            val context = OpContext.InThread(thread)
            val items = state.view.items(context)
            val row = items.getOrNull(items.binarySearchBy(seq) { it.seq })
            if (row !is Item.Bubble) return@open
            val app =
                installation.title.cast.threads
                    .singleOrNull { it.id == thread }
                    ?.host ?: return@open
            val overlay = mount.controller.state.modal ?: return@open
            if (overlay.required || overlay.key != state.interaction?.index?.toString()) return@open
            mount.controller.dispatch(PhoneAction.HideOverlay(overlay.key, overlay.owner))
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
        navigate?.invoke(thread, seq)
    }
}
