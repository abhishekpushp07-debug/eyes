package studio.script.model.pack

import kotlinx.serialization.json.JsonObject
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.ir.filled
import studio.script.model.ir.parts
import studio.script.model.story.StoryEvents

/** A journal addresses instructions and options by position. Never include a caption, label or line. */
public object StructureHash {
    public fun of(pack: EpisodePack): String {
        val shape =
            buildString {
                instructions(pack.ops)
                for (pin in pack.pins) append("pin ").appendLine(pin.id.value)
                for (interaction in pack.interactions) {
                    append("options ").appendLine(interaction.options.size)
                    for (option in interaction.options) {
                        append("result ").appendLine(option.result.name)
                        for (flag in option.flags) append("flag ").appendLine(flag.value)
                        for (pin in option.pins) append("proof ").appendLine(pin.value)
                        targetPins(option.targets)
                        instructions(option.outcome)
                    }
                }
                // A table is story, not picture. Older packs have none, so their hash stays as it was.
                for ((name, table) in pack.tables.filled().toSortedMap()) {
                    val content = CanonicalJson.encode(JsonObject.serializer(), table)
                    append("table ").append(name).append(' ').appendLine(PackEnvelope.hash(content))
                }
            }
        return PackEnvelope.hash(shape.encodeToByteArray())
    }

    private fun StringBuilder.targetPins(targets: List<Target>) {
        for (target in targets) {
            when (target) {
                is Target.Pin -> append("target ").appendLine(target.id.value)

                // An argument never counted here. Counting it now would restart saved episodes.
                is Target.Against -> continue

                else -> targetPins(target.parts())
            }
        }
    }

    private fun StringBuilder.instructions(ops: List<Op>) {
        append("ops ").appendLine(ops.size)
        for (op in ops) appendLine(kind(op))
    }

    // Exhaustiveness forces a deliberate compatibility decision with each new instruction.
    @Suppress("CyclomaticComplexMethod")
    private fun kind(op: Op): String =
        when (op) {
            is Op.Enter -> "enter"

            // Nobody taps for such a line. An old journal would hand its tap to the next one.
            is Op.Say -> if (op.meta.sendsItself) "say itself" else "say"

            // A pill without words has no row, and every row behind it has another number then.
            is Op.Sys -> if (StoryEvents.isSilent(op.event)) "sys silent" else "sys"

            is Op.Narrate -> "narrate"

            is Op.Scene -> "scene"

            is Op.Grant -> "grant ${op.pin.value}"

            is Op.Ask -> "ask ${op.interaction}"

            is Op.Page -> "page ${op.page}"

            is Op.Lock -> "lock"

            is Op.Hold -> "hold"

            is Op.Jump -> "jump ${op.to}"

            is Op.JumpUnless -> "unless ${op.to} ${op.expr}"
        }
}
