package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.AppDef
import studio.script.model.ir.Details
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** Bind the director occurrence cursor to the exact published frame, even across equal item sequences. */
public class AppDisclosure(val source: SessionState, val through: Long, val reveals: List<AppReveal>)

/** The director disclosures and author-verified notice table belong to this exact playback. */
public fun TitleSession.appInfoFacts(
    frame: SessionState,
    visible: AppDef,
    storage: String?,
    disclosure: AppDisclosure,
    answerable: Boolean,
    notices: Map<Int, AppNotice>,
): AppFacts? {
    if (frame !== disclosure.source || !canInspect(frame) || !hasApp(Target.App(visible.id))) return null
    val reveals = disclosure.reveals.takeWhile { it.index <= disclosure.through }
    for (reveal in reveals) {
        val added = reveal.emit as? Emit.ItemAdded ?: continue
        val pill = added.item as? Item.Pill ?: continue
        if (pill.seq > frame.view.revealed || pill !in frame.view.items(added.context)) return null
    }
    val facts = revealedAppFacts(visible, storage, reveals, disclosure.through, notices, null) ?: return null
    val answer = if (!answerable || frame.appTargets().isEmpty()) null else Details(Target.App(visible.id))
    return facts.copy(answer = answer).takeIf { state.value === frame }
}

private fun TitleSession.canInspect(frame: SessionState): Boolean =
    state.value === frame && frame.status == SessionStatus.PLAYING && frame.restoredRecap == null &&
        !frame.director.locked && frame.director.gate == null && frame.director.recap == null &&
        frame.director.ending == null && frame.view.revealed == frame.director.revealed

// As with the session's other tool selectors, option assignments stay in the engine.
private fun SessionState.appTargets(): List<Details> {
    if (decisionContext == null) return emptyList()
    val active = interaction?.takeIf { it.present == Presentation.TOOL } ?: return emptyList()
    val definition = view.pack?.interactions?.getOrNull(active.index) ?: return emptyList()
    val tried = view.raw.pending.attempt(active.index).tried
    return buildList {
        definition.options.forEachIndexed { index, option ->
            if (index !in tried) {
                for (target in option.targets) if (target is Details && target.of is Target.App) add(target)
            }
        }
    }
}

/** Unnamed visible panels are local misses. Only named selections go to the session's single writer. */
public fun TitleSession.routeAppInfo(
    frame: SessionState,
    input: Input.Submit,
    miss: (SessionState) -> Unit,
    send: () -> Boolean,
): Boolean {
    if (!canInspect(frame) || frame.interaction?.index != input.interaction) return false
    val app = (input.target as? Details)?.of as? Target.App ?: return false
    if (input != Input.Submit(input.interaction, Details(app)) || !hasApp(app)) return false
    val targets = frame.appTargets()
    if (targets.isEmpty() || state.value !== frame) return false
    if (input.target in targets) return send()
    miss(frame)
    return true
}
