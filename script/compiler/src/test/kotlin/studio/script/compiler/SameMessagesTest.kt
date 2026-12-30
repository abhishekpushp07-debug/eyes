package studio.script.compiler

import org.junit.Rule
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.bind.Overrides
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PhoneTurns
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** One message on two phones is one message: pointing at either copy is the same answer. */
@Suppress("MagicNumber")
internal class SameMessagesTest {
    @get:Rule
    val rig = PhoneRig()

    private val mark = "# SAME: M0101\n"
    private val coming = "09:06 Kit: Coming."
    private val good = PhoneRig.HOUR.replace(coming, mark + coming)
    private val onKit = Target.Message(ThreadId("kit-ash"), "Coming.")
    private val onAsh = Target.Message(ThreadId("ash-kit"), "Coming.")
    private val alone = Target.Message(ThreadId("ash-kit"), "Where?")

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
                "? Which one?\n- [ok] He comes => Kit: \"Yes.\"\n- [x] He waits => Kit: \"No.\"\n! 09:30",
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

        val answer = assertNotNull(tree.episodes.single().ast).items.first().ref

        fun forms(target: Target) = same.widen(Overrides(targets = mapOf(answer to listOf(target)))).targets[answer]
        assertEquals(listOf(SetOf(setOf(alone, onKit)), SetOf(setOf(alone, onAsh))), forms(SetOf(setOf(alone, onKit))))
        val some = SetOf(setOf(alone, onKit), enough = 1)
        assertEquals(listOf(some, SetOf(setOf(alone, onAsh), enough = 1)), forms(some), "One of two stays one of two")
        val open = Target.Sequence(listOf(alone, onAsh), openTail = true)
        assertEquals(listOf(open, Target.Sequence(listOf(alone, onKit), openTail = true)), forms(open))
        assertEquals(listOf(alone), forms(alone))
        val both = Overrides(targets = mapOf(answer to listOf(onKit, onAsh)))
        assertEquals(both, same.widen(both), "An answer that names both copies already has each of them once")
        val shorter = Target.Message(onAsh.thread, "Com")
        assertEquals(listOf(shorter), forms(shorter), "Another message whose words stand in the copy")
    }

    /** Both texts are shown, with the first letter that differs, and a letter is what a reader calls one. */
    @Test
    fun theFirstLetterThatDiffersIsMarked() {
        for ((other, words) in listOf(
            "Comming." to listOf("Com[m]ing.", "Com[i]ng."),
            "Coming" to listOf("Coming[]", "Coming[.]"),
            "coming." to listOf("[c]oming.", "[C]oming."),
        )) {
            val problem = rig.errors(good.replaceFirst(coming, "09:06 Kit: $other")).single()
            assertEquals(ProblemCode.STORY_SAME_MESSAGE_DIFFERS to 19, problem.code to problem.ref?.line)
            for (part in words + "e1.story:11") assertContains(problem.message, part)
        }
        val hindi = good.replace("Coming.", "\u092a\u093f\u0924\u093e").replaceFirst("\u092a\u093f", "\u092a")
        val sign = rig.errors(hindi).single().message
        for (part in listOf("[\u092a\u093f]\u0924\u093e", "[\u092a]\u0924\u093e")) assertContains(sign, part)
    }

    /** Two marked messages have to be able to be one: the same moment, two phones, and the same people. */
    @Test
    fun copiesLieInTheChatOfTheSamePeopleAtTheSameMoment() {
        val ash = "# PHONE: Ash, from 09:00\n@ Kit\n${mark}09:06 Kit: Coming.\n"
        val crew = "@ GROUP · Crew\n${mark}09:06 Kit: Coming.\n"
        val end = "! Later"
        for ((script, words) in listOf(
            "$ash# PHONE: Kit, from 09:05, the next day\n@ Ash\n${mark}09:06 ME: Coming.\n$end" to
                "came on 2 Jan 2030 at 09:06, the one at",
            "$ash$crew$end" to "A copy lies on another phone",
            "$ash# PHONE: Nana, from 09:06\n@ Kit\n${mark}09:06 Kit: Coming.\n$end" to "between two people",
            "$ash# PHONE: Kit, from 09:06\n@ GROUP · Crew\n${mark}09:06 ME: Coming.\n$end" to "between two people",
        )) {
            val problem = rig.errors(script).single()
            assertEquals(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, problem.code)
            assertContains(problem.message, words)
        }
    }

    /** A group has the message on every phone, and each copy points back at the first one. */
    @Test
    fun aMessageToAGroupLiesOnThreePhones() {
        fun on(who: String) = "# PHONE: $who, from 09:06\n@ GROUP · Crew\n${mark}09:06 Kit: Coming.\n"
        val (_, pack) = rig.played(on("Ash") + on("Nana") + on("Kit").replace("Kit: C", "ME: C") + "! Later")
        val rows = pack.ops.indices.filter { pack.ops[it] is Op.Say }
        val copies = assertNotNull(PhoneTurns.TABLE.of(pack)).copies.map { it.first to it.again }
        assertEquals(rows.drop(1).map { rows.first() to it }, copies)
    }

    /** A guest reads along on a phone that is not theirs. Its people are those of its owner. */
    @Test
    fun aGuestDoesNotChangeWhoseChatItIs() {
        val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\nguests = [\"nana\"]\n"
        val phones = "$ash[[phone]]\nid = \"kit\"\nowner = \"kit\"\n"
        val script =
            "# PHONE: Nana, from 09:00\n@ Kit\n${mark}09:06 Kit: Coming.\n" +
                "# PHONE: Kit, from 09:06\n@ Ash\n${mark}09:06 ME: Coming.\n! Later"
        assertEquals(emptyList(), rig.errors(script, phones))
    }

    @Test
    fun aMarkThatCannotBeTrueIsRefused() {
        val third = "09:22 Nana: Good."
        for ((script, words) in listOf(
            PhoneRig.HOUR.replaceFirst(coming, mark + coming) to "Only this message is marked",
            good.replaceFirst(coming, "$coming\n$mark$coming") to "A copy lies on another phone",
            good.replace("${mark}09:06 Kit: Coming.\n@ ", "09:06 Kit: Coming.\n${mark}09:06 ME: Coming.\n@ ") to
                "from another person",
            good.replaceFirst(coming, "09:07 Kit: Coming.") to "came on 1 Jan 2030 at 09:06, the one at",
        )) {
            val problem = rig.errors(script).single()
            assertEquals(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, problem.code)
            assertContains(problem.message, words)
        }
        val alone = rig.errors(PhoneRig.HOUR.replace(third, mark + third)).single()
        assertEquals(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, alone.code)
    }
}
