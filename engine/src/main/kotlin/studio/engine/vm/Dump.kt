package studio.engine.vm

import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Hash
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

/** Human-readable diagnostics. Callers can request redaction before sharing a transcript. */
public object Dump {
    public fun world(world: World): String =
        buildString {
            appendLine(
                "${world.episode.title.value}/${world.episode.season.value}/${world.episode.episode} ${world.status.name}",
            )
            appendLine("Cursor ${world.cursor.pc} frame ${world.cursor.frame ?: "none"}")
            appendLine("Flags ${world.flags.map { it.value }.sorted().joinToString(",")}")
            appendLine(
                "Meters ${world.meters.entries.sortedBy { it.key.value }.joinToString(
                    ",",
                ) { "${it.key.value}=${it.value}" }}",
            )
            appendLine(
                "Pins ${world.inventory.pins.entries.sortedBy { it.value.grantedSeq }.joinToString(
                    ",",
                ) { it.key.value }}",
            )
            appendLine(
                "Pending ${world.pending.interaction} page ${world.pending.page} optional ${world.pending.optional.sorted()}",
            )
            for ((thread, state) in world.threads.entries.sortedBy { it.key.value }) {
                appendLine("thread/${thread.value} ${state.items.size} items")
            }
            for ((context, items) in world.timelines.entries.sortedBy { contextKey(it.key) }) {
                appendLine("${contextKey(context)} ${items.size} items")
            }
        }

    public fun transcript(
        world: World,
        redact: Boolean = false,
    ): String {
        val threads = world.threads.flatMap { (id, state) -> state.items.map { OpContext.InThread(id) to it } }
        val timelines = world.timelines.flatMap { (key, items) -> items.map { key to it } }
        return (threads + timelines).sortedBy { (_, item) -> item.seq }.joinToString("\n") { (context, item) ->
            val view = row(item)
            val text = if (redact) redacted(view.text) else view.text.replace("\r", "\\r").replace("\n", "\\n")
            "${contextKey(context)} | ${view.sender} | ${view.kind} | $text"
        }
    }

    private fun redacted(value: String): String =
        "${value.codePointCount(value.indices.first, value.length)}:${Hash.sha256(value.encodeToByteArray()).short}"

    private fun row(item: Item): Row =
        when (item) {
            is Item.Bubble -> Row(item.from.value, "bubble", body(item.body))
            is Item.Pill -> Row("", "pill", event(item))
            is Item.Narration -> Row("", "narration", item.beats.joinToString(" · "))
            is Item.SceneHeader -> Row("", "scene", item.place.value)
            is Item.PinDrop -> Row("", "pin", item.pin.value)
            is Item.PlayerAction -> Row("", "action", item.label)
            is Item.CardEarned -> Row("", "card", item.text)
            is Item.Deleted -> Row(item.from.value, "deleted", "")
        }

    private fun event(item: Item.Pill): String =
        (
            listOf(item.event.kind) +
                item.event.fields.entries
                    .sortedBy {
                        it.key
                    }.map { "${it.key}=${it.value}" }
        ).joinToString(" ")

    private fun body(body: Body): String =
        when (body) {
            is Body.Text -> body.text
            is Body.Media -> body.caption.ifEmpty { body.kind }
            is Body.Forward -> body.what
            is Body.Doc -> body.name
        }

    private data class Row(
        val sender: String,
        val kind: String,
        val text: String,
    )
}
