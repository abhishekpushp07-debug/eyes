package studio.script.compiler

import org.junit.Test
import studio.kernel.AssetId
import studio.script.compiler.bind.ModelBindingV2
import studio.script.compiler.bind.ModelBindingV2.Sphere
import studio.script.compiler.bind.ModelBindingV2.State
import studio.script.compiler.bind.ModelBindingV2.Still
import studio.script.compiler.bind.ObjectText
import studio.script.compiler.bind.ObjectText.Bound
import studio.script.compiler.bind.ObjectText.Entry
import studio.script.compiler.bind.ObjectText.Error
import studio.script.compiler.bind.ObjectText.ResolvedPin
import studio.script.compiler.check.TextInImages

class ObjectTextTest {
    private val front = Entry("r1", "A  01")
    private val back = Entry("r2", "B-02")

    private fun bind(entries: List<Entry>, writing: Boolean = true, description: String? = "[A  01]") =
        ObjectText.bind("p1", setOf("r1", "r2"), description, listOf("(B-02)", "C-03"), writing, entries)

    @Test fun exactDescriptionAndLineStayHiddenUntilThisPinIsHeld() {
        val entries = mutableListOf(front, back)
        val bound = bind(entries) as Bound
        entries.clear()
        val held = mutableSetOf("p2")
        check(!bound.warnMissingText)
        check(bound.forIndex(emptySet()).isEmpty())
        check(bound.forIndex(held).isEmpty())
        held.add("p1")
        check(bound.forIndex(held) == listOf(front, back))
        held.remove("p1")
        check(bound.forIndex(held).isEmpty())
    }

    @Test fun aSingleScriptLineSufficesWithoutADescription() {
        val bound = bind(listOf(back), description = null) as Bound
        check(bound.forIndex(setOf("p1")) == listOf(back))
    }

    @Test fun aBadEntryRejectsTheModelWithoutJoiningOrRewritingLines() {
        for (words in listOf("", "  ", "X-99", "a  01", "A 01", "B-02) C-03", "B-02)\nC-03")) {
            check(bind(listOf(front, back.copy(words = words))) == Error.BIND_OBJECT_TEXT_NOT_IN_SCRIPT)
        }
    }

    @Test fun aRegionMustBelongToTheResolvedModel() {
        for (region in listOf(" ", "r3")) {
            check(bind(listOf(front.copy(region = region))) == Error.BIND_MODEL_REGION_MISSING)
        }
    }

    @Test fun declaredWritingWithoutEntriesWarnsButDoesNotSupplyWords() {
        val missing = bind(emptyList()) as Bound
        check(missing.warnMissingText && missing.forIndex(setOf("p1")).isEmpty())
        check(!(bind(emptyList(), writing = false) as Bound).warnMissingText)
    }

    private val a = Still(AssetId("a"))
    private val b = Still(AssetId("b"))
    private val c = Still(AssetId("c"))
    private val d = Still(AssetId("d"))
    private val images = mapOf(
        a.asset to setOf("r1"), b.asset to emptySet(), c.asset to setOf("r2"), d.asset to setOf("r3"),
    )
    private val early = State("first", "A", listOf(a, b), Sphere(0.0, 0.0, 0.0, 1.0))
    private val late = early.copy(id = "last", stills = listOf(a, c))
    private val base = ResolvedPin("[A  01]", ModelBindingV2(), listOf(a, d), setOf(d.asset))
    private val states = base.copy(description = "[D-04]", model = ModelBindingV2(listOf(early, late)))
    private val pins = mapOf("p1" to base, "p2" to states)

    private fun resolve(pin: String, vararg entries: Entry) =
        ObjectText.bindResolved(pin, pins, images, listOf("(B-02)"), entries.toList())

    @Test fun onlyTheSelectedPinsDescriptionAndStillRegionsParticipate() {
        check(resolve("unknown", back) == Error.BIND_MODEL_PIN_MISSING)
        check(resolve("p1", back) == Error.BIND_MODEL_REGION_MISSING)
        check(resolve("p2", front) == Error.BIND_OBJECT_TEXT_NOT_IN_SCRIPT)
        check(resolve("p2", back, back.copy(region = "r3")) == Error.BIND_MODEL_REGION_MISSING)
        check((resolve("p1") as Bound).warnMissingText)
        check(!(resolve("p2") as Bound).warnMissingText)
    }

    @Test fun unresolvedStillRejectsEvenWhenAnotherStillHasTheRequestedRegion() {
        val result = ObjectText.bindResolved("p2", pins, images - b.asset, listOf(back.words), listOf(back))
        check(result == Error.BIND_MODEL_STATE_STILLS)
    }

    @Test fun malformedPinAndEmptyStatesCannotUseBaseFallback() {
        val broken = mapOf(" " to base, "p2" to base.copy(model = ModelBindingV2(emptyList())))
        fun result(pin: String) = ObjectText.bindResolved(pin, broken, images, emptyList(), listOf(front))
        check(result(" ") == Error.BIND_MODEL_PIN_MISSING)
        check(result("p2") == Error.BIND_MODEL_STATE_STILLS)
    }

    @Test fun heldIndexKeepsSharedRegionIdsSeparateAndDropsRevokedPins() {
        val other = Entry("r1", "D-04")
        val models = listOf(resolve("p1", front) as Bound, resolve("p2", other, back) as Bound)
        val held = mutableSetOf("p2")
        check(ObjectText.forIndex(models, held) == mapOf("p2" to listOf(other, back)))
        held.add("p1")
        check(ObjectText.forIndex(models, held) == mapOf("p1" to listOf(front), "p2" to listOf(other, back)))
        held.clear()
        check(ObjectText.forIndex(models, held).isEmpty())
    }

    @Test fun photoWaiverDoesNotSupplyObjectWordsOrSuppressMissingWriting() {
        val description = List(40) { "w$it" }.joinToString(" ", "\"", "\"")
        val photo = TextInImages.Binding.PHOTO
        check(TextInImages.check(photo, true, pinDescription = description)?.fatal == true)
        check(TextInImages.check(photo, true, null, description, plainPhoto = true, reason = "fixture") == null)
        val pin = mapOf("p1" to base.copy(description = description))
        val bound = ObjectText.bindResolved("p1", pin, images, emptyList(), emptyList()) as Bound
        check(bound.warnMissingText)
        check(ObjectText.forIndex(listOf(bound), setOf("p1")).isEmpty())
    }
}
