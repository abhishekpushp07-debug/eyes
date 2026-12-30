package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.script.compiler.check.ReadableTest.Season
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Whoever quotes a signed paper was there when it was signed, or reads along where that was. */
internal class SignedTest {
    private fun unless(raw: String) = Reach.Unless(assertNotNull(FlagExpr.parse(raw).getOrNull()))

    private val desk =
        """
        * You sit at the desk · Rask waits
        ? Write it down.
        - [ok] All of it => He folds it.
        - [ok] Half of it => He folds it.
        """

    @Test
    fun whoStandsAtTheDeskHasSeenItAndNobodyElse() {
        val season = Season(desk, "@ Rask\n10:00 Rask: So you wrote it.\n@ Runa\n10:05 Runa: I heard of a page.")
        assertEquals(Reach.Yes, season.signed("Write it", "rask", "So you"))
        assertEquals(
            Reach.No,
            season.signed("Write it", "runa", "I heard"),
            "an evening later she still has not seen it",
        )
    }

    @Test
    fun aSceneWithoutNamesAccusesNobody() {
        val script = "* You sit at a desk\n? Write it down.\n- [ok] All of it => Done.\n- [ok] Half of it => Done."
        val season = Season(script, "@ Runa\n10:05 Runa: I heard of a page.")
        assertEquals(Reach.Yes, season.signed("Write it", "runa", "I heard"))
    }

    /** That the paper is missing there is another warning. This one asks only who had it where it is. */
    @Test
    fun aRoadOnWhichHeSignedNothingDoesNotCount() {
        val refused =
            """
            * You sit at the desk · Rask waits
            ? Do you sign?
            - [ok] Yes => He nods. {SIGNS}
            - [ok] No => He nods.
            % IF SIGNS | The form
            * Rask turns the form around.
            ? Write it down.
            - [ok] All of it => He folds it.
            - [ok] Half of it => He folds it.
            % END
            @ Rask
            10:00 Rask: So you wrote it.
            @ Runa
            10:05 Runa: I heard of a page.
            """
        val left = "$desk\n@ Rask\n10:00 Rask: So you wrote it.\n@ Runa\n10:05 Runa: I heard of a page."
        val open = "[[choice]]\nat = 'Write it down.'\nresolve = \"optional\""
        for (season in listOf(Season(refused), Season(left, bind = open))) {
            assertEquals(Reach.Yes, season.signed("Write it", "rask", "So you"))
            assertEquals(Reach.No, season.signed("Write it", "runa", "I heard"))
        }
    }

    @Test
    fun whoeverReadsAlongWhereItWasSignedWasThere() {
        val script =
            """
            @ Tove
            ? Cut it?
            - [ok] Cut => Good. {CUT}
            - [ok] Leave => Fine.
            ? Write it down.
            - [ok] All of it => Sent.
            - [ok] Half of it => Sent.
            @ Rask
            10:00 Rask: So you wrote it.
            @ Runa
            10:05 Runa: I heard of a page.
            """

        fun watch(given: String) =
            "[[watch]]\nid = 'desk'\nreader = 'rask'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']\n$given\n"
        val season = Season(script, watch = watch(""))
        assertEquals(Reach.Yes, season.signed("Write it", "rask", "So you"))
        assertEquals(Reach.No, season.signed("Write it", "runa", "I heard"))
        assertEquals(
            unless("CUT"),
            Season(script, watch = watch("given = '-CUT'")).signed("Write it", "rask", "So you"),
        )
        assertEquals(Reach.No, Season(script).signed("Write it", "rask", "So you"), "nobody reads along here")
    }

    @Test
    fun whoWasSentAwayBeforeItNamesTheRoad() {
        val season =
            Season(
                """
                @ GROUP · Yard
                09:00 Tove: All here?
                ? And Rask?
                - [ok] Out with him => He is gone. {OUT}
                - [ok] Let him be => He stays.
                % IF OUT | One less
                * Tove removed Rask
                % END
                ? Write it down.
                - [ok] All of it => Sent.
                - [ok] Half of it => Sent.
                @ Rask
                10:00 Rask: So you wrote it.
                """,
            )
        assertEquals(unless("OUT"), season.signed("Write it", "rask", "So you"))
    }

    /** The first word after the signature can be about it. A page that was pushed back is no paper. */
    @Test
    fun itIsSignedWithTheAnswerThatIsTakenAndBeforeItsFirstWord() {
        val script =
            """
            @ Rask
            09:00 Rask: Sit down.
            ? Write it down.
            - [ok] All of it => Rask: "All of it, then."
            - [x] Half of it => Runa: "Half of it, then."
            """
        val season = Season(script, bind = "[[choice]]\nat = 'Write it down.'\nresolve = \"retry\"")
        assertEquals(Reach.Yes, season.signed("Write it", "rask", "All of it"))
        assertEquals(Reach.No, season.signed("Write it", "runa", "All of it"))
        assertEquals(Reach.Yes, season.signed("Write it", "runa", "Half of it"), "there is no paper to quote yet")
    }

    /** Each answer signs at its own place, and whoever stands at the one does not stand at the other. */
    @Test
    fun everyAnswerThatIsTakenSignsWhereItIsGiven() {
        val script =
            """
            * You sit at the desk · Tove holds the lamp
            ? Write it down.
            - [ok] At the window => Rask leans over it. {WINDOW}
            - [ok] At the table => Tove folds it.
            @ Rask
            10:00 Rask: So you wrote it.
            """
        assertEquals(unless("-WINDOW"), Season(script).signed("Write it", "rask", "So you"))
        assertEquals(Reach.Yes, Season(script).signed("Write it", "tove", "So you"))
    }
}
