package studio.script.model.scene

import studio.script.model.ir.PictureMetadata

private const val NOTHING = 0

/** A place is complete only when the plainest phone can answer everything in it. */
internal class PlaceFaults(
    private val place: PlaceRef,
) {
    private val spots = place.things.spots
    private val tape = place.things.tape
    private val names = (spots.map(PlaceSpot::id) + tape.map(TapePoint::id) + place.stands.map(StandingPoint::id))

    fun all(): List<String> =
        place.floors.flatMap(FloorPlan::faults) + place.floors.map(FloorPlan::id).repeatedNames() +
            names.repeatedNames() + mute() + points() + stands() + pictures() + unseen()

    private fun mute(): List<String> =
        (
            mapOf(place.id.value to place.label) + spots.associate { it.id to it.label } +
                tape.associate { it.id to it.label } + place.stands.associate { it.id to it.label }
        ).withoutLabel()

    /** An answer names a picture or the place. With one name for two of them nobody knows which was meant. */
    private fun pictures(): List<String> =
        (
            place.stands
                .mapNotNull { it.pictures }
                .flatMap { listOfNotNull(it.still, it.round) }
                .map { it.asset.value } + place.id.value
        ).repeatedNames()

    private fun points(): List<String> {
        val floors = place.floors.associateBy(FloorPlan::id)
        val points =
            spots.map { it.id to it.at } + tape.map { it.id to it.at } + place.stands.map { it.id to it.eye }
        return points
            .filter { (_, point) ->
                val frame = floors[point.floor]?.frame
                frame == null || point.at.x !in NOTHING..frame.width || point.at.y !in NOTHING..frame.depth ||
                    point.up !in NOTHING..frame.height
            }.map { (id, _) -> "$id: the point lies outside every floor" } +
            spots.filter { it.reach <= NOTHING }.map { "${it.id}: a thing needs a reach" }
    }

    private fun stands(): List<String> =
        if (place.stands.isEmpty()) {
            listOf("${place.id}: a place needs somewhere to stand")
        } else {
            place.stands.flatMap { stand ->
                val pictures = stand.pictures
                val shown = listOfNotNull(pictures?.still, pictures?.round)
                listOfNotNull(
                    "${stand.id}: a stand needs a still".takeIf { pictures == null },
                    "${stand.id}: it looks between 0 and 359".takeIf { stand.facing !in NOTHING until FULL_TURN },
                ) + shown.filter { !it.sound() }.map { "${it.asset}: a part of the picture is broken or unknown" }
            }
        }

    private fun StandPicture.sound(): Boolean = PictureMetadata(null, regions).valid() && regions.all { it.id in names }

    /** Without 3D only the plain stills are left. A name in none of them could never be touched. */
    private fun unseen(): List<String> {
        val seen =
            place.stands
                .flatMap {
                    it.pictures
                        ?.still
                        ?.regions
                        .orEmpty()
                }.map { it.id }
        return (spots.map(PlaceSpot::id) + tape.map(TapePoint::id))
            .filter { it !in seen }
            .map { "$it: no still shows it" }
    }
}
