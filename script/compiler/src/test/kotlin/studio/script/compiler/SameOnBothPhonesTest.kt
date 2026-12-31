package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.compiler.emit.Emitter
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** P52.12: one message shows the same thing everywhere, is missing nowhere, and can be pointed at on any phone. */
@Suppress("MagicNumber")
internal class SameOnBothPhonesTest {
    @get:Rule
    val rig = PhoneRig()

    private val mark = "# SAME: M0101\n"
    private val away = "# PHONE: Kit, from 09:10\n# AWAY: 09:00 to 09:09\n@ Ash\n"
    private val back = "# AWAY END\n@ Ash\n09:11 Ash: Now.\n"
    private val got = "${mark}09:06 Kit: Coming.\n"
    private val sent = "${mark}09:06 ME: Coming.\n"
    private val end = "! Later"

    private fun told(
        script: String,
        bind: String? = null,
    ): List<Problem> =
        Emitter
            .prepare(rig.source(script, bind = bind), CompileOptions())
            .compilation.problems
            .filter { it.code == ProblemCode.STORY_SAME_MESSAGE_DIFFERS }

    /** Whatever the tag, the file behind it and what is said of it are the same. A copy without a file is only a doubt. */
    @Test
    fun whatAMessageCarriesIsTheSameOnBothPhones() {
        for (tag in listOf("[photo]", "[screenshot]", "[scan]", "[video, 0.10]", "[video loop]", "[2 photos]")) {
            val script = "$MORNING${mark}09:06 Kit: $tag Look.\n$away${mark}09:06 ME: $tag Look.\n$back$end"

            fun art(
                chat: String,
                rest: String,
            ) = "[[art]]\nat = 'message($chat, 09:06, \"[\")'\n$rest\n"
            val gate = "assets = [\"gate\", \"yard\"]\nalt = \"A gate.\"\ntaken = \"08:00\"\ndevice = \"Fern 2\""
            val here = art("ash-kit", gate)
            assertEquals(emptyList(), told(script, here + art("kit-ash", gate)), tag)
            for ((was, other) in listOf(
                "\"gate\"" to "\"dog\"",
                "\"yard\"" to "\"dog\"",
                "A gate" to "A dog",
                "08:00" to "08:30",
                "Fern" to "Moss",
            )) {
                val fault = told(script, here + art("kit-ash", gate.replace(was, other))).single()
                assertEquals(Severity.ERROR to 11, fault.severity to fault.ref?.line, "$tag $other")
                assertContains(fault.message, other.trim('"'))
                assertContains(fault.message, was.trim('"'))
            }
            val half = told(script, here).single()
            assertEquals(Severity.WARNING to 11, half.severity to half.ref?.line, tag)
            assertContains(half.message, "e1.story:6 has an '[[art]]'")
            assertEquals(emptyList(), told(script), tag)
        }
    }

    /** Signs that look alike are called by their names. */
    @Test
    fun aSignThatLooksLikeAnotherIsNamed() {
        for ((here, there, names) in listOf(
            Triple("I'm here", "I’m here", "[apostrophe] [right single quotation mark]"),
            Triple("Now - here", "Now – here", "[hyphen-minus] [en dash]"),
            Triple("Now – here", "Now — here", "[en dash] [em dash]"),
            Triple("Say \"yes\"", "Say “yes”", "[quotation mark] [left double quotation mark]"),
            Triple("\u0939\u093e\u0901 |", "\u0939\u093e\u0901 \u0964", "[vertical line] [devanagari danda]"),
            Triple("1\u202fkm", "1\u00a0km", "[narrow no-break space] [no-break space]"),
        )) {
            val fault = told("$MORNING${mark}09:06 Kit: $here\n$away${mark}09:06 ME: $there\n$back$end").single()
            for (name in names.split("] [")) assertContains(fault.message, "[${name.trim('[', ']')}]")
        }
    }

    /** Kit's phone comes back after a visit behind an IF: in this chapter or the next, on this road, on every one or on the other. */
    @Test
    fun aVisitIsMissedByWhoeverOpensThePhoneLater() {
        val visit = "% IF SEEN | yes\n$away$sent$back% END\n"

        fun kit(
            road: String? = null,
            who: String = "Kit",
        ): String {
            val turn =
                "# PHONE: $who, from 09:30\n@ ${if (who == "Kit") "Ash" else "Kit"}\n09:31 * Rain falls.\n"
                    .replace("09:31 * ", "* ")
            return if (road == null) turn else "% IF $road | again\n$turn% END\n"
        }

        val first = "$MORNING$REPLY$got$visit"
        val rest = "# PHONE: Nana, from 09:40\n@ Ash\n09:41 Ash: Hi.\n$end"
        for ((later, missing) in listOf(
            kit() to true,
            kit("-SEEN") to true,
            kit("SEEN") to false,
            kit(who = "Ash") to false,
        )) {
            assertEquals(
                if (missing) listOf<Int?>(15) else emptyList(),
                told(first + later + rest).map { it.ref?.line },
                later,
            )
            val next = rig.chapters(first + end, "= EP 2 | Two | 1 Jan 2030 | Again.\n$later$rest")
            val problems = Emitter.prepare(next, CompileOptions()).compilation.problems
            val faults = problems.filter { it.code == ProblemCode.STORY_SAME_MESSAGE_DIFFERS }
            assertEquals(if (missing) 1 else 0, faults.size, "in the next chapter: $later")
            if (missing) assertContains(faults.single().message, "e2.story:")
        }
        // Whoever has one road behind him has neither copy, and nothing is missing.
        val both = "$MORNING$REPLY% IF SEEN | yes\n$got% END\n$visit"
        assertEquals(emptyList(), told(both + kit("-SEEN") + rest))
    }

