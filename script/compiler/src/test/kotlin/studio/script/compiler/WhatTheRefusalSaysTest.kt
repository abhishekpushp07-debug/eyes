package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The writer reads the refusal and nothing else. He does what it says, to the letter, and the chapter compiles. */
@Suppress("MagicNumber")
internal class WhatTheRefusalSaysTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! Later"
    private val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n"

    /** [wrong] with [phones] is refused at [line] with every one of the words, and each way they name is right. */
    private inner class Refused(
        val line: Int,
        val wrong: String,
        vararg val ways: Pair<String, String>,
        val phones: String? = null,
    ) {
        fun check() {
            val fault = rig.errors(wrong, phones).first()
            assertEquals(line, fault.ref?.line, "$fault\n$wrong")
            for ((words, right) in ways) {
                assertContains(fault.message, words)
                val (script, file) = right.split(FILE).let { it.first() to it.getOrNull(1) }
                assertEquals(emptyList(), rig.errors(script, file ?: phones).map { it.message }, "$words\n$right")
            }
        }
    }

    private fun taken(
        last: String,
        note: String,
    ) = "# PHONE: Ash, from 09:00\n@ Kit\n$last Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n$end"

    @Test
    fun aboutTheDateOfANote() {
        for (row in listOf(
            Refused(
                5,
                taken("17:30", "from 09:05, in the kitchen, with Joe"),
                "'the same day again'" to taken("17:30", "from 09:05, in the kitchen, with Joe, the same day again"),
                "'the next day'" to taken("17:30", "from 09:05, in the kitchen, with Joe, the next day"),
            ),
            Refused(
                5,
                taken("17:30", "from 18:00, the next town"),
                "'the next day'" to taken("17:30", "from 18:00, the next day"),
                "take it out" to taken("17:30", "from 18:00"),
            ),
            Refused(
                5,
                taken("12:30", "from 03:00, the next night"),
                "'the next day' for the first" to taken("12:30", "from 03:00, the next day"),
            ),
            Refused(
                5,
                taken("17:30", "from 17:31, the same evening again"),
                "leave 'the same evening again' out" to taken("17:30", "from 17:31"),
            ),
        )) {
            row.check()
        }
    }

    /** One phone, and an hour that it has shown already: the two ways to look back on it. */
    @Test
    fun aboutTheClockOfAPhoneThatGoesBack() {
        val evening = "# PHONE: Ash, from 21:00\n@ Kit\n21:05 Kit: Look.\n"
        val two = "$ash[[phone]]\nid = \"then\"\nowner = \"ash\"\n"
        Refused(
            5,
            "$evening# PHONE: Ash, from 16:00, the same day again\n@ Kit\n16:01 Kit: Early.\n$end",
            "in seasons/s1/e1.story:4" to "$evening# PHONE: Ash, from 21:10\n@ Kit\n21:11 Kit: Early.\n$end",
            "Begin at that minute or later" to "$evening# PHONE: Ash, from 21:05\n@ Kit\n21:05 Kit: Early.\n$end",
            "'1 Jan 2030 name: ...'" to "$evening# PHONE: Ash\n@ Kit\n1 Jan 2030 Kit: Early.\n$end",
            "a day in place of the minute" to "$evening@ Kit\n31 Dec 2029 Kit: Early.\n$end",
            "a second phone of the same owner from book/phones.toml" to
                "$evening# PHONE: then, from 16:00, the same day again\n@ Kit\n16:01 Kit: Early.\n$end$FILE$two",
        ).check()
        Refused(
            5,
            "$evening# PHONE: Kit, from 21:10\n@ Ash\n21:11 Ash: Now.\n$end",
            "'[[phone]]' with id and owner" to
                "$evening# PHONE: Kit, from 21:10\n@ Ash\n21:11 Ash: Now.\n$end$FILE$two[[phone]]\nid = \"kit\"\nowner = \"kit\"\n",
            phones = two,
        ).check()
    }

    @Test
    fun aboutWhoeverHoldsThePhone() {
        val nana = "${ash}guests = [\"nana\"]\n"
        val guest = MORNING.replace("PHONE: Ash", "PHONE: Nana")

        fun reply(words: String) = "$guest? Reply\n- [ok] Yes => $words\n- [ok] No => You wait.\n$end"
        val out = "Take the line out" to guest + end
        val message = "'09:05 ME: ...'" to "${guest}09:05 ME: Here.\n$end"
        for (line in listOf(
            "* Nana · online",
            "* Nana is typing…",
            "* Nana sent a photo · Gate",
            "! 09:05 · Nana: Up?",
        )) {
            Refused(5, "$guest$line\n$end", out, message, phones = nana).check()
        }
        for (words in listOf("Nana: \"Good.\"", "You wait. Nana: “Good.”")) {
            Refused(5, reply(words), "Write ME" to reply(words.replace("Nana", "ME")), phones = nana).check()
        }
        Refused(
            5,
            "$MORNING* Ash · online\n$end",
            "Take it out" to MORNING + end,
            "'09:05 ME: ...'" to "${MORNING}09:05 ME: Here.\n$end",
        ).check()
    }

    /** He copies the line with its ME from one phone to the other, and there it is somebody else. */
    @Test
    fun aboutASentenceCopiedWithItsME() {
        fun both(who: String) =
            "$MORNING# SAME: M0101\n09:06 $who: Coming.\n# PHONE: Kit, from 09:10\n# AWAY: 09:00 to 09:09\n@ Ash\n" +
                "# SAME: M0101\n09:06 $who: Coming.\n# AWAY END\n@ Ash\n09:11 Ash: Now.\n$end"
        Refused(11, both("ME"), "write the name of whoever sent it before both" to both("Ash")).check()
        assertEquals(emptyList(), rig.errors(both("Kit")))
    }

    @Test
    fun aboutACopyWithAnotherMinuteOrAnotherWord() {
        fun both(copy: String) =
            "$MORNING# SAME: M0101\n09:06 Kit: Coming.\n# PHONE: Kit, from 09:10\n# AWAY: 09:00 to 09:09\n@ Ash\n" +
                "# SAME: M0101\n$copy\n# AWAY END\n@ Ash\n09:11 Ash: Now.\n$end"
        val good = both("09:06 ME: Coming.")
        Refused(11, both("09:07 ME: Coming."), "Give both the same date and minute" to good).check()
        Refused(11, both("09:06 ME: Coming!"), "Copy the words of one over the other" to good).check()
    }

    @Test
    fun aboutAMarkWithoutItsSpace() {
        for (line in listOf("# PHONE: Kit, from 09:20", "@ Kit", "* Kit is typing…", "! 09:20 · Kit: Up?")) {
            val stuck = "$MORNING${line.replaceFirst(" ", "")}\n@ Ash\n$end"
            Refused(5, stuck, "a space behind its first sign" to "$MORNING$line\n$end").check()
        }
    }

    /** The visit brought his copy, and later his phone is there for everybody. */
    @Test
    fun aboutACopyThatIsMissingOnARoad() {
        val mark = "# SAME: M0101\n"
        val got = "${mark}09:06 Kit: Coming.\n"
        val visit =
            "# PHONE: Kit, from 09:10\n# AWAY: 09:00 to 09:09\n@ Ash\n${mark}09:06 ME: Coming.\n" +
                "# AWAY END\n@ Ash\n09:11 Ash: Now.\n"
        val later = "# PHONE: Kit, from 09:30\n@ Ash\n09:31 Ash: Where are you?\n$end"

        fun road(words: String) = "% IF SEEN | yes\n$words% END\n"
        Refused(
            15,
            "$MORNING$REPLY$got${road(visit)}$later",
            "both under the same '% IF'" to "$MORNING$REPLY${road(got)}${road(visit)}$later",
            "or neither" to "$MORNING$REPLY$got$visit# PHONE: Nana, from 09:20\n@ Ash\n09:21 Ash: Hi.\n$later",
            "from seasons/s1/e1.story:20 on" to
                "$MORNING$REPLY$got${road(visit)}${road(later.removeSuffix(end))}@ Kit\n$end",
        ).check()
    }

    private companion object {
        const val FILE = "\n=== phones.toml\n"
    }
}
