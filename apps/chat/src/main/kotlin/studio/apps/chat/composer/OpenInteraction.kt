package studio.apps.chat.composer

import studio.engine.query.InteractionView
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** Scope the open view to the director's routed thread and its completed reveal prefix. */
internal class InteractionScope(
    val routedThread: ThreadId?,
    val priorRevealed: Boolean,
    val revealedThrough: Int,
)

internal class ProjectedBottom(
    private val base: BottomRequest,
    val tray: OptionTray? = null,
) {
    val request: BottomRequest
        get() = if (tray?.open == false) base.copy(interaction = null) else base
}

/**
 * Project once per open interaction. Playback completion supplies a fresh view on retry.
 * The session verifies the version, resolves only the selected spoken line and returns
 * a confirmation only when it accepts the single Choose input.
 */
internal fun BottomRequest.projectInteraction(
    scope: InteractionScope,
    current: () -> InteractionView?,
    confirm: (Input.Choose) -> ConfirmedReply?,
): ProjectedBottom =
    projectTray(scope, current) { view, labels ->
        OptionTray.projected(thread, labels) { position ->
            if (current() != view) return@projected null
            confirm(Input.Choose(view.index, view.options[position].index))
        }
    }

internal fun BottomRequest.projectTray(
    scope: InteractionScope,
    current: () -> InteractionView?,
    createTray: (InteractionView, List<ReplyOption>) -> OptionTray,
): ProjectedBottom {
    val idle = ProjectedBottom(copy(interaction = null))
    if (selected || !scope.priorRevealed) return idle
    val view = current() ?: return idle
    val pending = view.route(scope)?.takeIf { it.thread == thread } ?: return idle
    val request = copy(interaction = pending)
    if (pending.kind != PendingKind.REPLY) return ProjectedBottom(request)
    val options = view.options
    if (options.isEmpty()) return idle
    val labels = options.map { ReplyOption(it.label, spokenLine = null, enabled = !it.tried) }
    return ProjectedBottom(request, createTray(view, labels))
}

private fun InteractionView.route(scope: InteractionScope): PendingArea? {
    val kind = present.pendingKind() ?: return null
    // A reply belongs to the script question even when another chat is now focused.
    if (kind == PendingKind.REPLY && (context as? OpContext.InThread)?.id != scope.routedThread) return null
    val proof = anchor?.takeIf { kind == PendingKind.PROOF }
    if (proof != null && proof.seq > scope.revealedThrough) return null
    val owner = proof?.thread ?: scope.routedThread ?: return null
    return PendingArea(owner, kind, revealed = true)
}

private fun Presentation.pendingKind(): PendingKind? =
    when (this) {
        Presentation.REPLY -> PendingKind.REPLY
        Presentation.PROOF -> PendingKind.PROOF
        Presentation.TOOL -> PendingKind.TOOL
        Presentation.CARD -> PendingKind.CARD
        Presentation.DIALOG, Presentation.ACTION -> null
    }
