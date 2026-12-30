package studio.ui.phone.scene

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorState
import studio.engine.director.ItemsPrefix
import studio.engine.director.RevealedWorld
import studio.engine.director.SceneStarts
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState

/** Never join two visits to the same place or use a future story time for the current scene. */
internal fun DirectorState.sceneUi(
    view: RevealedWorld,
    heading: (PlaceId) -> String?,
): SceneUi? {
    val current = scene ?: return null
    if (locked || revealed != view.revealed) return null
    val items = view.items(OpContext.InScene)
    val start = current.opening(items, revealed) ?: return null
    val header = items.getOrNull(start) as? Item.SceneHeader
    val label = header?.let { heading(it.place) }?.takeIf { it.isNotBlank() }
    val beats = mutableListOf<String>()
    val pins = linkedSetOf<PinId>()
    for (index in start until items.size) {
        val row = items[index]
        if (row is Item.PinDrop) pins.add(row.pin)
        beats.appendSceneText(row)
    }
    beats.addAll(current.partialBeats)
    return SceneUi(
        current.place,
        label,
        view.storyClock?.clock,
        beats.toPersistentList(),
        pins.toPersistentList(),
    )
}

/** The director owns scene presence. The shell keeps its route stack and any active overlay. */
internal fun <R> PhoneUiState<R>.withDirector(frame: SessionState): PhoneUiState<R> {
    val screen = frame.director
    val lock = screen.locked || frame.status != SessionStatus.PLAYING
    val visible = screen.scene?.place.takeUnless { lock || away }
    val next =
        if (lock ==
            locked
        ) {
            this
        } else {
            PhoneReducer.reduce(this, if (lock) PhoneAction.Lock else PhoneAction.Unlock)
        }
    if (scene == visible) return next
    return PhoneReducer.reduce(next, if (visible == null) PhoneAction.LeaveScene else PhoneAction.EnterScene(visible))
}

internal fun TitleSession.advanceScene(frame: SessionState) {
    val current = state.value
    if (current.status != SessionStatus.PLAYING || current.playback != frame.playback) return
    val screen = current.director
    if (screen.locked || screen.focus != OpContext.InScene || screen.scene == null) return
    if (screen.scene === frame.director.scene && screen.revealed == frame.director.revealed) intent(Intent.Hurry)
}

private fun MutableList<String>.appendSceneText(row: Item) {
    when (row) {
        is Item.Narration -> addAll(row.beats)
        is Item.Pill -> row.event.sceneText()?.let { add(it) }
        else -> Unit
    }
}

private fun SysEvent.sceneText(): String? {
    val label = fields["label"]?.takeIf { it.isNotBlank() }
    if (kind == "call.ended" && label != null) {
        return listOfNotNull("$label ended", fields["who"], fields["dur"], fields["note"])
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }
    return label ?: listOf(fields["text"], fields["body"], fields["desc"]).firstOrNull { !it.isNullOrBlank() }
}

/** For a visit without a header the director records the sequence of the first scene item itself. */
private fun SceneStarts.opening(
    items: ItemsPrefix,
    revealed: Int,
): Int? {
    val sequence = headerSeq ?: return null
    val index = items.binarySearchBy(sequence) { it.seq }
    val first = items.getOrNull(index)
    if (first == null) {
        // The director may have displayed part of the opening line while the full item is still hidden.
        return items.size.takeIf { place.value == "scene" && sequence == revealed.inc() && partialBeats.isNotEmpty() }
    }
    if (items.indexOfLast { it is Item.SceneHeader } > index) return null
    if (first is Item.SceneHeader) return index.takeIf { first.place == place }
    // A gap means playback left this visit for a different timeline.
    return index.takeIf { place.value == "scene" && items.unbrokenFrom(index) }
}
