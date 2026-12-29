package studio.script.compiler

import org.junit.Test
import studio.kernel.AssetId
import studio.script.compiler.bind.ModelBindingV2
import studio.script.compiler.bind.ModelBindingV2.Cost
import studio.script.compiler.bind.ModelBindingV2.Issue
import studio.script.compiler.bind.ModelBindingV2.Sphere
import studio.script.compiler.bind.ModelBindingV2.State
import studio.script.compiler.bind.ModelBindingV2.Still

class ModelBindingV2Test {
    private val base = AssetId("tag")
    private val other = AssetId("tag-b")
    private val front = Still(AssetId("a"), raking = true)
    private val back = Still(AssetId("b"))
    private val stills = listOf(front, back)
    private val first = State("a", "early", stills, Sphere(0.0, 0.0, 0.0, 1.0), show = setOf("tab"))
    private val last = State("b", "late", stills, first.bounds, alternate = other)
    private val cost = Cost(350_000, 10_000, 1, 1024)

    private fun issues(
        end: State = last,
        binding: ModelBindingV2 = ModelBindingV2(listOf(first, end), "held"),
        scope: Set<String>? = null,
        extra: Cost = cost,
        variants: Set<String> = emptySet(),
    ) = binding.validate(
        base, stills, setOf("tab"), setOf("early", "late"),
        mapOf(front.asset to setOf("mark"), back.asset to emptySet(), AssetId("c") to emptySet()),
        mapOf("mark" to scope), mapOf(base to cost, other to extra), variants,
    )

    @Test fun onlyLoaderApplicableVariantsCanShip() {
        val tint = first.copy(id = "b", variant = "tint")
        val invalid = setOf(Issue.BIND_MODEL_STATE_INVALID)
        check(issues(tint) == invalid)
        check(issues(tint, variants = setOf("other")) == invalid)
        check(issues(tint, variants = setOf("tint")).isEmpty())
        check(issues(tint.copy(variant = " "), variants = setOf(" ")) == invalid)
        check(issues(last.copy(variant = "tint"), variants = setOf("tint")) == invalid)
    }

    @Test fun orderedTagAndRepeatedFile() {
        val states = listOf(first, last, last.copy(id = "c"))
        val binding = ModelBindingV2(states, "held", true, 0.04)
        check(issues(binding = binding).isEmpty())
        check(binding.states?.map { it.id } == listOf("a", "b", "c"))
    }

    @Test fun distinctResolvedStills() {
        for (list in listOf(listOf(front), listOf(front, front), listOf(front, Still(AssetId("missing"))))) {
            check(issues(last.copy(stills = list)) == setOf(Issue.BIND_MODEL_STATE_STILLS))
        }
    }

    @Test fun heldNeedsRakingInEveryState() {
        val flat = last.copy(stills = listOf(front.copy(raking = false), back))
        check(issues(flat) == setOf(Issue.BIND_MODEL_RAKING_STILL))
        check(issues(binding = ModelBindingV2(light = "ambient")) == setOf(Issue.BIND_MODEL_LIGHT))
    }

    @Test fun onlyInMustNameAnExistingStateWithCoverage() {
        val blank = last.copy(stills = listOf(Still(AssetId("c"), true), back))
        check(issues(blank, scope = setOf("a")).isEmpty())
        for (scope in listOf(null, emptySet(), setOf("b"), setOf("absent"))) {
            check(issues(blank, scope = scope) == setOf(Issue.BIND_MODEL_REGION_MISSING))
        }
    }

    @Test fun sphereIncludesCentreDisplacement() {
        check(issues(last.copy(bounds = first.bounds.copy(radius = 1.05))).isEmpty())
        for (sphere in listOf(first.bounds.copy(radius = 1.2), first.bounds.copy(x = 0.06),
                first.bounds.copy(radius = 0.0), first.bounds.copy(z = Double.NaN))) {
            check(issues(last.copy(bounds = sphere)) == setOf(Issue.BIND_MODEL_STATE_BOUNDS))
        }
    }

    @Test fun enforceWholeObjectLimitsBeforeAdding() {
        for (tooLarge in listOf(cost.copy(bytes = Long.MAX_VALUE), cost.copy(triangles = 10_001),
                cost.copy(materials = 3), cost.copy(largestEdge = 1025))) {
            check(issues(extra = tooLarge) == setOf(Issue.ASSET_MODEL_BUDGET))
        }
    }

    @Test fun rejectUnresolvedOrConflictingState() {
        for (invalid in listOf(last.copy(id = "a"), last.copy(label = "unknown"), last.copy(show = setOf("tab")),
                first.copy(id = "b", hide = setOf("tab")), first.copy(id = "b", hide = setOf("missing")))) {
            check(issues(invalid) == setOf(Issue.BIND_MODEL_STATE_INVALID))
        }
    }

    @Test fun scaleNeedsPositiveRepresentableLength() {
        for (m in listOf(null, 0.0, -1.0, Double.NaN, Double.MAX_VALUE, Double.MIN_VALUE)) {
            check(issues(binding = ModelBindingV2(scale = true, longest = m)) == setOf(Issue.BIND_MODEL_SCALE))
        }
        check(issues(binding = ModelBindingV2()).isEmpty())
    }
}
