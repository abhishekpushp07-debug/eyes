package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.OpContext

/** Keep the VM cursor and full narration hidden until its last beat is actually displayed. */
internal fun Playback.enqueueSceneBeats(
    context: Ctx,
    item: Item,
) {
    if (context != OpContext.InScene || item !is Item.Narration) return
    for (index in FIRST_BEAT until item.beats.lastIndex) {
        queue.add {
            val scene = current.scene
            if (scene != null && scene.partialBeats.size == index) {
                current = current.copy(scene = scene.copy(partialBeats = scene.partialBeats.adding(item.beats[index])))
                skipping = false
                waitMs = pacing.scale(profile.bubbleGapMs, current.pace)
            }
        }
    }
}

/** Publishing the complete item and retiring the partial prefix are one state change. */
internal fun SceneStarts.completeBeats(): SceneStarts =
    if (partialBeats.isEmpty()) this else copy(partialBeats = persistentListOf())

private const val FIRST_BEAT = 0

/** Keep the last beat visible for a real interval before another location takes over. */
internal fun Playback.enqueueSceneExit(
    context: Ctx,
    item: Item,
) {
    if (context == OpContext.InScene && item !is Item.SceneHeader) return
    queue.add {
        if (current.scene != null && previous is Item.Narration) {
            current = current.copy(mode = DirectorMode.REVEALING)
            waitMs = pacing.scale(profile.bubbleGapMs, current.pace)
        }
    }
}
