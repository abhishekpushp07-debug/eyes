package studio.surfaces.place

/** How a phone shows a place, from the best to the plainest. All of them take the same answers. */
internal enum class PlaceTier { FULL, ROUND, STILL }

/** What there is for one place on this phone. The stills are always there: the compiler sees to it. */
internal data class PlaceMeans(
    val model: Boolean,
    val rounds: Boolean,
) {
    /** The best tier that is not above [top]. */
    fun tier(top: PlaceTier = PlaceTier.FULL): PlaceTier =
        when {
            model && top == PlaceTier.FULL -> PlaceTier.FULL
            rounds && top != PlaceTier.STILL -> PlaceTier.ROUND
            else -> PlaceTier.STILL
        }
}
