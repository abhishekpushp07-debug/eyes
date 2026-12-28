package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Synthetic JVM coverage. Device interruptions and product route hashes require an app adapter. */
@RunWith(Parameterized::class)
internal class InterruptedEverywhereTest(private val trial: InterruptionTrial) {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun preservesPositionEffectsAndRoute() {
        checkInterruption(trial, syntheticReference(trial.point), SyntheticRoute(tmp.root))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun trials() = interruptionTrials()
    }
}

internal class InterruptionMatrixTest {
    @Test
    fun containsEveryRequiredCombinationOnce() {
        val trials = interruptionTrials()
        val points = trials.map { it.point }.distinct()
        val season = points.filter { it.episode != null }
        assertEquals(168, trials.size)
        assertEquals(trials, interruptionTrials())
        assertEquals((2..6).associateWith { 8 }, season.groupingBy { it.episode }.eachCount())
        val media = setOf(CheckpointKind.OPENING_FILM, CheckpointKind.PAUSED_CLIP)
        assertEquals(media, points.filter { it.episode == null }.map { it.activity }.toSet())
        assertEquals(CheckpointKind.entries.toSet() - media, season.map { it.activity }.toSet())
        assertTrue(season.groupingBy { it.activity }.eachCount().values.all { it in 3..4 })
        for (point in points) {
            assertEquals(Interruption.entries, trials.filter { it.point == point }.map { it.interruption })
        }
    }

    // A tiny hand-written oracle keeps these negative controls independent of the synthetic engine.
    private val cut = Observation("draft", listOf("open", "arrival"))
    private val end = Observation("saved", cut.effects + "confirm")
    private val control = RouteTrace(cut, cut, cut, end, "reference")
    private val expected = RouteReference(cut.state, cut.effects, end.effects, "reference")
    private val trial = InterruptionTrial(InterruptionPoint(4, CheckpointKind.MARKED_PHRASE), Interruption.FOLD)

    private fun rejects(reason: String, altered: RouteTrace<String>, alsoInControl: Boolean = false) {
        val failure = assertThrows(AssertionError::class.java) {
            checkInterruption(trial, expected) { _, interruption ->
                if (interruption == null && !alsoInControl) control else altered
            }
        }
        assertTrue(failure.message, failure.message.orEmpty().startsWith(reason))
    }

    @Test
    fun catchesDroppedDoubledAndSubstitutedInputs() {
        for (effects in listOf(cut.effects, end.effects + "confirm", cut.effects + "open")) {
            rejects("final effects", control.copy(finished = end.copy(effects = effects)))
        }
    }

    @Test
    fun catchesReplayedArrivalEvenWithUnchangedSaveAndHash() {
        rejects("resume", control.copy(resumed = cut.copy(effects = cut.effects + "arrival")))
        rejects("final effects", control.copy(finished = end.copy(effects = end.effects + "arrival")))
    }

    @Test
    fun catchesHiddenAdvanceAndMissingDraftEvenWhenEndingMatches() {
        rejects("progress during interruption", control.copy(whileAway = cut.copy(state = "answered")))
        rejects("resume", control.copy(resumed = cut.copy(state = "empty")))
    }

    @Test
    fun checksFinalStateAndHashIndependently() {
        rejects("final state", control.copy(finished = end.copy(state = "draft")))
        rejects("final route hash", control.copy(routeHash = "other"))
    }

    @Test
    fun rejectsDefectsSharedWithTheControl() {
        rejects("control cut state", control.copy(atCut = cut.copy(state = "empty")), alsoInControl = true)
        rejects("control route hash", control.copy(routeHash = "other"), alsoInControl = true)
        rejects("control final effects", control.copy(finished = cut), alsoInControl = true)
    }
}
