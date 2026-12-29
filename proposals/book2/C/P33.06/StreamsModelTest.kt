package studio.script.model

import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*
import studio.script.model.ir.StreamEffect

fun main() {
    val cues = listOf(
        StreamCue(0, Open), StreamCue(0, Count),
        StreamCue(1, Caption), StreamCue(1, Reaction),
        StreamCue(2, Effect, StreamEffect.LightsDown), StreamCue(3, End)
    )
    fun model(items: List<StreamCue>) = StreamDef("s", AppId("a"), items)
    val input = cues.toMutableList()
    val stream = model(input)
    input.clear()
    check(STREAM_APP_KIND == "stream" && stream == model(cues) && stream.verify(4) == null)
    check(stream.revealedCues(setOf(1, 2, 3)).isEmpty())
    check(stream.revealedCues(setOf(0, 1)) == cues.take(4))
    check(stream.revealedCues(setOf(3, 1, 2, 0)) == cues)
    val branch = model(cues + StreamCue(4, Caption))
    check(branch.verify(5) == null)
    check(branch.revealedCues(setOf(0, 1, 2, 3, 4)) == cues)
    check(branch.revealedCues(setOf(0, 4)) == cues.take(2) + StreamCue(4, Caption))
    check(StreamDef("  ", AppId("a"), cues).verify(4) == "VERIFY_STREAM_ID")
    for (invalid in listOf("", "A", "a--b", "a".repeat(49))) {
        check(StreamDef("s", AppId(invalid), cues).verify(4) == "VERIFY_STREAM_APP")
    }
    val kernelId: studio.kernel.AppId = stream.app
    check(kernelId == studio.kernel.AppId.of("a").getOrNull())
    check(model(cues.take(2) + cues[1]).verify(4) == "VERIFY_STREAM_DUPLICATE")
    check(model(cues + StreamCue(4, End)).verify(5) == "VERIFY_STREAM_END")
    check(model(cues + StreamCue(3, Caption)).verify(4) == "VERIFY_STREAM_ORDER")
    check(model(cues + StreamCue(1, Caption)).verify(4) == "VERIFY_STREAM_ORDER")
    check(model(cues.dropLast(1)).verify(4) == null)
    check(model(cues.drop(1)).verify(4) == "VERIFY_STREAM_OPEN")
    check(model(cues + cues.first()).verify(4) == "VERIFY_STREAM_OPEN")
    for (effect in StreamEffect.entries) {
        check(model(cues.take(4) + StreamCue(2, Effect, effect)).verify(4) == null)
        check(model(cues + StreamCue(3, Caption, effect)).verify(4) == "VERIFY_STREAM_EFFECT")
    }
    check(model(cues + StreamCue(3, Effect)).verify(4) == "VERIFY_STREAM_EFFECT")
    for (position in cues.indices) {
        for (outside in listOf(Int.MIN_VALUE, -1, 4, Int.MAX_VALUE)) {
            val bad = cues.toMutableList()
            bad[position] = bad[position].copy(item = outside)
            check(model(bad).verify(4) == "VERIFY_STREAM_ITEM")
        }
    }
    println("P33.06 kernel AppId, 4 invalid apps, 6 cue kinds, 24 invalid references, 3 effects, 2 end paths")
}
