package studio.script.compiler.lower

import studio.kernel.ContactId
import studio.script.compiler.sem.DelayHints
import studio.script.compiler.sem.Segment
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent

public class Outcomes(
    private val hints: DelayHints = DelayHints(),
) {
    @Suppress("CyclomaticComplexMethod")
    public fun lower(
        segments: List<Segment>,
        player: ContactId,
        say: String?,
    ): List<Op> =
        buildList {
            if (say != null) add(Op.Say(player, Body.Text(say)))
            for (segment in segments) {
                val hint = (segment.lead ?: segment.text).takeIf { segment.kind in delayKinds }?.let(hints::read)
                if (hint != null) add(Op.Hold(hint.storyMinutes))
                when (segment.kind) {
                    "say", "say.me", "say.cont", "say.led" -> {
                        val speaker = if (segment.kind == "say.me") player else segment.speaker
                        if (speaker == null) {
                            val lead = segment.lead?.let { "$it: " }.orEmpty()
                            add(Op.Narrate(listOf("$lead\"${segment.text}\"")))
                            continue
                        }
                        add(
                            Op.Say(
                                speaker,
                                Body.Text(segment.text),
                                meta = SayMeta(delayedStoryMinutes = hint?.storyMinutes),
                            ),
                        )
                    }

                    "sys" -> {
                        segment.event?.let { add(Op.Sys(SysEvent(it.kind, it.fields))) }
                    }

                    else -> {
                        add(Op.Narrate(listOf(segment.text)))
                    }
                }
            }
        }

    private companion object {
        val delayKinds = setOf("say.led", "narration", "narration.foreign")
    }
}
