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

/** A validated post has already paid the delay, even if focus clears it before recap dismissal. */
internal fun Restored.attendedDraft(title: TitlePack): Int? {
    val saved = point ?: return null
    if (title.manifest.attention != AttentionMode.FREE || saved.elapsedHoldMs != ZERO_MS) return null
    val dismissed = file?.view?.player?.dismissedNotices ?: return null
    val seq = saved.revealed.inc()
    if (seq !in dismissed && saved.notices.none { it.seq == seq }) return null
    val next = step.emits.firstOrNull { it is Emit.ItemAdded && it.item.seq == seq } as? Emit.ItemAdded ?: return null
    return seq.takeIf { title.draft(next.context, next.item).isNotEmpty() }
}
