package studio.app

import java.util.Collections
import java.util.Random
import org.junit.Assert.assertEquals

internal enum class Interruption { KILL, FOLD, INCOMING_CALL, NETWORK_DROP }

internal enum class CheckpointKind {
    RECORDING, RINGING, DEADLINE, EVENING, PHONES_AWAY, PARTIAL_CASE, MARKED_PHRASE,
    ZOOMED_PAPER, HALF_DOWNLOAD, PENDING_PURCHASE, UPLOADING, PAUSED_CLIP, OPENING_FILM,
}

internal data class InterruptionPoint(val episode: Int?, val activity: CheckpointKind) {
    override fun toString() = "${episode ?: "mini"}/$activity"
}

internal data class InterruptionTrial(val point: InterruptionPoint, val interruption: Interruption) {
    override fun toString() = "$point/$interruption"
}

/** Sample without replacement per episode. Cycling one permutation covers each activity 3–4 times. */
internal fun interruptionTrials(): List<InterruptionTrial> {
    val pool = CheckpointKind.entries.filterNot { it == CheckpointKind.PAUSED_CLIP || it == CheckpointKind.OPENING_FILM }
        .toMutableList()
    Collections.shuffle(pool, Random(5005L))
    val points = List(40) { i -> InterruptionPoint(2 + i / 8, pool[i % pool.size]) } +
        listOf(InterruptionPoint(null, CheckpointKind.PAUSED_CLIP), InterruptionPoint(null, CheckpointKind.OPENING_FILM))
    return points.flatMap { point -> Interruption.entries.map { InterruptionTrial(point, it) } }
}

/**
 * Adapter boundary. Capture immutable player state and an ordered external record of committed
 * inputs and delivered arrivals. Never reconstruct these effects by inspecting the restored save.
 */
internal data class Observation<S>(val state: S, val effects: List<String>)

internal data class RouteTrace<S>(
    val atCut: Observation<S>,
    val whileAway: Observation<S>,
    val resumed: Observation<S>,
    val finished: Observation<S>,
    val routeHash: String,
)

internal data class RouteReference<S>(
    val stateAtCut: S,
    val effectsAtCut: List<String>,
    val effectsAtEnd: List<String>,
    val routeHash: String,
)

/** Null interruption runs a fresh, uninterrupted control, including the same scripted suffix. */
internal fun interface RouteDriver<S> {
    fun run(point: InterruptionPoint, interruption: Interruption?): RouteTrace<S>
}

internal fun <S> checkInterruption(
    trial: InterruptionTrial,
    expected: RouteReference<S>,
    driver: RouteDriver<S>,
) {
    val control = driver.run(trial.point, null)
    assertEquals("control cut state", expected.stateAtCut, control.atCut.state)
    assertEquals("control cut effects", expected.effectsAtCut, control.atCut.effects)
    assertEquals("control final effects", expected.effectsAtEnd, control.finished.effects)
    assertEquals("control route hash", expected.routeHash, control.routeHash)

    val actual = driver.run(trial.point, trial.interruption)
    assertEquals("cut", control.atCut, actual.atCut)
    assertEquals("progress during interruption", control.atCut, actual.whileAway)
    assertEquals("resume", control.atCut, actual.resumed)
    assertEquals("final effects", expected.effectsAtEnd, actual.finished.effects)
    assertEquals("final state", control.finished.state, actual.finished.state)
    assertEquals("final route hash", expected.routeHash, actual.routeHash)
}
