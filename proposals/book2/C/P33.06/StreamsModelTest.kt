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
    println("P33.06 six cue kinds, 24 invalid references, 3 effects, opening visibility and same-item order")
}
