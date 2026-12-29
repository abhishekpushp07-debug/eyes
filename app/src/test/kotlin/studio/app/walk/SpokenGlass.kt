package studio.app.walk

/**
 * The glass of somebody who does not see it. Everything is done by its name, as a screen reader does it: no place, no
 * finger, no stroke. What can only be dragged cannot be done at all, and that is the finding.
 */
internal class SpokenGlass(
    private val glass: RobolectricGlass,
    private val unlock: String,
) : Glass by glass {
    override fun press(it: Seen) {
        if (Can.PRESS !in it.can) throw Lost("Cannot press ${it.words.firstOrNull()}")
        glass.click(it)
    }

    override fun hold(it: Seen) {
        if (Can.HOLD !in it.can) throw Lost("Cannot hold ${it.words.firstOrNull()}")
        glass.longClick(it)
    }

    override fun drag(
        from: Seen,
        to: Seen,
    ) = throw Lost("Only a finger can drag ${from.words.firstOrNull()}")

    override fun swipeUp() {
        val way = shown.lastOrNull { unlock in it.actions } ?: throw Lost("Nobody says how this phone is unlocked")
        glass.act(way, unlock)
    }
}
