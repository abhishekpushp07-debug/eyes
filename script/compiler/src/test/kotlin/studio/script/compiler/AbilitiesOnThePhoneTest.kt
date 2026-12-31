package studio.script.compiler

import studio.script.compiler.report.Abilities
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * What no tool draws: a phone that changes hands, a clock that runs out, an app. The phone is Android, so its source is read
 * here as text. Each row names the place that shows the thing and the test in which it plays. [AbilitiesTest] holds the tools.
 */
internal class AbilitiesOnThePhoneTest {
    /** A row that is ready and not drawn hides a hole. One that is drawn and waits tells the writer of a fault that is none. */
    @Test
    fun aThingIsReadyWhenThePhoneShowsItAndOnlyThen() {
        val drawn = shown.filterValues { (file, words) -> words in Fixtures.read(file) }.keys
        assertEquals(emptySet(), shown.keys - drawn, "Here it was drawn. Name its new place, or give its row a phase")
        val rows = Abilities.rows.filter { it.kind in kinds && it.state == NeedState.Ready }
        val ready = rows.map { "${it.kind} ${it.name}" }.toSet() - told
        assertEquals(emptySet(), ready - drawn, "Name the place that draws it, or give its row a phase")
        assertEquals(emptySet(), drawn - ready, "The phone shows these. Set their rows in abilities.tsv to ready")
    }

    /** That a place in the source is there says little. So for whatever a note or a phone asks, a test has it played. */
    @Test
    fun aNoteThatIsReadyHasATestInWhichItPlays() {
        val asked = shown.keys.filter { it.startsWith("PHONE") || it.startsWith("NOTE") }.toSet()
        assertEquals(asked, played.keys)
        for ((row, test) in played) {
            val (file, name) = test
            assertContains(Fixtures.read(file), "fun $name()", message = "$row: $file no longer plays it")
        }
    }

    /**
     * `hand = "call"` is refused without an app of the kind `calls`, and a release refuses that app until its phase. A row that
     * is ready would lead the writer in a circle, so the two come together (P64.17).
     */
    @Test
    fun thePlacedCallWaitsForTheAppItNeeds() =
        assertEquals(Abilities.state(NeedKind.SCREEN, "calls"), Abilities.state(NeedKind.NOTE, "how.call"))

    private companion object {
        const val APP = "app/src/main/kotlin/studio/app"
        const val PHONE = "ui/phone/src/main/kotlin/studio/ui/phone"
        const val PHONE_TEST = "ui/phone/src/test/kotlin/studio/ui/phone"
        const val SAME = "script/compiler/src/main/kotlin/studio/script/compiler/lower/SameMessages.kt"
        const val REPLIES = "apps/chat/src/main/kotlin/studio/apps/chat/composer/TimedReplies.kt"
        const val PAPER = "apps/files/src/main/kotlin/studio/apps/files/EpisodeFiles.kt"
        val kinds = setOf(NeedKind.PHONE, NeedKind.NOTE, NeedKind.FILM, NeedKind.SCREEN)

        val shown =
            mapOf(
                "PHONE change" to ("$PHONE/shell/StoryPhone.kt" to "phoneInHand("),
                "PHONE away" to ("$PHONE/notify/PlaybackNotices.kt" to "cameMeanwhile("),
                "PHONE same" to (SAME to "class SameMessages("),
                "NOTE fuse" to (REPLIES to "FuseLine("),
                "NOTE silence" to (REPLIES to "LetItPass("),
                "NOTE how.search.exact" to (PAPER to "searchedPaper("),
                "NOTE realtime" to ("$PHONE/shell/StatusBar.kt" to "MinuteRing("),
                "NOTE locked" to ("$APP/book3/P58Wiring.kt" to "unlockSurface("),
                "FILM answer" to ("$APP/book3/P54Wiring.kt" to "FilmPlugin("),
                "FILM video" to ("$APP/book3/P54Wiring.kt" to "FilmSlot("),
                "SCREEN call" to ("$APP/book3/P64Wiring.kt" to "CallsPlugin("),
                "SCREEN casefile" to ("$APP/book3/P72Wiring.kt" to "CaseFilePlugin("),
                "SCREEN chat" to ("$APP/PluginWiring.kt" to "ChatPlugins.forTitle("),
                "SCREEN evidence" to ("$APP/PluginWiring.kt" to "evidenceApp("),
                "SCREEN external" to ("$APP/book3/P53Wiring.kt" to "OutsideApp("),
                "SCREEN files" to ("$APP/PluginWiring.kt" to "filesApp("),
                "SCREEN ledger" to ("$APP/PluginWiring.kt" to "LedgerPlugin.forTitle("),
                "SCREEN messages" to ("$APP/PluginWiring.kt" to "ChatPlugins.forTitle("),
                "SCREEN photos" to ("$APP/book3/P58Wiring.kt" to "photosApp("),
                "SCREEN recorder" to ("$APP/PluginWiring.kt" to "ChatPlugins.recorder("),
                "SCREEN social" to ("$APP/book3/P63Wiring.kt" to "socialApp("),
                "SCREEN stream" to ("$APP/book3/P63Wiring.kt" to "streamApp("),
            )

        val played =
            mapOf(
                "PHONE change" to
                    ("$PHONE_TEST/HandOverStoryTest.kt" to "theOtherPhoneComesUpLockedAtItsOwnHourWithOneClick"),
                "PHONE away" to ("$PHONE_TEST/HandOverStoryTest.kt" to "whatCameMeanwhileWaitsOnTheLockAndOpensIt"),
                "PHONE same" to
                    ("sim/src/test/kotlin/studio/sim/PhoneNightTest.kt" to "theOtherPhoneShowsTheWordingHeChose"),
                "NOTE fuse" to
                    (
                        "apps/chat/src/test/kotlin/studio/apps/chat/TimedRepliesTest.kt" to
                            "theClockStandsAboveTheAnswersAndOnlyWhereOneRuns"
                    ),
                "NOTE silence" to
                    (
                        "apps/chat/src/test/kotlin/studio/apps/chat/TimedRepliesTest.kt" to
                            "lettingItPassIsWhatTheClockWouldHaveDone"
                    ),
                "NOTE how.search.exact" to
                    (
                        "apps/files/src/test/kotlin/studio/apps/files/doc/SearchedPaperTest.kt" to
                            "aWordThreePagesAwayStandsOnTheScreenAndStaysWhenTheFieldIsEmptied"
                    ),
                "NOTE realtime" to ("$PHONE_TEST/DrawnClockTest.kt" to "theClockOfThePhoneWearsTheRing"),
                "NOTE locked" to
                    (
                        "surfaces/src/test/kotlin/studio/surfaces/unlock/UnlockPluginTest.kt" to
                            "`a code that the story answers leaves the glass`"
                    ),
            )

        /** Nothing of its own is drawn for these: a tool, a picture or the scene's own words stand in the place. */
        val told =
            setOf("NOTE hint", "NOTE media", "NOTE how.channel", "NOTE how.object", "NOTE how.search", "SCREEN scene")
    }
}
