package studio.app

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures

/** What he wants wherever the small title asks him. The phone and the engine alone go by the same list. */
internal data class P64Road(
    val porch: String,
    val number: String,
    val ring: String,
    val wrongFirst: Boolean = false,
) {
    fun pick(prompt: String): String =
        when {
            prompt.startsWith("Answer") -> porch
            prompt == "Reply" -> number
            else -> ring
        }

    /** The proof that he shows next. She answers a wrong one, and he may try again. */
    fun shows(
        prompt: String,
        shown: Collection<PinId>,
    ): PinId {
        val right = if (prompt == "Tell Wim what you have.") OWN_KEY else WIMS_KEY
        val wrong = if (right == OWN_KEY) WIMS_KEY else OWN_KEY
        return if (wrongFirst && wrong !in shown) wrong else right
    }

    companion object {
        val WIMS_KEY = PinId("P01")
        val OWN_KEY = PinId("P02")
        const val NEVER = "He never picks up."
        const val LATE = "It's one in the morning."
        const val LIN = "It's Lin from number nine."
        const val PLEASE = "Please. I'm locked out."
        const val PICK_UP = "Pick up."
        const val NOT_NOW = "Not now."
        const val I_HAVE_IT = "I have it. Thank you."
        const val LET_IT_RING = "Let it ring."
    }
}

/** The small title without a phone around it. */
internal object P64Twin {
    private const val FOLDER = "build/titles/p64"
    private const val MOST_INPUTS = 60
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$FOLDER/title.pack")).getOrNull())
    val pack: EpisodePack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$FOLDER/s1/e01.pack")).getOrNull())

    fun walk(road: P64Road): SliceTwin {
        val twin = SliceTwin(title, pack)
        repeat(MOST_INPUTS) {
            if (twin.done) return twin
            twin.apply(next(road, twin))
        }
        error("No end for $road")
    }

    private fun next(
        road: P64Road,
        twin: SliceTwin,
    ): Input {
        val world = twin.step.world
        world.pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val index = (twin.step.block as? Block.NeedsChoice)?.interaction ?: return Input.Send
        return answer(road, world, index)
    }

    private fun answer(
        road: P64Road,
        world: World,
        index: Int,
    ): Input {
        val asked = pack.interactions[index]
        if (asked.present == Presentation.PROOF) {
            return Input.Present(index, road.shows(asked.prompt, world.pending.attempt(index).pins))
        }
        return Input.Choose(index, asked.options.indexOfFirst { it.label == road.pick(asked.prompt) })
    }
}
