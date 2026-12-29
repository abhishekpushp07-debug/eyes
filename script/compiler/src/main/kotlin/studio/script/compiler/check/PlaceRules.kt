package studio.script.compiler.check

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.compiler.bind.PlaceScope
import studio.script.compiler.bind.bindPlaces
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.scene.PlaceRef
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceRows
import studio.script.model.story.PlaceTable
import java.nio.file.Files

/**
 * The rooms of a season. What the writer named is joined with its drawing, once to complain and once for the pack. A room
 * stays open in every later episode, as its pin does; the names are those of the last episode that bound it.
 */
internal object PlaceRules : SeasonCheck, TableMaker {
    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { episode ->
            val bound = input.places(episode)
            val rooms =
                bound
                    ?.getOrNull()
                    ?.places
                    .orEmpty()
                    .map { it.place }
            bound?.problemsOrEmpty().orEmpty() + episode.mixedQuestions(rooms)
        }

    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        var rooms = emptyList<PlaceEntry>()
        for (episode in input.episodes) {
            val own = input.places(episode)?.getOrNull() ?: PlaceTable()
            val names = own.places.map { it.place.id }
            rooms = own.places + rooms.filter { it.place.id !in names }
            val table = PlaceTable(rooms, own.plans)
            if (table != PlaceTable()) into.put(episode.pack.header.episode, PlaceTable.TABLE, table)
        }
    }

    private fun SeasonInput.places(episode: LoweredEpisode): Outcome<PlaceTable>? {
        val written = episode.tables.of(PlaceRows.TABLE) ?: return null
        val number = episode.pack.header.episode
        val pins = episodes.filter { it.pack.header.episode <= number }.flatMap { it.pack.pins }
        val folder = source.titleDir.resolve("assets/place")
        val scope =
            PlaceScope(pins.mapTo(mutableSetOf()) { it.id }) { name ->
                folder.resolve(name).takeIf(Files::isRegularFile)?.let(Files::readAllBytes)
            }
        return bindPlaces(written.value, scope, written::at)
    }
}

/**
 * One question asks for one thing: a touch, a stand or a length. With two forms in one question the phone would show
 * the first, and the player could never give the other.
 */
internal fun LoweredEpisode.mixedQuestions(places: List<PlaceRef>): List<Problem> {
    val rooms = places.associateBy { it.id }
    return pack.interactions.withIndex().mapNotNull { (index, asked) ->
        val targets = asked.options.flatMap { it.targets }
        if (targets.none { target -> target.spots().any { it.asset in rooms } }) return@mapNotNull null
        val forms = targets.map { target -> places.firstNotNullOfOrNull { it.form(target) } }.toSet()
        val message =
            when {
                null in forms -> "Name a thing or a stand of a bound place, or two different points of its tape"
                forms.size > ONE_FORM -> "Ask for one of these: ${forms.joinToString()}"
                else -> return@mapNotNull null
            }
        invalid(sources.refs[pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index }], message)
    }
}

private const val ONE_FORM = 1
private const val PAIR = 2

private fun Target.spots(): List<Target.Hotspot> = (parts() + this).filterIsInstance<Target.Hotspot>()

private fun PlaceRef.form(target: Target): String? {
    val names = target.spots().filter { it.asset == id }.map { it.region }
    return when {
        target is SetOf -> {
            val whole = names.size == PAIR && target.items.size == PAIR && target.enough == PAIR
            "a length".takeIf { whole && names.all { name -> things.tape.any { it.id == name } } }
        }

        target !is Target.Hotspot -> {
            null
        }

        things.spots.any { it.id in names } -> {
            "a touch"
        }

        stands.any { it.id in names } -> {
            "a stand"
        }

        else -> {
            null
        }
    }
}
