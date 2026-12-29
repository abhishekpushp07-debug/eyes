package studio.surfaces.bench

import studio.script.model.story.LayerKind

/** What the player's hands have set on one recording. Only his hands change it: a wrong answer leaves all of it alone. */
internal data class Hands(
    val voice: Float = FULL,
    val room: Float = FULL,
    val behind: Float = FULL,
) {
    fun level(kind: LayerKind): Float =
        when (kind) {
            LayerKind.VOICE -> voice
            LayerKind.ROOM -> room
            LayerKind.BEHIND -> behind
        }

    /** How much of its own light a layer has. */
    fun ink(kind: LayerKind): Float = level(kind) / FULL

    /**
     * How thick the voice lies over what is behind it. It lifts faster than the voice's own picture fades, as the ear is free
     * long before the voice is gone: at half the voice a fifth is left.
     */
    fun fog(): Float = COVER * ink(LayerKind.VOICE) * ink(LayerKind.VOICE)

    companion object {
        const val FULL: Float = 100f
        const val NONE: Float = 0f
        private const val COVER = 0.84f
    }
}
