package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.compiler.emit.Emitter
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** P52.12: messages that cannot be one and pass, and blocks that nobody reads. */
@Suppress("MagicNumber")
internal class SameAttackTest {
    @get:Rule
    val rig = PhoneRig()

    private val mark = "# SAME: M0101\n"
    private val away = "# PHONE: Kit, from 09:10\n# AWAY: 09:00 to 09:09\n@ Ash\n"
    private val end = "# AWAY END\n@ Ash\n09:11 Ash: Now.\n! Later"

    private fun differs(script: String) =
        assertEquals(listOf(ProblemCode.STORY_SAME_MESSAGE_DIFFERS), rig.errors(script).map { it.code }, script)

    @Test
    fun aTextMessageIsNotAMessageOfTheChat() {
        differs("# PHONE: Ash, from 09:00\n@ SMS · Kit\n${mark}09:06 Kit: Coming.\n$away${mark}09:06 ME: Coming.\n$end")
    }

    @Test
    fun twoPhotosAreNotOne() {
        differs("$MORNING${mark}09:06 Kit: [2 photos] Look.\n$away${mark}09:06 ME: [photo] Look.\n$end")
    }

    /** On the other road he has sent what never came, or it came and nobody sent it. */
    @Test
    fun aMessageStandsOnBothPhonesOnEveryRoad() {
        val coming = "% IF SEEN | yes\n${mark}09:06 Kit: Coming.\n% END\n"
        differs("$MORNING$REPLY$coming$away${mark}09:06 ME: Coming.\n$end")
        differs("$MORNING$REPLY$coming$away% IF -SEEN | no\n${mark}09:06 ME: Coming.\n% END\n$end")
    }

    /** What came in the chapter before he can read and not point at, so that copy opens no way to the answer. */
    @Test
    fun aCopyOfTheChapterBeforeIsNoAnswer() {
        val second =
            "= EP 2 | Two | 1 Jan 2030 | Again.\n$away${mark}09:06 ME: Coming.\n# AWAY END\n@ Ash\n09:11 Ash: Now.\n" +
                "# PHONE: Ash, from 09:20\n@ Kit\n09:21 Kit: Which?\n" +
                "? Which one?\n- [ok] He comes => Kit: \"Yes.\"\n- [x] He waits => Kit: \"No.\"\n! Later"
        val bind = answer("message(kit-ash, 09:06, \"Coming\")", "message(ash-kit, 09:21, \"Which?\")")
        val title = rig.chapters("$MORNING${mark}09:06 Kit: Coming.\n! Later", second, bind)
        val problems = Emitter.prepare(title, CompileOptions()).compilation.problems
        val fault = problems.single { it.severity == Severity.ERROR }
        assertEquals(ProblemCode.STORY_PHONE_NOT_HELD, fault.code)
        assertContains(fault.message, "come to both in this chapter")
    }

    /** Without a phone nothing lies away, and the player lives through what the writer meant as past. */
    @Test
    fun aBlockInATitleOnOnePhoneIsRefused() {
        val script = "@ Kit\n09:01 Kit: Look.\n# AWAY: 09:00 to 09:09\n09:02 Kit: Look.\n# AWAY END\n! Later"
        assertContains(rig.problems(script).map { it.ref?.line }, 4)
    }

