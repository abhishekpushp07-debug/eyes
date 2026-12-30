package studio.script.compiler.bind

import org.junit.Test
import kotlin.test.assertEquals

internal class BadGroundsTest {
    @Test
    fun everyBadCaseHasItsOneProblemAtItsLine() {
        val found = bad.keys.associateWith { bad.getValue(it).faults().single() }
        assertEquals(expected, found)
    }

    private val wick = "\"Wick, with the second key\""
    private val notTarn = "\"Not Tarn, he was on the bus\""
    private val expected =
        mapOf(
            "nine papers" to "e1.bind.toml:1 This case names 9 papers, and no more than 8 fit on the table.",
            "no such ground" to "e1.bind.toml:1 lacks(3): the right case $wick has 2 grounds, counted from 1.",
            "said twice" to
                "e1.bind.toml:1 lacks(1) stands twice, on \"No key\" and \"No time\". Only the first would ever speak.",
            "a right option that lacks" to
                "e1.bind.toml:1 lacks(2) stands on a right option. A right case lacks nothing.",
            "right, but below one that lacks" to
                "e1.bind.toml:1 \"No key\" takes pin(P02) with pin(P04) before $notTarn can. Put $notTarn above it.",
            "never speaks" to
                "e1.bind.toml:1 \"No time\" can never come: whatever he lays for it, an option above it takes first.",
            "two that are right" to
                "e1.bind.toml:1 $wick and \"No time\" are both met by pin(P01) with pin(P03). " +
                "Give one of them a paper that the other does not take.",
            "a wrong one that takes the right papers" to
                "e1.bind.toml:1 $wick and \"No time\" are both met by pin(P01) with pin(P03). " +
                "Give one of them a paper that the other does not take.",
            "only one of the two is sure" to
                "e3.bind.toml:1 Ground 3 of \"The one from the workshop\" cannot be held on the road QUIET: " +
                "pin(P09) comes only on the road WICK-QUIET (e3 line 17); " +
                "pin(P11) comes after this question (e4 line 6). " +
                QUIET_FOR_EXAMPLE,
            "on one road only" to
                "e3.bind.toml:1 Ground 3 of \"The one from the workshop\" cannot be held on the road QUIET: " +
                "pin(P09) comes only on the road WICK-QUIET (e3 line 17). " +
                QUIET_FOR_EXAMPLE,
            "others said it before" to
                "e1.bind.toml:1 Ground 2 of $wick can never be held: " +
                "message(olm, \"Keep the sheet. I have to answer\") comes after this question (e1 line 31).",
            "comes later" to
                "e1.bind.toml:1 Ground 2 of $wick can never be held: pin(P05) comes after this question (e2 line 7).",
            "left lying" to
                "e1.bind.toml:1 Ground 2 of $wick can never be held: " +
                "pin(P02) is only offered, and the offer can pass (e1 line 17).",
            "not sealed" to
                "e3.bind.toml:18 grounds(*) on \"He took it for himself\" takes anything, so nobody could be wrong. " +
                "Write what the case stands on, or seal the question in book/case.toml.",
            "a sentence nobody wrote" to
                "e3.bind.toml:18 A [[choice.claim]] has to quote the script of this episode word for word.",
            "one without its sentence" to
                "e3.bind.toml:18 Either every option of this question names a sentence with against(...), or none does.",
            "not a paper" to
                "e1.bind.toml:1 text(\"Friday\") cannot be laid. " +
                "A ground takes a pin(...), a file(...) or a message(...) of the script, but no line that is only a reply.",
            "not a case" to
                "e1.bind.toml:1 Here a case has to stand, grounds(...) or lacks(...), and not pin(P02).",
            "one of the right ones stands on nothing" to
                "e1.bind.toml:1 $notTarn is right and stands on nothing, so nobody can say it.",
            "nothing right" to
                "e1.bind.toml:1 No right option of this question stands on grounds(...), so nobody can make the case.",
        )

    private companion object {
        const val FIVE = 5
    }

    private val bad: Map<String, WrittenTitle> by lazy {
        mapOf(
            "nine papers" to firstCase(SECOND_GROUND to SECOND_GROUND + messages(FIVE)),
            "no such ground" to firstCase("lacks(2)" to "lacks(3)"),
            "said twice" to firstCase("lacks(2)" to "lacks(1)"),
            "a right option that lacks" to WrittenTitle().change(FIRST_STORY, "[x] No time" to "[ok] No time"),
            "right, but below one that lacks" to WrittenTitle().change(FIRST_STORY, behindOne),
            "never speaks" to firstCase(SECOND_GROUND to "pin(P01) | pin(P02)"),
            "two that are right" to
                firstCase("lacks(2)" to "grounds(pin(P01), pin(P03) | pin(P04))", "\"lacks(1)\"" to "")
                    .change(FIRST_STORY, "[x] No time" to "[ok] No time"),
            "a wrong one that takes the right papers" to
                firstCase("lacks(2)" to "grounds(pin(P01), pin(P03) | pin(P04))"),
            "only one of the two is sure" to
                heardOnOneRoad("pin(P08) | pin(P09)" to "2 of (pin(P08) | pin(P09) | pin(P11))"),
            "on one road only" to heardOnOneRoad("pin(P08) | pin(P09)" to "pin(P09)"),
            "others said it before" to
                firstCase(SECOND_GROUND to "message(olm,08:58,\\\"Keep the sheet\\\")")
                    .change(FIRST_STORY, "Wick: Nor me." to "Wick: Keep the sheet. I have to answer upstairs.")
                    .remove(THREADS)
                    .remove(SUSPECTS),
            "comes later" to firstCase(SECOND_GROUND to "pin(P05)"),
            "left lying" to
                firstCase(
                    ON_THE_BUS to "\"grounds(pin(P04), pin(P01))\"",
                    SECOND_GROUND to "pin(P02)",
                    "\"lacks(2)\"]" to "\"lacks(2)\"]\n${offered("P02")}",
                ),
            "not sealed" to WrittenTitle().remove(SEALS),
            "a sentence nobody wrote" to
                thirdCase("(\"He took it for himself" to "(\"He gave it back"),
            "one without its sentence" to thirdCase("against(other, grounds(*))" to "grounds(pin(P07))"),
            "not a paper" to firstCase(SECOND_GROUND to "text(\\\"Friday\\\")"),
            "not a case" to firstCase("lacks(2)" to "pin(P02)"),
            "one of the right ones stands on nothing" to firstCase(ON_THE_BUS to ""),
            "nothing right" to firstCase("\"grounds(pin(P01), $SECOND_GROUND)\"" to "", ON_THE_BUS to ""),
        )
    }
}
