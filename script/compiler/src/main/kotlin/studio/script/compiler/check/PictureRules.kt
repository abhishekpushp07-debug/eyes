package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.PinBinding
import studio.script.model.ContactKind
import studio.script.model.ir.pictureSource

/** Nobody can keep a picture of a clip that he has not had before him. So the clip comes before its pin on every road. */
internal object PictureRules : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val player =
            input.source.cast.contacts
                .find { it.kind == ContactKind.ME } ?: return emptyList()
        val things by lazy { FeedThings(input, SeasonLines(input)) }
        return input.tree.episodes.flatMap { tree ->
            val episode = input.episodes.first { it.pack.header.episode == tree.number }
            tree.bindings.overrides.pins.values.flatMap { pin ->
                val clip = pin.source?.let(::pictureSource)?.clip ?: return@flatMap emptyList()
                val grant = episode.place(pin.pin.ref) ?: return@flatMap emptyList()
                val shown = things.showing(clip)
                if (shown.isEmpty()) {
                    val near = things.clips.map { it.value }.near(clip.value)
                    listOf(pin.unreachable("nothing in the story shows the clip '$clip'$near"))
                } else {
                    input.late(pin, grant, shown, player.id)
                }
            }
        }
    }

    private fun SeasonInput.late(
        pin: PinBinding,
        grant: Fact.Passed,
        shown: List<FeedThing>,
        player: ContactId,
    ): List<Problem> =
        onRoads(shown.flatMap { it.facts } + grant, player, pin.block.ref) { roads ->
            val all = roads.at(grant)
            val stuck = all.filter { road -> shown.all { it.lacking(road) != null } }
            val road = stuck.minByOrNull { it.turns.size } ?: return@onRoads null
            val some = stuck.size < all.size
            val where = if (some) "on some roads " else ""
            val example = if (some) RoadWords(episodes).example(road) else ""
            val thing = shown.first()
            pin.unreachable("$where${thing.name} ${thing.lacking(road)}. Put the pin below it on every road.$example")
        }

    private fun PinBinding.unreachable(why: String) =
        Problem(
            ProblemCode.BIND_PIN_SOURCE_UNREACHABLE,
            Severity.ERROR,
            "${pin.id} is a picture of a clip, but $why",
            block.ref,
        )
}
