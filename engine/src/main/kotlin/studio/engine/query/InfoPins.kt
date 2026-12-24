package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.VisibleInfo

/** The title can bind a manual offer to the page as a whole. A different page cannot claim it. */
internal fun SessionState.matchingInfoGrant(target: InfoTarget): PinId? {
    if (!canSaveInfo() || !viewing(target) || groupPage(target.thread)?.includes(target) != true) return null
    return offeredInfo(target.thread)
}

private fun SessionState.canSaveInfo(): Boolean =
    status == SessionStatus.PLAYING && !director.locked && director.gate == null

private fun SessionState.offeredInfo(thread: ThreadId): PinId? {
    val source = "info(${thread.value})"
    return view.offers.entries
        .singleOrNull { it.value.source == source }
        ?.key
}

internal fun SessionState.infoBookmarks(): PersistentList<Pair<InfoTarget, VisibleInfo>> {
    val saved = viewState.infoPins
    if (saved.isEmpty()) return persistentListOf()
    val pages = saved.map { it.thread }.distinct().associateWith { groupPage(it) }
    return saved
        .mapNotNull { key ->
            val visible = pages[key.thread] ?: return@mapNotNull null
            if (visible.includes(key)) key to visible else null
        }.toPersistentList()
}

internal fun SessionState.editInfoPin(
    target: InfoTarget,
    saved: Boolean,
): ViewState? {
    val pins = viewState.infoPins
    if (!canSaveInfo()) return null
    if (saved == (target in pins) || groupPage(target.thread)?.includes(target) != true) return null
    if (saved && (!viewing(target) || !hasPinRoom() || offeredInfo(target.thread) != null)) return null
    val next = if (saved) pins.adding(target) else pins.removing(target)
    return viewState.copy(player = viewState.player.copy(infoPins = next))
}

private fun SessionState.viewing(target: InfoTarget): Boolean =
    director.mode == DirectorMode.IDLE && director.focus == OpContext.InThread(target.thread)

private fun SessionState.groupPage(thread: ThreadId): VisibleInfo? {
    val pack = view.pack ?: return null
    return view.raw.infoAt(pack, thread, view.revealed)
}

private fun VisibleInfo.includes(target: InfoTarget): Boolean =
    this.target(target.row) == target || members.keys.any { "member:${it.value}" == target.row }
