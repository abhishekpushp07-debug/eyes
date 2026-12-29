package studio.engine.vm

import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.SayMeta

private fun tag(
    kind: String,
    lockKeeps: Boolean,
): String = if (lockKeeps) "$kind.keep" else kind

private fun SayMeta.tag(): String =
    tag(if (dated) "dated" else "bubble", lockKeeps) + setAt?.let { ".set.${it.epochMinute}" }.orEmpty()

private fun Item.Narration.tag(): String = forwardedCount?.let { "narration.forward.$it" } ?: "narration"

private fun Item.PlayerAction.tag(): String = glyph?.let { "action.$it" } ?: "action"

internal fun WorldEncoding.item(item: Item) {
    fields(item.seq.toString(), item.at?.epochMinute?.toString())
    when (item) {
        is Item.Bubble -> {
            fields(
                item.meta.tag(),
                item.from.value,
                item.meta.forwarded.toString(),
                item.meta.delayedStoryMinutes?.toString(),
            )
            body(item.body)
        }

        is Item.Pill -> {
            fields("pill", item.event.kind)
            list(
                item.event.fields.entries
                    .sortedBy { it.key },
            ) { fields(it.key, it.value) }
        }

        is Item.Narration -> {
            value(item.tag())
            list(item.beats, ::value)
        }

        is Item.SceneHeader -> {
            fields("scene", item.place.value)
        }

        is Item.PinDrop -> {
            fields("pin", item.pin.value)
        }

        is Item.PlayerAction -> {
            fields(item.tag(), item.label)
        }

        is Item.CardEarned -> {
            fields("card", item.series.value, item.n.toString(), item.text)
        }

        is Item.Deleted -> {
            fields(tag("deleted", item.lockKeeps), item.from.value)
        }
    }
}

private fun WorldEncoding.body(body: Body) {
    when (body) {
        is Body.Text -> {
            fields("text", body.text)
        }

        is Body.Media -> {
            fields(
                "media",
                body.kind,
                body.count.toString(),
                body.seconds?.toString(),
                body.caption,
                body.transcript,
            )
            list(body.assets) { value(it.value) }
        }

        is Body.Forward -> {
            fields("forward", body.what)
        }

        is Body.Doc -> {
            fields("document", body.name, body.asset?.value)
        }
    }
}
