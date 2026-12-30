package studio.app.walk

import studio.app.SlicePlayer
import studio.sim.walk.WalkPlan
import kotlin.random.Random

/**
 * A player who looks around before he answers: another app, the first or the tenth thing in it, how it goes on below, and
 * home again. He answers nothing and keeps nothing on the way. The walk then finds its question from there.
 */
internal class Curious(
    private val player: SlicePlayer,
    private val glass: Glass,
    seed: Long,
) : AtStop {
    private val random = Random(seed)

    /** What he has opened so far. */
    val seen: MutableSet<String> = mutableSetOf()

    override fun stop(
        plan: WalkPlan,
        answer: Int,
    ) {
        val answers = player.state.committedInputs
        repeat(LOOKS) { look(plan) }
        if (player.state.committedInputs != answers) throw Lost("Looking around has answered something")
    }

    private fun look(plan: WalkPlan) {
        val home = glass.button(HOME) ?: return
        glass.press(home)
        glass.pause(MOMENT)
        val names =
            plan.title.manifest.apps
                .map { it.label }
        val app = glass.things().filter { thing -> thing.words.any { it in names } }.randomOrNull(random) ?: return
        seen += app.words.first { it in names }
        glass.press(app)
        glass.pause(MOMENT)
        val answers =
            player.state.interaction
                ?.options
                .orEmpty()
                .map { it.label }
        val inside = glass.shown.filter { Can.SCROLL in it.can }.map { it.bounds }
        val rows =
            glass.things().filter { thing ->
                inside.any { it.contains(thing.bounds.center) } && thing.words.isNotEmpty() &&
                    thing.words.none { it in answers }
            }
        rows.randomOrNull(random)?.let(glass::press)
        glass.pause(MOMENT)
        glass.shown.lastOrNull { Can.SCROLL in it.can }?.let { glass.scroll(it, FAR) }
        glass.pause(MOMENT)
        glass.press(glass.wayHome())
        glass.pause(MOMENT)
    }

    /** What he has opened lies over the button. The sheet of a question can have risen under his finger, and its tool with it. */
    private fun Glass.wayHome(): Seen {
        repeat(SHEETS) {
            button(HOME)?.let { return it }
            back()
            pause(MOMENT)
        }
        return button(HOME) ?: throw Lost("He has opened something, and nothing leads home from there")
    }

    private fun Glass.things() = shown.filter { Can.PRESS in it.can }

    private companion object {
        const val HOME = "Home"
        const val LOOKS = 2
        const val SHEETS = 2
        const val MOMENT = 416L
        const val FAR = 600f
    }
}
