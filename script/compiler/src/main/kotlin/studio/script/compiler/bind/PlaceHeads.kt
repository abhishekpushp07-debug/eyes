package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

private const val ONE = 1

/** Answers that are given in a room, by the names in its `[[place]]` of the same episode. */
internal object PlaceHeads {
    /** A thing that is touched, or a stand. */
    fun spot(call: TargetCall): Target? = call.inRoom(ONE)?.single()

    /** Two points of the tape. Whoever starts at the other one has measured the same. */
    fun length(call: TargetCall): Target? = call.inRoom(ONE + ONE)?.let(::SetOf)

    private fun TargetCall.inRoom(count: Int): Set<Target.Hotspot>? {
        val room = parts.first()
        val names = parts.drop(ONE).toSet()
        val known =
            scope.file
                .blocks("place")
                .filter { it["id"] == room }
                .flatMap { it.children("names") }
                .map { it["id"] }
        if (names.size != count || parts.size != count + ONE || !known.containsAll(names)) return null
        return names.mapTo(mutableSetOf()) { Target.Hotspot(AssetId(room), it) }
    }
}
