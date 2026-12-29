package studio.script.compiler.film

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.CheckedChoice
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.TargetBinding
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

internal const val FILM_TOOL = "film"

private const val FILM = "film"
internal const val WALL = "wall"
private const val TAKES = 2
private const val ONE = 1

/** What such a question opens: `film(yard)`, `film(yard, gate)` for two takes of one moment, or `wall(depot-wall)`. */
internal data class FilmArtifact(
    val kind: String,
    val ids: List<String>,
) {
    val code: ProblemCode get() = if (kind == WALL) ProblemCode.BIND_WALL_INVALID else ProblemCode.BIND_CLIP_INVALID

    override fun toString(): String = ids.joinToString(",", "$kind(", ")")

    companion object {
        private val form = Regex("""(film|wall)\(([^()]+)\)""")
        private val most = mapOf(FILM to TAKES, WALL to ONE)

        fun of(raw: String?): FilmArtifact? {
            val (kind, names) = form.matchEntire(raw.orEmpty().trim())?.destructured ?: return null
            val ids = names.split(',').map(String::trim)
            return FilmArtifact(kind, ids).takeIf { ids.toSet().size == ids.size && ids.size <= most.getValue(kind) }
        }
    }
}

/** What the question at operation [pc] opens, if it is one about a film or a wall. */
internal fun LoweredEpisode.opens(pc: Int): FilmArtifact? =
    FilmArtifact.of((pack.direction["choice.$pc"]?.get("artifact") as? JsonPrimitive)?.content)

/** The questions whose answers lie in a film or on a wall. What an option points at has to be in what the question opens. */
internal class FilmChoices(
    private val file: BindingFile,
) {
    fun resolve(
        choice: InteractionBinding,
        parser: TargetBinding,
    ): Outcome<CheckedChoice> {
        val block = choice.block
        val artifact = FilmArtifact.of(block["artifact"])?.takeIf(::known)
        if (artifact == null) {
            return Outcome.Err(listOf(invalid(block.ref, "artifact names a film, two films or a wall of this file")))
        }
        val parsed = parser.resolve(choice)
        val targets = parsed.getOrNull() ?: return Outcome.Err(parsed.problemsOrEmpty())
        val message =
            if (targets.values.flatten().all { artifact.shows(it) }) {
                targets.entries.firstOrNull { artifact.lost(it.value) }?.let { (option, _) ->
                    val (first, second) = artifact.ids
                    "\"${choice.item.options[option].label}\" tells a time of $second alone. " +
                        "He answers in the time of $first, so name it there too"
                }
            } else {
                "An option points outside $artifact"
            }
        if (message != null) {
            return Outcome.Err(listOf(invalid(block.ref, message, ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT)))
        }
        val fields = JsonObject(block.data + ("artifact" to JsonPrimitive("$artifact")))
        // An option without a place is still one line of the list that three misses open.
        val all =
            choice.item.options.indices.associateWith { index ->
                targets[index].orEmpty().ifEmpty { listOf(Target.Pick(index)) }
            }
        return Outcome.Ok(CheckedChoice(choice.copy(block = BindingBlock(fields, block.ref)), all))
    }

    private fun known(artifact: FilmArtifact) =
        artifact.ids.all { id -> file.blocks(artifact.kind).any { it["id"] == id } }

    /** Of two takes the first gives the time. A moment or a stretch of the second alone is in nobody's hand. */
    private fun FilmArtifact.lost(option: List<Target>): Boolean {
        val times = option.filter { it is Moment || it is Stretch }
        return kind == FILM && times.isNotEmpty() && times.none { it.clip() == ids.first() }
    }

    private fun FilmArtifact.shows(target: Target): Boolean =
        when (target) {
            is Target.Hotspot -> kind == WALL && target.asset.value in ids
            is Target.Sequence -> target.items.all { it is Target.Hotspot && shows(it) }
            is SpanTarget -> kind == WALL && target.lane in ids
            else -> target.clip() in films()
        }

    private fun Target.clip(): String? =
        when (this) {
            is Moment -> clip.value
            is Stretch -> clip.value
            is RegionAt -> clip.value
            else -> null
        }

    /** A question about a wall can want something in one of its films. */
    private fun FilmArtifact.films(): List<String> {
        if (kind == FILM) return ids
        val cameras = file.blocks(WALL).filter { it["id"] in ids }.flatMap { it.children("cameras") }
        return cameras.flatMap { it.children("films") }.mapNotNull { it["film"] }
    }
}
