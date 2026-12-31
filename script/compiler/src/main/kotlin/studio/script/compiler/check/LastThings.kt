package studio.script.compiler.check

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.includesQuote
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.PartName
import studio.script.model.story.PlaceRows

/**
 * What a last scene speaks of, or lets him open, he should have found on every road that leads there. A word may still be
 * meant for something he missed, so that is a warning. A thing in a room that opens nothing is a fault.
 */
internal class LastThings(
    private val input: SeasonInput,
    after: Int,
) {
    private val evenings = input.episodes.filter { it.pack.header.episode <= after }
    private val packs = evenings.map { it.pack }
    private val sources = PaperSources(input.tree, evenings, input.source.fileDeclarations().getOrNull())
    private val words = RoadWords(evenings)
    private val pins = packs.flatMap { it.pins }.distinctBy { it.id }
    private val papers = evenings.flatMap { it.papers() }.groupBy({ (name, _) -> name }, { (_, place) -> place })
    private val rooms =
        evenings
            .flatMap {
                it.tables
                    .of(PlaceRows.TABLE)
                    ?.value
                    ?.place
                    .orEmpty()
            }.groupBy { it.pin }

    fun problems(scene: LastScene): List<Problem> = named(scene) + opened(scene)

    private fun named(scene: LastScene): List<Problem> =
        scene.texts.flatMap { (ref, texts) ->
            val spoken = pins.filter { it.title.isNamedIn(texts) }.map { it.title to ways(Target.Pin(it.id), scene) }
            val shown = papers.filterKeys { it.isNamedIn(texts) }.map { (name, places) -> name to places.toSet() }
            (spoken + shown).mapNotNull { (name, ways) ->
                val message = "The last scene of \"${scene.ending.name}\" speaks of \"$name\""
                missed(scene, ways, ref, message)?.copy(severity = Severity.WARNING)
            }
        }

    private fun opened(scene: LastScene): List<Problem> =
        scene.pins.flatMap { (pin, ref) ->
            val things = rooms[pin]?.last()?.names.orEmpty()
            things.mapNotNull { thing -> missed(scene, ways(thing, scene), ref, thing.touch(scene)) }
        }

    private fun PartName.touch(scene: LastScene) =
        "In the last scene of \"${scene.ending.name}\" a touch on \"$label\" opens ${opens?.written()}"

    private fun ways(
        thing: PartName,
        scene: LastScene,
    ): Set<Fact>? = thing.opens?.let { ways(it, scene) }

    /** Everything that puts it into his hands, or null when it is there from the start. */
    private fun ways(
        thing: Target,
        scene: LastScene,
    ): Set<Fact>? = sources.of(thing, scene.enters)?.map { it.fact }?.toSet()

    /** Names one road into the scene on which none of the [ways] was his, or why nobody can say so. */
    private fun missed(
        scene: LastScene,
        ways: Set<Fact>?,
        ref: SourceRef,
        message: String,
    ): Problem? {
        if (ways == null) return null
        return when (val roads = Roads.of(packs, ways + scene.enters, input.source.player)) {
            is Outcome.Ok -> {
                val without = roads.value.end.filter { scene.enters in it.facts && ways.none(it.facts::contains) }
                val road = without.minByOrNull { it.turns.size } ?: return null
                invalid(ref, "$message, and he may never have found it.${words.example(road)}")
            }

            is Outcome.Err -> {
                roads.unproven(ref, "Has he always found this before the last scene?").first()
            }
        }
    }
}

/** The papers that somebody sends in this evening, by the name on them. */
private fun LoweredEpisode.papers(): List<Pair<String, Fact>> =
    pack.ops.mapIndexedNotNull { pc, op -> op.paper()?.let { it to Fact.Passed(pack.header.episode, pc) } }

private fun Op.paper(): String? {
    val sent = (this as? Op.Sys)?.event?.takeIf { it.kind == EventKinds.MSG_MEDIA } ?: return null
    return sent.fields["desc"].takeIf { sent.fields["kind"] == "document" }
}

private fun String.isNamedIn(texts: List<String>): Boolean =
    isNotBlank() && texts.any { it.lowercase().includesQuote(lowercase()) }
