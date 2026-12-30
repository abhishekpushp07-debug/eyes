package studio.script.compiler.bind

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.script.model.ir.Target
import studio.script.model.story.Sittings

/** The questions with `tool = "chain"`. An option names its proofs with `chain(..)`, or one answer as anywhere else. */
internal class ChainBinding(
    private val choice: InteractionBinding,
    private val scope: TargetScope,
) {
    private val block = choice.block
    private val chains =
        ChainTargets(ProofVoices(scope.anchors, declared(), scope.file.pinSources(::answer)), ::answer)

    fun resolve(): Outcome<Map<Int, List<Target>>> {
        val read =
            choice.options.toSortedMap().mapValues { (_, option) -> option.targets.map { targets(it.trim()) } }
        val problems = read.values.flatten().flatMap { it.problemsOrEmpty() }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val found = read.mapValues { (_, targets) -> targets.flatMap { it.getOrNull().orEmpty() }.distinct() }
        val issue = block.checkArgument(found, scope.anchors) ?: return found.apart(block.ref)
        return Outcome.Err(listOf(issue))
    }

    private fun answer(raw: String): Target? = scope.target(raw, block.ref)

    private fun targets(raw: String): Outcome<List<Target>> {
        if (raw.startsWith(CHAIN) && raw.endsWith(')')) {
            return chains.read(raw.removePrefix(CHAIN).removeSuffix(")").splitAt(','), block)
        }
        val target = answer(raw) ?: return Outcome.Err(listOf(invalid(block.ref, scope.advice(raw))))
        return Outcome.Ok(listOf(target))
    }

    /** Whose word each paper is, as the sitting around this question says it. */
    private fun declared(): Map<String, String> {
        val sittings =
            scope.file.story
                ?.source
                ?.data
                ?.get(Sittings.TABLE.name) as? JsonObject
        val around = sittings?.values?.filterIsInstance<JsonObject>()?.firstOrNull(::surrounds)
        val voices = around?.get("voices") as? JsonObject
        return voices.orEmpty().mapValues { (_, voice) -> (voice as? JsonPrimitive)?.content.orEmpty() }
    }

    private fun surrounds(sitting: JsonObject): Boolean {
        val from = line(sitting, "from") ?: return false
        val until = line(sitting, "until") ?: return false
        return choice.item.ref.line in from until until
    }

    private fun line(
        sitting: JsonObject,
        key: String,
    ): Int? =
        BindingBlock(sitting, block.ref)[key]
            ?.let { scope.anchors.at(it, block.ref) }
            ?.getOrNull()
            ?.ref
            ?.line

    private companion object {
        const val CHAIN = "chain("
    }
}