    /** Two visits on two roads. Whoever has Kit's phone later was never on the road of the first, and misses nothing. */
    @Test
    fun aRoadThatNobodyTakesMissesNothing() {
        fun choice(
            words: String,
            flag: String,
        ) = "? $words\n- [ok] Yes => You wait. {$flag}\n- [ok] No => You go.\n"

        fun visit(
            flag: String,
            who: String,
            line: String,
        ) = "% IF $flag | yes\n# PHONE: $who, from 09:10\n# AWAY: 09:00 to 09:09\n" +
            "@ ${if (who == "Kit") "Ash" else "Kit"}\n$line# AWAY END\n# PHONE: Nana, from 09:11\n" +
            "@ Ash\n09:12 Ash: Now.\n% END\n"

        fun chapter(road: String) =
            "# PHONE: Nana, from 09:00\n@ Ash\n09:01 Ash: Look.\n${choice("One?", "SEEN")}${choice("Two?", "MORE")}" +
                visit("SEEN", "Ash", got) + visit("MORE", "Kit", sent) +
                "% IF $road | later\n# PHONE: Kit, from 09:30\n@ Ash\n09:31 Ash: Hi.\n% END\n$end"
        assertEquals(emptyList(), told(chapter("-SEEN")).map { it.message })
        assertEquals(1, told(chapter("SEEN")).size)
    }

    /** Three phones of a group, or two phones and many words: the writer hears it, with the number that still can be mixed. */
    @Test
    fun moreMixturesThanAnybodyCountsAreToldToTheWriter() {
        fun words(
            who: String,
            count: Int,
        ) = (1..count).joinToString("") { "# SAME: M%04d\n09:%02d $who: Word $it.\n".format(it, it) }

        fun on(
            who: String,
            hour: Int,
            count: Int,
        ): String {
            val kit = if (who == "Kit") "ME" else "Kit"
            val other = if (who == "Nana") "Kit" else "Nana"
            return "# PHONE: $who, from 09:${hour}0\n# AWAY: 09:00 to 09:09\n@ GROUP · Crew\n${words(kit, count)}" +
                "# AWAY END\n@ GROUP · Crew\n09:${hour}1 $other: On.\n"
        }

        fun warned(
            phones: List<String>,
            count: Int,
            form: String,
        ): List<Problem> {
            val parts = (1..count).joinToString { "message(kit-crew, 09:%02d, \"Word $it.\")".format(it) }
            val script = phones.withIndex().joinToString("") { (at, who) -> on(who, at.inc(), count) }
            val bind =
                """
                [[choice]]
                at = "Which one?"
                present = "tool"
                tool = "search"
                [[choice.option]]
                at = "He comes"
                targets = ['${form.format(parts)}']
                [[choice.option]]
                at = "He waits"
                targets = ['message(kit-crew, "On")']
                """
            val ask = "? Which one?\n- [ok] He comes => Nana: \"Yes.\"\n- [x] He waits => Nana: \"No.\"\n$end"
            return told(script + ask, bind)
        }
        val three = listOf("Ash", "Nana", "Kit")
        val two = listOf("Ash", "Kit")
        for (form in listOf("set(%s)", "sequence(%s)")) {
            assertEquals(emptyList(), warned(three, 3, form))
            assertEquals(emptyList(), warned(two, 6, form))
            for ((phones, count, most) in listOf(Triple(three, 4, 3), Triple(two, 7, 6))) {
                val fault = warned(phones, count, form).single()
                assertEquals(Severity.WARNING, fault.severity)
                assertContains(fault.message, "at most $most of them")
            }
        }
        assertEquals(Severity.WARNING, warned(three, 4, "set(3 of %s)").single().severity)
        val within = warned(two, 7, "sequence(set(%s), message(kit-crew, \"On\"))").single()
        assertContains(within.message, "at most 6 of them", message = "The set stands inside another form")
    }
}
