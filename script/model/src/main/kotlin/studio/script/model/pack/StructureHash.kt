package studio.script.model.pack

import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.Op
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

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
            }
        return PackEnvelope.hash(shape.encodeToByteArray())
    }

    private fun StringBuilder.targetPins(targets: Collection<Target>) {
        for (target in targets) {
            when (target) {
                is Target.Pin -> append("target ").appendLine(target.id.value)
                is Target.Sequence -> targetPins(target.items)
                is SetOf -> targetPins(target.items)
                is Grounds -> targetPins(target.legs)
                else -> continue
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
            is Op.Say -> "say"
            is Op.Sys -> "sys"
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
