package studio.ui.phone.shell

import studio.engine.edit.messageBehind
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.FileContent
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppRoute

/** A result can navigate only while its playback and the exact revealed row are still on this phone. */
public class MessageLinks {
    private enum class Origin { TOOL, CHAT, EVIDENCE, PAGE }

    private var active: InstalledMount? = null
    private var navigate: ((ThreadId, Int, Origin) -> Unit)? = null

    internal fun attach(
        installation: PhoneInstallation,
        mount: InstalledMount,
    ) {
        active = mount
        val owner = installation.owner
        val playback = owner.state.value.playback
        navigate = follow@{ thread, seq, origin ->
            val state = owner.state.value
            if (state.playback != playback || !mount.host.attachedTo(owner)) return@follow
            val route = owner.messageRoute(state, installation.title, installation.routes, thread, seq) ?: return@follow
            if (origin == Origin.EVIDENCE && route.thread != thread) return@follow
            val parent = installation.routes.destination(OpContext.InApp(route.app)) ?: return@follow
            if (owner.state.value !== state || !mount.leaveSearch(origin != Origin.TOOL, state)) return@follow
            if (origin == Origin.PAGE) {
                mount.controller.openOver(parent.copy(route = route))
            } else {
                mount.controller.openChild(parent, route)
            }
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
        navigate?.invoke(thread, seq, Origin.TOOL)
    }

    /** Transfer an attachment only after the exact conversation and revealed line have opened. */
    public fun openEvidence(
        thread: ThreadId,
        seq: Int,
    ): Boolean {
        val mount = active ?: return false
        val before = mount.controller.state.current
        navigate?.invoke(thread, seq, Origin.EVIDENCE)
        val after = mount.controller.state.current as? PhoneRoute.App ?: return false
        return active === mount && before != after && after.route.thread == thread && after.route.at == seq.toLong()
    }

    public fun openFromChat(
        thread: ThreadId,
        seq: Int,
    ) {
        navigate?.invoke(thread, seq, Origin.CHAT)
    }

    /** Back brings him to the page on which he touched it, not to the list of his chats. */
    public fun openOver(
        thread: ThreadId,
        seq: Int,
    ) {
        navigate?.invoke(thread, seq, Origin.PAGE)
    }
}

/** A saved chat belongs to its revealed document. It must never open as a live conversation. */
internal fun TitleSession.messageRoute(
    frame: SessionState,
    title: TitlePack,
    routes: InstalledRoutes,
    thread: ThreadId,
    seq: Int,
): AppRoute? {
    if (state.value !== frame || !frame.canNavigate()) return null
    if (!Phones.holds(frame, OpContext.InThread(thread))) return null
    val row = frame.bubble(thread, seq) ?: return null
    val definition = title.cast.threads.singleOrNull { it.id == thread } ?: return null
    val archived = definition.kind == ThreadKind.ARCHIVE || title.ownsSeed(thread, row.seq)
    val context =
        if (archived) {
            if (!row.isArchiveLine() || !uniqueArchive(frame, thread, row.seq)) return null
            val app = title.manifest.apps.singleOrNull { it.kind == "files" } ?: return null
            OpContext.InApp(app.id)
        } else {
            OpContext.InThread(thread)
        }
    return routes.destination(context)?.route?.copy(at = row.seq.toLong())
}

private fun TitlePack.ownsSeed(
    thread: ThreadId,
    seq: Int,
): Boolean =
    seq < FIRST_LIVE_SEQUENCE && files?.files.orEmpty().any { (it.source as? FileContent.OldChat)?.id == thread }

private fun SessionState.canNavigate(): Boolean =
    status == SessionStatus.PLAYING && !director.locked && director.gate == null

/** The message at [line], or the one that [line] changed. */
private fun SessionState.bubble(
    thread: ThreadId,
    line: Int,
): Item.Bubble? {
    val context = OpContext.InThread(thread)
    val items = view.items(context)
    val seq = view.messageBehind(context, line) ?: return null
    return items.getOrNull(items.binarySearchBy(seq) { it.seq }) as? Item.Bubble
}

private const val FIRST_LIVE_SEQUENCE = 0

private fun Item.Bubble.isArchiveLine(): Boolean = seq < FIRST_LIVE_SEQUENCE && at != null && body is Body.Text

/** The one-shot route contains only a sequence, so even malformed duplicate addresses fail closed. */
private fun TitleSession.uniqueArchive(
    frame: SessionState,
    thread: ThreadId,
    seq: Int,
): Boolean {
    val directory = revealedFiles(frame) ?: return false
    val match =
        directory.files
            .asSequence()
            .mapNotNull { (it.source as? FileContent.OldChat)?.id }
            .singleOrNull { frame.bubble(it, seq)?.isArchiveLine() == true }
    return match == thread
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
