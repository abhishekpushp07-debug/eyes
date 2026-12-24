package studio.ui.phone.lock

import androidx.compose.runtime.Immutable
import studio.engine.world.EpisodeKey
import studio.script.model.pack.TitlePack
import studio.ui.phone.notify.Arrival

private const val BLACK_MS = 1_000L
private const val HOLD_MS = 2_500L

/** Label the completed episode. Never borrow a name from another season, title or upcoming episode. */
internal fun TitlePack.continueLabel(key: EpisodeKey): String {
    val action = lexicon["episode.continue"]?.takeIf { it.isNotBlank() } ?: "Continue"
    if (key.title != manifest.id) return action
    val season = catalog.seasons.firstOrNull { it.id == key.season }
    val name =
        season
            ?.episodes
            ?.firstOrNull { it.number == key.episode }
            ?.name
            ?.takeIf { it.isNotBlank() }
    return listOfNotNull(key.episode.toString(), name, action).joinToString(" · ")
}

internal enum class EndingStage {
    READING,
    SLEEP,
    BLACK,
    WAKE,
    HELD,
    CONTINUE,
    FINISHED,
}

internal data class EndingTiming(
    val directorEndMs: Long,
    val sleepMs: Long,
    val rowDelayMs: Long,
)

/** Time starts on the frame actually displayed. A delayed frame must never shorten the final hold. */
@Immutable
internal data class EpisodeEnding<C : Any>(
    val finalLine: Arrival<C>,
    val timing: EndingTiming,
    val stage: EndingStage = EndingStage.READING,
    val enteredMs: Long = timing.directorEndMs,
) {
    val row: Arrival<C>?
        get() = finalLine.takeIf { stage == EndingStage.HELD || stage == EndingStage.CONTINUE }

    fun deadlineMs(): Long? =
        when (stage) {
            EndingStage.READING -> timing.directorEndMs
            EndingStage.SLEEP -> enteredMs + timing.sleepMs
            EndingStage.BLACK -> enteredMs + BLACK_MS
            EndingStage.WAKE -> enteredMs + timing.rowDelayMs
            EndingStage.HELD -> enteredMs + HOLD_MS
            EndingStage.CONTINUE, EndingStage.FINISHED -> null
        }

    fun advance(nowMs: Long): EndingStep<C> {
        val deadline = deadlineMs() ?: return EndingStep(this)
        if (nowMs < deadline) return EndingStep(this)
        val next =
            when (stage) {
                EndingStage.READING -> EndingStage.SLEEP
                EndingStage.SLEEP -> EndingStage.BLACK
                EndingStage.BLACK -> EndingStage.WAKE
                EndingStage.WAKE -> EndingStage.HELD
                EndingStage.HELD -> EndingStage.CONTINUE
                EndingStage.CONTINUE, EndingStage.FINISHED -> return EndingStep(this)
            }
        return EndingStep(
            state = copy(stage = next, enteredMs = nowMs),
            playSleep = next == EndingStage.SLEEP,
            playArrival = next == EndingStage.HELD,
        )
    }

    fun continueTap(): EndingStep<C> =
        if (stage == EndingStage.CONTINUE) {
            EndingStep(copy(stage = EndingStage.FINISHED), completeAndReturnToTitle = true)
        } else {
            EndingStep(this)
        }
}

internal data class EndingStep<C : Any>(
    val state: EpisodeEnding<C>,
    val playSleep: Boolean = false,
    val playArrival: Boolean = false,
    val completeAndReturnToTitle: Boolean = false,
)
