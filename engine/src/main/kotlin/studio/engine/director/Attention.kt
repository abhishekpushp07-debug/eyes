package studio.engine.director

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.PlaceId
import studio.script.model.AttentionMode
import studio.script.model.ContactKind
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

internal data class Attention(
    val waitForFocus: Boolean,
    val notify: Boolean,
    val scene: SceneStarts?,
)

/** Check the head of the reveal queue. Focus changes never select a different item. */
internal fun TitlePack.attention(
    context: Ctx,
    item: Item,
    focus: Ctx?,
    activeScene: SceneStarts? = null,
): Attention {
    val scene =
        when {
            item is Item.SceneHeader -> SceneStarts(item.place, item.seq)
            context == OpContext.InScene && activeScene == null -> SceneStarts(PlaceId("scene"), item.seq)
            else -> null
        }
    val notify = context != OpContext.InScene && focus != context && alertsFor(item)
    return Attention(notify && manifest.attention == AttentionMode.FOLLOW, notify, scene)
}

private fun TitlePack.alertsFor(item: Item): Boolean =
    when (item) {
        is Item.Bubble -> cast.contacts.none { it.id == item.from && it.kind == ContactKind.ME }

        // Reminders, external alerts and banner batches can be dismissed without navigating.
        is Item.Pill -> item.event.kind != "banners" && item.event.kind != "reminder" && item.event.kind != "app.notice"

        else -> true
    }
