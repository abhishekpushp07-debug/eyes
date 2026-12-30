package studio.engine.director

import studio.engine.edit.changesAnother
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.PlaceId
import studio.script.model.AttentionMode
import studio.script.model.ContactKind
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.StoryEvents

internal data class Attention(
    val waitForFocus: Boolean,
    val notify: Boolean,
    val scene: SceneStarts?,
)

/** Alerts of the phone itself. They can be dismissed without navigating, and never count as life in the chat. */
private val passiveKinds = setOf("reminder", "app.notice", "banners")

internal val Item.passive: Boolean get() = this is Item.Pill && event.kind in passiveKinds

/** A story fact or a kind without words. It takes its number in the timeline and nothing else. */
internal val Item.silent: Boolean get() = this is Item.Pill && StoryEvents.isSilent(event)

/** No gap, focus, scene, cue or change of ambience. The next row is timed against the last one the player saw. */
internal fun Playback.passSilently(item: Item) {
    check(item.seq == current.revealed.inc())
    current = current.copy(mode = DirectorMode.REVEALING, revealed = item.seq)
}

/** Check the head of the reveal queue. Focus changes never select a different item. */
internal fun TitlePack.attention(
    context: Ctx,
    item: Item,
    focus: Ctx?,
    activeScene: SceneStarts? = null,
    examined: Boolean = false,
): Attention {
    if (item.silent) return Attention(waitForFocus = false, notify = false, scene = null)
    val scene =
        when {
            item is Item.SceneHeader -> SceneStarts(item.place, item.seq)
            context == OpContext.InScene && activeScene == null -> SceneStarts(PlaceId("scene"), item.seq)
            else -> null
        }
    val notify = context != OpContext.InScene && focus != context && alertsFor(item)
    return Attention(notify && !examined && manifest.attention == AttentionMode.FOLLOW, notify, scene)
}

private fun TitlePack.alertsFor(item: Item): Boolean =
    when (item) {
        is Item.Bubble -> cast.contacts.none { it.id == item.from && it.kind == ContactKind.ME }

        // Whoever changes or takes down a message makes no noise.
        else -> !item.passive && !item.changesAnother
    }
