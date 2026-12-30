package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.phone.PhoneContents
import studio.engine.query.OptionView
import studio.engine.query.heldPins
import studio.engine.query.permitsAnswer
import studio.engine.query.shows
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.matchingOption
import studio.engine.vm.offerOptions
import studio.engine.vm.selection
import studio.kernel.Fold
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.ir.parts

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
    val phone = contents(frame)
    return definition.options
        .mapIndexedNotNull { index, option ->
            if (answer(phone, open.index, index) == null) null else OptionView(index, option.label, index in tried)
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
    val input = answer(contents(frame), open.index, option.index) ?: return false
    if (state.value !== frame) return false
    playFrom(frame, input) { accepted, _ -> completed(accepted) }
    return true
}

private fun SessionState.searchable(): Boolean {
    val open = interaction ?: return false
    return status == SessionStatus.PLAYING && !director.locked && director.gate == null &&
        director.mode == DirectorMode.IDLE && open.present == Presentation.TOOL && open.tool == "search"
}

/** The first way to hand this option in that he has before him now, and that means this option and no earlier one. */
private fun TitleSession.answer(
    phone: PhoneContents,
    interaction: Int,
    position: Int,
): Input.Submit? {
    val frame = phone.frame
    val definition = phone.pack?.interactions?.getOrNull(interaction) ?: return null
    val option = definition.options.getOrNull(position) ?: return null
    return option.targets
        .asSequence()
        .filter { phone.isBefore(it) }
        .flatMap { frame.handedIn(interaction, it) }
        .firstOrNull { input ->
            val named = frame.view.raw.selection(input.target, input.seq)
            named != null && definition.matchingOption(named) == position &&
                permitsAnswer(frame, input, listOf(input.target))
        }
}

/** A message is handed in as a row of its chat, everything else as it is. */
private fun SessionState.handedIn(
    interaction: Int,
    target: Target,
): Sequence<Input.Submit> {
    val chat = (target as? Target.Message)?.thread ?: return sequenceOf(Input.Submit(interaction, target))
    return view.items(OpContext.InThread(chat)).asSequence().map { Input.Submit(interaction, chat, it.seq) }
}

/** Whether he can have [target] before him now, and for nothing. What several things make is there when each of them is. */
private fun PhoneContents.isBefore(target: Target): Boolean =
    when (target) {
        is Target.App -> title.manifest.apps.any { it.id == target.id }
        is Target.Text -> Fold.tokens(target.folded).isNotEmpty()
        is Target.Pin -> target.id in frame.heldPins
        is Target.Message -> opensChat(target.thread)
        is Target.Line, is LogRowTarget, is Target.Time -> openPapers().any { pack?.shows(it, target) == true }
        else -> target.parts().ifEmpty { null }?.all { isBefore(it) } ?: (opens(target) || frame.holds(target))
    }

/** A place on a model or a picture that came with a clue in his hand. */
private fun SessionState.holds(place: Target): Boolean {
    val asset = (place as? Target.Hotspot)?.asset ?: return false
    val pack = view.pack ?: return false
    val grants =
        pack.header.assetRefs
            .filter { it.id == asset.value }
            .mapNotNull { it.op }
    return grants.any { (pack.ops.getOrNull(it) as? Op.Grant)?.pin in heldPins }
}
