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
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

internal const val FILM_TOOL = "film"

/** What a question about films opens: `film(yard)`, or `film(yard, gate)` for two takes of one moment. */
internal data class FilmArtifact(
    val kind: String,
    val ids: List<String>,
) {
    override fun toString(): String = ids.joinToString(",", "$kind(", ")")

    companion object {
        private val form = Regex("""(film)\(([^()]+)\)""")
        private const val TAKES = 2

        fun of(raw: String?): FilmArtifact? {
            val (kind, names) = form.matchEntire(raw.orEmpty().trim())?.destructured ?: return null
            val ids = names.split(',').map(String::trim)
            return FilmArtifact(kind, ids).takeIf { ids.toSet().size == ids.size && ids.size <= TAKES }
        }
    }
}

/** The questions whose answers lie in a film. Everything an option points at has to be in what the question opens. */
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
            return Outcome.Err(listOf(invalid(block.ref, "artifact names a film, or two, of this file")))
        }
        val parsed = parser.resolve(choice)
        val targets = parsed.getOrNull() ?: return Outcome.Err(parsed.problemsOrEmpty())
        val strange = targets.values.flatten().firstOrNull { it.clip() !in artifact.ids }
        if (strange != null) {
            val message = "An option points outside $artifact"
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

    private fun Target.clip(): String? =
        when (this) {
            is Moment -> clip.value
            is Stretch -> clip.value
            is RegionAt -> clip.value
            else -> null
        }
}
