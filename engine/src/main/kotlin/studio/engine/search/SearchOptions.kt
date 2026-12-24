package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.query.OptionView
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.matchingOption
import studio.engine.vm.offerOptions
import studio.engine.vm.selection
import studio.engine.world.Item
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
            if (frame.answer(open.index, index) == null) null else OptionView(index, option.label, index in tried)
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
    val input = frame.answer(open.index, option.index) ?: return false
    playFrom(frame, input) { accepted, _ -> completed(accepted) }
    return true
}

private fun SessionState.searchable(): Boolean {
    val open = interaction ?: return false
    return status == SessionStatus.PLAYING && !director.locked && director.gate == null &&
        director.mode == DirectorMode.IDLE && open.present == Presentation.TOOL && open.tool == "search"
}

private fun SessionState.answer(
    interaction: Int,
    position: Int,
): Input.Submit? {
    val definition = view.pack?.interactions?.getOrNull(interaction) ?: return null
    val option = definition.options.getOrNull(position) ?: return null
    for (target in option.targets.filterIsInstance<Target.Message>()) {
        for (row in view.items(OpContext.InThread(target.thread))) {
            if (row !is Item.Bubble) continue
            val selection = view.raw.selection(target, row.seq) ?: continue
            if (definition.matchingOption(selection) ==
                position
            ) {
                return Input.Submit(interaction, target.thread, row.seq)
            }
        }
    }
    return null
}
