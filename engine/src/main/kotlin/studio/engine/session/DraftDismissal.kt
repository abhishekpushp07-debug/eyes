package studio.engine.session

import studio.engine.director.ZERO_MS
import studio.engine.director.draft
import studio.engine.vm.Emit
import studio.script.model.AttentionMode
import studio.script.model.pack.TitlePack

/** Only the saved copy can include a dismissal one row beyond the visible prefix. */
internal fun ViewState.withDraftDismissal(seq: Int?): ViewState {
    if (seq == null) return this
    return copy(player = player.copy(dismissedNotices = player.dismissedNotices.adding(seq)))
}

internal fun ViewState.withoutPendingDismissals(revealed: Int): ViewState {
    val saved = player.dismissedNotices
    if (saved.none { it > revealed }) return this
    return copy(player = player.copy(dismissedNotices = saved.removingAll { it > revealed }))
}

/** Unmarked saves still get their first announcement. A live post always wins. */
internal fun Restored.dismissedDraft(title: TitlePack): Int? {
    val saved = point ?: return null
    val dismissed = file?.view?.player?.dismissedNotices ?: return null
    if (dismissed.isEmpty() || title.manifest.attention != AttentionMode.FREE) return null
    val seq = saved.revealed.inc()
    if (seq !in dismissed || saved.elapsedHoldMs > ZERO_MS || saved.notices.any { it.seq == seq }) return null
    val next = step.emits.firstOrNull { it is Emit.ItemAdded && it.item.seq == seq } as? Emit.ItemAdded ?: return null
    return seq.takeIf { title.draft(next.context, next.item).isNotEmpty() }
}
