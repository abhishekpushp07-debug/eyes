package studio.script.compiler.bind

import studio.kernel.AppId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.model.ir.Target

public class TargetBinding(
    private val anchors: Anchors,
    private val file: BindingFile,
    private val apps: Set<AppId> = anchors.tree.apps,
) {
    private val scope = TargetScope(anchors, file, apps)
    private val forms = ClauseBinding(anchors, file)

    public fun resolve(choice: InteractionBinding): Outcome<Map<Int, List<Target>>> {
        val block = choice.block
        val tool = block["tool"] ?: anchors.tree.vocab.toolFor(choice.item.prompt)
        if (tool == "compare" && block["form"] == null) return Outcome.Ok(emptyMap())
        // A ground may name any paper of the season: the check of cases knows the roads and says when one comes too late.
        val season = TargetScope(anchors, file, apps, anchors.tree.pins.pins)
        val cases = GroundsBinding(choice) { season.target(it, block.ref) }
        val parsed = if (tool == "case") cases.resolve() else collectTargets(choice, tool)
        val results = parsed.getOrNull() ?: return parsed
        val issue =
            when (tool) {
                "compare" -> block.checkComparison(results, file, anchors)
                "case", "cross", "exhibit" -> block.checkArgument(results, anchors, room = tool == "exhibit")
                else -> null
            }
        return if (issue == null) Outcome.Ok(results) else Outcome.Err(listOf(issue))
    }

    private fun collectTargets(
        choice: InteractionBinding,
        tool: String?,
    ): Outcome<Map<Int, List<Target>>> {
        if (tool == "chain") return ChainBinding(choice, scope).resolve()
        if (forms.answers(choice, tool)) return forms.targets(choice)
        val block = choice.block
        val assigned = mutableMapOf<Target, Int>()
        val results = mutableMapOf<Int, List<Target>>()
        for ((index, option) in choice.options) {
            val ref = option.ref ?: block.ref
            val resolved =
                option.targets.map { raw ->
                    if (tool == "compare" && block.wrongImage(raw.trim())) {
                        return Outcome.Err(
                            listOf(invalid(ref, "Wrong tapped image", ProblemCode.BIND_COMPARE_WRONG_IMAGE)),
                        )
                    }
                    val target =
                        scope.target(raw.trim(), ref)
                            ?: return Outcome.Err(listOf(invalid(ref, scope.advice(raw))))
                    val prior = assigned.put(target, index)
                    if (prior != null && prior != index) {
                        val problem =
                            invalid(ref, "Two options share a target", ProblemCode.BIND_TARGET_SHARED)
                        return Outcome.Err(listOf(problem))
                    }
                    target
                }
            results[index] = resolved.distinct()
        }
        return Outcome.Ok(results)
    }
}
