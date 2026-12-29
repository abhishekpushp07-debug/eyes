package studio.script.compiler

import org.junit.Test
import studio.script.compiler.bind.ObjectText
import studio.script.compiler.bind.ObjectText.Bound
import studio.script.compiler.bind.ObjectText.Entry
import studio.script.compiler.bind.ObjectText.Error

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
}
