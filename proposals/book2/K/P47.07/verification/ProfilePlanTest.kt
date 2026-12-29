package studio.benchmark

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import studio.benchmark.BaselineProfileBook2.Enrollment
import studio.benchmark.BaselineProfileBook2.Journey
import studio.benchmark.BaselineProfileBook2.Mode
import studio.benchmark.BaselineProfileBook2.Reading
import studio.benchmark.BaselineProfileBook2.checkPair
import studio.benchmark.BaselineProfileBook2.trials

class ProfilePlanTest {
    private val source = Enrollment()
    private val rows = trials.map { Reading(source, it, it.mode == Mode.WITH, 1L) }

    @Test fun startupOnlyHubAndEveryBaselineJourneyPaired() {
        val expected = "HUB_WITH_SERVICES TITLE_BOOT COLD_OPEN RECEIVE REPLY SEND DAY LONG_CHAT_SCROLL " +
            "PICKER SEARCH_TYPE COMPARE LOUPE PHOTO_ROWS PHOTO_PANELS CLOCK_LANES LINKER FINAL_ANSWER " +
            "RECORDER CALL SCENE STREAM PAPER CASE_BOARD SETTINGS LANGUAGE_SWITCH"
        assertEquals(expected.split(" "), Journey.entries.map { it.name })
        assertEquals(Journey.HUB_WITH_SERVICES, BaselineProfileBook2.startup)
        assertEquals(68, trials.size)
        for (mode in Mode.entries) {
            for (journey in Journey.entries) {
                val attempts = trials.filter { it.mode == mode && it.journey == journey }.map { it.attempt }
                assertEquals(if (journey == Journey.HUB_WITH_SERVICES) (1..10).toList() else listOf(1), attempts)
            }
        }
        checkPair(source, rows.reversed())
    }

    @Test fun everyMissingRepeatedOrMixedTrialRejected() {
        for (row in rows) {
            val others = rows - row
            assertFailsWith<IllegalArgumentException> { checkPair(source, others) }
            assertFailsWith<IllegalArgumentException> { checkPair(source, rows + row) }
            assertFailsWith<IllegalArgumentException> { checkPair(source, others + row.copy(source = Enrollment())) }
        }
    }

    @Test fun requireCompiledStateAndPositiveSamplesInBothArms() {
        for (row in rows) {
            val others = rows - row
            val bad = listOf(row.copy(compiled = !row.compiled), row.copy(elapsedNs = 0), row.copy(elapsedNs = -1),
                row.copy(trial = row.trial.copy(attempt = 11)))
            for (invalid in bad) {
                assertFailsWith<IllegalArgumentException> { checkPair(source, others + invalid) }
            }
        }
    }
}