    /** Each copied part doubles the answer: twelve make 4,096 targets, and with eighteen the compiler runs out of memory. */
    @Test
    fun anAnswerOfManyCopiesStaysSmall() {
        fun words(who: String) = (1..12).joinToString("") { "# SAME: M%04d\n09:%02d $who: Word $it.\n".format(it, it) }
        val parts = (1..12).joinToString { "message(kit-ash, 09:%02d, \"Word $it.\")".format(it) }
        val script =
            "# PHONE: Ash, from 09:00\n@ Kit\n${words(
                "Kit",
            )}# PHONE: Kit, from 09:20\n# AWAY: 09:00 to 09:19\n@ Ash\n" +
                "${words("ME")}# AWAY END\n@ Ash\n09:21 Ash: Now.\n" +
                "? Which one?\n- [ok] He comes => Ash: \"Yes.\"\n- [x] He waits => Ash: \"No.\"\n! Later"
        val (_, pack) =
            rig.played(script, bind = answer("sequence($parts)", "message(kit-ash, 09:21, \"Now\")"))
        val targets =
            pack.interactions
                .single()
                .options
                .first()
                .targets
        assertTrue(targets.size <= 100, "${targets.size} targets for one answer")
    }

    /** Both texts look alike on the screen, so the fault has to say what the letter is. */
    @Test
    fun aSpaceThatLooksLikeASpaceIsNamed() {
        val script = "$MORNING${mark}09:06 Kit: Coming\u00a0now.\n$away${mark}09:06 ME: Coming now.\n$end"
        assertContains(rig.errors(script).single().message, "space")
    }

    private fun answer(
        right: String,
        wrong: String,
    ) = """
        [[choice]]
        at = "Which one?"
        present = "tool"
        tool = "search"
        [[choice.option]]
        at = "He comes"
        targets = ['$right']
        [[choice.option]]
        at = "He waits"
        targets = ['$wrong']
        """

    /** `[photo]` on both phones and two files behind them: one message that shows a gate here and a dog there. */
    @Test
    fun oneMessageShowsOnePicture() {
        fun art(
            chat: String,
            file: String,
        ) = "[[art]]\nat = 'message($chat, 09:06, \"[photo]\")'\nassets = [\"$file\"]\nalt = \"A $file.\"\n"
        val script = "$MORNING${mark}09:06 Kit: [photo] Look.\n$away${mark}09:06 ME: [photo] Look.\n$end"
        val one = art("ash-kit", "gate")
        assertEquals(emptyList(), rig.errors(script, bind = one + art("kit-ash", "gate")))
        val two = rig.errors(script, bind = one + art("kit-ash", "dog"))
        assertTrue(two.any { it.code == ProblemCode.STORY_SAME_MESSAGE_DIFFERS }, "$two")
    }

    /** Whoever says No never sees the visit. He opens Kit's phone later, and what Ash got was never sent from it. */
    @Test
    fun aCopyThatOnlyAVisitBringsIsMissingLater() {
        val visit = "% IF SEEN | yes\n$away${mark}09:06 ME: Coming.\n# AWAY END\n@ Ash\n09:11 Ash: Now.\n% END\n"
        val later = "# PHONE: Kit, from 09:30\n@ Ash\n09:31 Ash: Where are you?\n! Later"
        differs("$MORNING$REPLY${mark}09:06 Kit: Coming.\n$visit$later")
    }

    /** Three of four words in a group, read on three phones. He points at two here and at one there, and is right. */
    @Test
    fun aRightMixtureOfCopiesIsRightOrTheWriterIsTold() {
        fun words(who: String) = (1..4).joinToString("") { "# SAME: M%04d\n09:%02d $who: Word $it.\n".format(it, it) }

        fun on(
            who: String,
            kit: String = "Kit",
        ) = "# AWAY: 09:00 to 09:09\n@ GROUP · Crew\n${words(kit)}# AWAY END\n@ GROUP · Crew\n$who: On.\n"
        val script =
            "# PHONE: Ash, from 09:10\n${on("09:11 Kit")}# PHONE: Nana, from 09:20\n${on("09:21 Kit")}" +
                "# PHONE: Kit, from 09:30\n${on("09:31 Nana", "ME")}" +
                "? Which one?\n- [ok] He comes => Nana: \"Yes.\"\n- [x] He waits => Nana: \"No.\"\n! Later"
        val parts = (1..4).joinToString { "message(kit-crew, 09:%02d, \"Word $it.\")".format(it) }
        val bind = answer("set(3 of $parts)", "message(kit-crew, 09:31, \"On\")")
        val result = Emitter.prepare(rig.source(script, bind = bind), CompileOptions())
        val problems = result.compilation.problems.filter { it.code != ProblemCode.STORY_RULE_FAILED }
        assertEquals(emptyList(), problems.filter { it.severity == Severity.ERROR })
        // Only a word about this: other warnings come and go, and one of them kept this test green once.
        val told = problems.filter { it.code == ProblemCode.STORY_SAME_MESSAGE_DIFFERS }
        val pack = PackCodec.V1.decode(result.files.getValue("s1/e01.pack")).getOrNull()
        val right =
            assertNotNull(pack)
                .interactions
                .single()
                .options
                .first()
                .targets
                .filterIsInstance<SetOf>()
        val his =
            listOf("ash-crew" to 1, "ash-crew" to 2, "nana-crew" to 3).map { (chat, word) ->
                Target.Message(ThreadId(chat), "Word $word.")
            }
        assertTrue(told.isNotEmpty() || right.any { it.items.containsAll(his) }, "${right.size} forms, and none is his")
    }
}
