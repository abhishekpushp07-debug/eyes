package studio.ui.phone.scene

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorState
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
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState

/** Never join two visits to the same place or use a future story time for the current scene. */
internal fun DirectorState.sceneUi(
    view: RevealedWorld,
    heading: (PlaceId) -> String,
): SceneUi? {
    val current = scene ?: return null
    if (locked || revealed != view.revealed) return null
    val items = view.items(OpContext.InScene)
    val start = items.indexOfLast { it is Item.SceneHeader }
    val header = items.getOrNull(start) as? Item.SceneHeader ?: return null
    if (!current.matches(header)) return null
    val beats = mutableListOf<String>()
    val pins = linkedSetOf<PinId>()
    for (index in start.inc() until items.size) {
        when (val row = items[index]) {
            is Item.Narration -> beats.addAll(row.beats)
            is Item.PinDrop -> pins.add(row.pin)
            else -> Unit
        }
    }
    beats.addAll(current.partialBeats)
    return SceneUi(
        header.place,
        heading(header.place),
        view.storyClock?.clock,
        beats.toPersistentList(),
        pins.toPersistentList(),
    )
}

/** The director owns scene presence. The shell keeps its route stack and any active overlay. */
internal fun <R> PhoneUiState<R>.withDirector(frame: SessionState): PhoneUiState<R> {
    val screen = frame.director
    val lock = screen.locked || frame.status != SessionStatus.PLAYING
    val visible = screen.scene?.place.takeUnless { lock }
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

private fun SceneStarts.matches(header: Item.SceneHeader): Boolean = header.seq == headerSeq && header.place == place
