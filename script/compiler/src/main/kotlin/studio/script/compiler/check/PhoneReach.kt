package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.PhoneCast
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Device

/** Every right answer can be given on the phone in the hand, or with something that was kept. */
internal object PhoneReach {
    fun check(
        scene: PhoneScene,
        lowered: LoweredEpisode,
    ): List<Problem> =
        scene.rows(lowered) { turn, ref, op ->
            if (op !is Op.Ask) return@rows emptyList()
            val here = Here(scene.phones, turn.device)
            val lines = (scene.items.find { it.ref == ref } as? Item.Choice)?.options.orEmpty().map { it.ref }
            val options = lowered.pack.interactions[op.interaction].options
            options
                .zip(lines)
                .filter { (option, _) ->
                    option.result == ChoiceResult.RIGHT && option.targets.none(here::has)
                }.map { (_, line) -> away(turn.device.id.value, line) }
        }

    private fun away(
        phone: String,
        ref: SourceRef,
    ) = fault(
        ProblemCode.STORY_PHONE_NOT_HELD,
        "What this answer points at does not lie on '$phone', the phone in the hand. " +
            "Ask it on the phone where it lies, or let the message come to both in this chapter with '# SAME'.",
        ref,
    )

    /** What a player can point at with the conversations and the folders of this phone. All else is something he keeps. */
    private class Here(
        private val phones: PhoneCast,
        private val device: Device,
    ) {
        private val chats = phones.conversations(device.id)

        fun has(target: Target): Boolean =
            when (target) {
                is Target.Message -> reads(target.thread)
                is Target.Thread -> target.id in chats
                is InfoTarget -> target.thread in chats
                is SetOf -> target.items.count(::has) >= target.enough
                is Target.File -> lies(target.id)
                is Target.Line -> lies(target.file)
                is LogRowTarget -> lies(target.file)
                is DetailTarget -> lies(target.asset)
                else -> target.parts().all(::has)
            }

        private fun reads(chat: ThreadId): Boolean = phones.reading(chat)?.contains(device.id) ?: (chat in chats)

        private fun lies(file: AssetId): Boolean = phones.holding(file)?.let { it.id == device.id } != false
    }
}
