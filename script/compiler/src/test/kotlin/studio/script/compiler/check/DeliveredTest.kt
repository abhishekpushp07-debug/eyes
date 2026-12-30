package studio.script.compiler.check

import studio.kernel.FlagExpr
import kotlin.test.Test
import kotlin.test.assertEquals

/** A message that came to her phone and was not opened. The writer says so with a note about its ticks. */
internal class DeliveredTest {
    /** Two grey ticks: it lies on her phone. She has it when she comes online there or answers, and not before. */
    @Test
    fun whatWasOnlyDeliveredWaitsUntilSheLooks() {
        fun season(
            ticks: String,
            then: String = "09:20 Tove: Which one?",
            watch: String = "",
        ) = ReadableTest.Season(
            "@ Tove\n09:00 Tove: Good night.\n# TICKS: $ticks\n09:05 ME: The pot is green.\n" +
                "@ Rask\n09:10 Rask: Early.\n@ Tove\n$then\n@ Rask\n09:30 Rask: Late.",
            watch = watch,
        )
        val grey = season("one, then two")
        assertEquals(Reach.No, grey.ask("The pot", "tove", "Early."))
        assertEquals(Reach.Yes, grey.ask("The pot", "tove", "Which one"), "whoever answers has read it")
        assertEquals(Reach.Yes, grey.ask("The pot", "tove", "Late."))
        assertEquals(listOf("tove e1:6"), grey.roads("The pot"))
        val twice = season("two", "09:20 Tove: Which one?\n09:21 Tove: And why?")
        assertEquals(listOf("tove e1:6"), twice.roads("The pot"), "the first look is the one that counts")
        for (seen in listOf("* Tove · online", "* Tove is typing…")) {
            val there = season("delivered", seen)
            val reach = listOf("Early.", "Late.").map { there.ask("The pot", "tove", it) }
            assertEquals(listOf(Reach.No, Reach.Yes), reach, seen)
        }
        assertEquals(Reach.No, season("two", "09:20 ME: Anybody?").ask("The pot", "tove", "Late."))
        for (blue in listOf("two, then blue", "like the ones above")) {
            assertEquals(Reach.Yes, season(blue).ask("The pot", "tove", "Early."), blue)
            assertEquals(listOf("tove e1:2"), season(blue).roads("The pot"), blue)
        }
        assertEquals(
            Reach.Yes,
            season("two", watch = WINDOW).ask("The pot", "rask", "Early."),
            "a window needs no tick",
        )
    }

    @Test
    fun anAnswerInOneBranchReadsItInThatBranch() {
        val season =
            ReadableTest.Season(
                "@ Tove\n# TICKS: two\n09:05 ME: The pot is green.\n? Ring her?\n- [ok] Ring => It rings. {RUNG}\n" +
                    "- [ok] Wait => Nothing.\n% IF RUNG | One\n09:10 Tove: I was asleep.\n% END\n@ Rask\n09:30 Rask: Late.",
            )
        assertEquals(Reach.Unless(FlagExpr.parse("-RUNG").getOrNull()), season.ask("The pot", "tove", "Late."))
        assertEquals(listOf("tove e1:4 RUNG"), season.roads("The pot"))
    }

    private companion object {
        const val WINDOW = "[[watch]]\nid = 'desk'\nreader = 'rask'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']"
    }
}
