package studio.media

import studio.media.stream.StreamSound
import studio.media.stream.StreamSound.Bed
import studio.media.stream.StreamSound.Live

fun main() {
    val changes = mutableListOf<Pair<String?, Int>>()
    val gains = mutableListOf<Float>()
    val base = Bed(null, 0.8f)
    val writer = StreamSound(base, { id, fade -> changes.add(id to fade) }, { gains.add(it) })
    val live = Live("s", "a", floating = false)
    fun show(value: Live?, scene: String? = null, mix: Bed = base) = writer.update(mix, scene, value, 300)

    show(null)
    show(live.copy(bed = null))
    show(live, "a")
    check(changes.isEmpty() && gains.isEmpty())
    show(live)
    show(live)
    show(live.copy(floating = true))
    show(live.copy(floating = true, lightsDown = true))
    check(changes == listOf("s" to 300) && gains == listOf(0.4f, 0.2f, 0.1f))
    show(live.copy(muted = true))
    check(changes.last() == (null to 0) && gains.last() == 0.8f)

    val room = Bed("r", 0.6f)
    show(live, "b", room)
    show(live, "a", room)
    check(changes.takeLast(2) == listOf(null to 0, "r" to 300) && gains.last() == 0.6f)
    val before = changes.size
    show(live.copy(muted = true), "a", room)
    show(live.copy(cut = true), "a", room)
    show(null, "a", room)
    check(changes.size == before)
    for (end in listOf(null, live.copy(cut = true), live.copy(muted = true), live.copy(bed = null))) {
        show(live)
        show(end)
        check(changes.takeLast(2) == listOf("s" to 300, null to 0))
        check(gains.last() == base.gain)
    }
    show(live.copy(place = null))
    check(changes.last() == ("s" to 300))
    check(runCatching { Bed(null, Float.NaN) }.isFailure)
    println("P33.12 synthetic ambient sink, ${changes.size} bed commands and ${gains.size} gain changes")
}
