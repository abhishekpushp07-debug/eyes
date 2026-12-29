package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.phone.holds
import studio.engine.query.OptionView
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.matchingOption
import studio.engine.vm.offerOptions
import studio.engine.vm.selection
import studio.engine.world.Item
import studio.kernel.Fold
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** Keep hidden option labels inside the engine until the title permits a list fallback. */
internal fun TitleSession.allowedSearchOptions(
    frame: SessionState,
    misses: Int,
    elapsedMs: Long = 0L,
): PersistentList<OptionView> {
    val open = frame.interaction ?: return persistentListOf()
    if (state.value !== frame || !frame.searchable()) return persistentListOf()
    val pack = frame.view.pack ?: return persistentListOf()
    if (!pack.offerOptions(open.index, misses, elapsedMs)) return persistentListOf()
    val definition = pack.interactions.getOrNull(open.index) ?: return persistentListOf()
    val tried =
        frame.view.raw.pending
            .attempt(open.index)
            .tried
    return definition.options
        .mapIndexedNotNull { index, option ->
            if (answer(frame, open.index, index) == null) null else OptionView(index, option.label, index in tried)
        }.toPersistentList()
}

/** Re-resolve the revealed row at tap time. Never submit a hidden option number. */
internal fun TitleSession.submitSearchOption(
    frame: SessionState,
    option: OptionView,
    misses: Int,
    elapsedMs: Long = 0L,
    completed: (Boolean) -> Unit,
): Boolean {
    if (option.tried || option !in allowedSearchOptions(frame, misses, elapsedMs)) return false
    val open = frame.interaction ?: return false
    val input = answer(frame, open.index, option.index) ?: return false
    if (state.value !== frame) return false
    playFrom(frame, input) { accepted, _ -> completed(accepted) }
    return true
}

private fun SessionState.searchable(): Boolean {
    val open = interaction ?: return false
    return status == SessionStatus.PLAYING && !director.locked && director.gate == null &&
        director.mode == DirectorMode.IDLE && open.present == Presentation.TOOL && open.tool == "search"
}

private fun TitleSession.answer(
    frame: SessionState,
    interaction: Int,
    position: Int,
): Input.Submit? {
    val view = frame.view
    val definition = view.pack?.interactions?.getOrNull(interaction) ?: return null
    val option = definition.options.getOrNull(position) ?: return null
    if (definition.options.none { item -> item.targets.any { it is Target.Message } }) {
        val target =
            option.targets.firstOrNull {
                available(it) && definition.matchingOption(it) == position
            } ?: return null
        return Input.Submit(interaction, target)
    }
    return frame.messageAnswer(interaction, definition, position)
}

private fun SessionState.messageAnswer(
    interaction: Int,
    definition: InteractionDef,
    position: Int,
): Input.Submit? {
    val option = definition.options[position]
    for (target in option.targets.filterIsInstance<Target.Message>()) {
        val chat = OpContext.InThread(target.thread)
        for (row in view.items(chat).takeIf { view.holds(chat) }.orEmpty()) {
            if (row !is Item.Bubble) continue
            val selection = view.raw.selection(target, row.seq) ?: continue
            if (definition.matchingOption(selection) == position) {
                return Input.Submit(interaction, target.thread, row.seq)
            }
        }
    }
    return null
}

/** A text or app choice can name a real target without publishing a hidden message or option number. */
private fun TitleSession.available(target: Target): Boolean =
    when (target) {
        is Target.App -> hasApp(target)
        is Target.Text -> Fold.tokens(target.folded).isNotEmpty()
        else -> false
    }
