package studio.script.compiler

import org.junit.Rule
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.Fold
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PhoneTurns
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** One message on two phones is one message: pointing at either copy is the same answer. */
internal class SameMessagesTest {
    @get:Rule
    val rig = PhoneRig()

    private val mark = "# SAME: M0101\n"
    private val coming = "09:06 Kit: Coming."
    private val good = PhoneRig.HOUR.replace(coming, mark + coming)
    private val onKit = Target.Message(ThreadId("kit-ash"), Fold.normalize("Coming."))
    private val onAsh = Target.Message(ThreadId("ash-kit"), Fold.normalize("Coming."))
    private val alone = Target.Message(ThreadId("ash-kit"), Fold.normalize("Where?"))

    @Test
    fun thePackKnowsBothRowsOfOneMessage() {
        val (_, pack) = rig.played(good)
        val copy = assertNotNull(PhoneTurns.TABLE.of(pack)).copies.single()
        val said = listOf(copy.first, copy.again).map { assertIs<Op.Say>(pack.ops[it]) }
        assertEquals(
            listOf("self" to "Coming.", "kit" to "Coming."),
            said.map {
                it.from.value to
                    (it.body as Body.Text).text
            },
        )
    }

    @Test
    fun anAnswerThatAsksForOneCopyTakesTheOther() {
        val script =
            good.replace(
                "! 09:30",
                "? Which one?\n- [ok] He comes => Kit: \"Yes.\"\n- [no] He waits => Kit: \"No.\"\n! 09:30",
            )
        val bind =
            """
            [[choice]]
            at = "Which one?"
            present = "tool"
            tool = "search"
            [[choice.option]]
            at = "He comes"
            targets = ['message(kit-ash, 09:06, "Coming")']
            [[choice.option]]
            at = "He waits"
            targets = ['message(ash-kit, 09:01, "Where")']
            """
        val (_, pack) = rig.played(script, bind = bind)
        assertEquals(
            listOf(listOf(onKit, onAsh), listOf(alone)),
            pack.interactions
                .single()
                .options
                .map { it.targets },
        )
    }

    /** Two copied messages in one answer may be pointed at on any phone, in the order that was asked for. */
    @Test
    fun aCopyInsideALargerAnswerCountsToo() {
        val source = rig.source(good)
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val same = SameMessages(tree.episodes.single(), tree.resolved.contexts)

        fun forms(target: Target) =
            same
                .widen(question(target))
                .options
                .single()
                .targets
        assertEquals(listOf(SetOf(setOf(alone, onKit)), SetOf(setOf(alone, onAsh))), forms(SetOf(setOf(alone, onKit))))
        val open = Target.Sequence(listOf(alone, onAsh), openTail = true)
        assertEquals(listOf(open, Target.Sequence(listOf(alone, onKit), openTail = true)), forms(open))
        assertEquals(listOf(alone), forms(alone))
    }

    @Test
    fun aMarkThatCannotBeTrueIsRefused() {
        val third = "09:22 Nana: Good."
        for ((script, words) in listOf(
            PhoneRig.HOUR.replaceFirst(coming, mark + coming) to "Only this message is marked",
            good.replaceFirst(coming, "$coming\n$mark$coming") to "of this conversation has the same mark",
            good.replace("${mark}09:06 Kit: Coming.\n! ", "09:06 Kit: Coming.\n${mark}09:06 ME: Coming.\n! ") to
                "from another person",
            good.replaceFirst(coming, "09:06 Kit: Coming!") to "differs from the other one",
            good.replaceFirst(coming, "09:07 Kit: Coming.") to "differs from the other one",
        )) {
            val problems = rig.errors(script)
            assertContains(problems.joinToString { it.message }, words)
        }
        val alone = rig.errors(PhoneRig.HOUR.replace(third, mark + third)).single()
        assertEquals(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, alone.code)
    }

    private fun question(target: Target) =
        InteractionDef(
            Presentation.TOOL,
            tool = null,
            Resolution.COMMIT,
            prompt = "Which one?",
            anchor = null,
            options = listOf(OptionDef("One", targets = listOf(target))),
        )
}
