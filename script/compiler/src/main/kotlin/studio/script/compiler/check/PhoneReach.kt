package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Op
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/** Every right answer can be given on the phone in the hand, or with something that was kept. */
internal class PhoneReach(
    input: SeasonInput,
) {
    private val pictures = Pictures(input)
    private val episodes = input.episodes

    fun check(
        scene: PhoneScene,
        lowered: LoweredEpisode,
    ): List<Problem> =
        scene.rows(lowered) { turn, ref, op ->
            if (op !is Op.Ask) return@rows emptyList()
            val question = lowered.pack.interactions[op.interaction]
            val at = Spot(episodes.indexOf(lowered), lowered.pack.ops.indexOf(op))
            val here =
                Here(
                    scene.phones.conversations(turn.device.id),
                ) { if (question.brings(it) || question.tool == BENCH) null else pictures.away(at, it) }
            val lines = (scene.items.find { it.ref == ref } as? Item.Choice)?.options.orEmpty().map { it.ref }
            question.options
                .zip(lines)
                .filter { (option, _) ->
                    option.result == ChoiceResult.RIGHT && option.targets.none(here::has)
                }.map { (option, line) ->
                    option.targets.firstNotNullOfOrNull(here::picture)?.let { away(it, line) }
                        ?: away(turn.device.id.value, line)
                }
        }

    private fun away(
        picture: Pictures.Shown.Away,
        ref: SourceRef,
    ) = fault(
        ProblemCode.STORY_PHONE_NOT_HELD,
        "The picture that this answer points at lies on '${picture.there.joinToString(
            "' and '",
        )}', and the question is " +
            "asked on '${picture.here}', the phone in the hand. Give its [[photo]] to '${picture.here}' as well, " +
            "or ask on the phone where it lies.",
        ref,
    )

    private fun away(
        phone: String,
        ref: SourceRef,
    ) = fault(
        ProblemCode.STORY_PHONE_NOT_HELD,
        "What this answer points at does not lie on '$phone', the phone in the hand. " +
            "Ask it on the phone where it lies, or let the message come to both in this chapter with '# SAME'.",
        ref,
    )

    /** What a player can point at with these conversations. All else is something he keeps or finds in a file. */
    private class Here(
        private val chats: Set<ThreadId>,
        private val pictureAway: (Target) -> Pictures.Shown.Away?,
    ) {
        /** The first picture in [target] that lies on another phone. */
        fun picture(target: Target): Pictures.Shown.Away? =
            pictureAway(target) ?: target.parts().firstNotNullOfOrNull(::picture)

        fun has(target: Target): Boolean =
            when (target) {
                is Target.Message -> target.thread in chats
                is Target.Thread -> target.id in chats
                is InfoTarget -> target.thread in chats
                is SetOf -> target.items.count(::has) >= target.enough
                else -> pictureAway(target) == null && target.parts().all(::has)
            }
    }
}

/** The bench opens with its question and holds every recording that came to any of his phones. */
private const val BENCH = "bench"
