package studio.engine.director

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.PlaceId
import studio.script.model.AttentionMode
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
    // Reminders and external notices are dismissed in place. Like banner batches, they must never force navigation.
    val passive =
        item is Item.Pill &&
            (item.event.kind == "banners" || item.event.kind == "reminder" || item.event.kind == "app.notice")
    val elsewhere = !passive && context != OpContext.InScene && focus != context
    return Attention(elsewhere && manifest.attention == AttentionMode.FOLLOW, elsewhere, scene)
}
