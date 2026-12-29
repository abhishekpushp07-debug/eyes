package studio.app.live

import studio.engine.director.GateControl
import studio.engine.director.GateControl.Result
import studio.engine.session.EpisodeHandover
import studio.services.core.access.*

/** Explicit play or the waiting row's one-tap exit. Never called by an alarm or page refresh. */
internal fun ArrivalCoordinator.requestEpisode(
    visit: ArrivalCoordinator.Visit,
    observed: SelectionDelivery,
    current: () -> SelectionDelivery?,
    journal: GateControl.Journal,
    now: Long,
    intent: GateControl.OpenNow? = null,
    reveal: () -> Unit,
): Result {
    val key = selectedKey(visit) ?: return Result.Held
    val source = observed.source
    if (source.occurrence != key.occurrence || observed.key.title.value != key.title ||
        observed.key.episode != key.episode || current() !== observed) return Result.Held
    val control = GateControl.recover(key.occurrence, journal, { now }, CadenceMath::effectiveEnd, reveal)
        ?: return Result.Held
    val saved = control.saved ?: return Result.Held
    val gate = saved.gate
    if (gate != null && (gate.reason != GateControl.Reason.NextDay ||
            visit.owner.record?.wake?.due != gate.untilEpochMs)) return Result.Held
    if (source.gate != gate?.let { Gate(it.untilEpochMs, WaitReason.NextDay) }) return Result.Held
    val policy = AccessPolicy { now }
    val before = policy.access(observed, current) ?: return Result.Held
    if (intent != null && before !is EpisodeAccess.Waiting) return Result.Held
    if (selectedKey(visit) != key) return Result.Held
    return control.resume(saved, intent) {
        eligibleAfterClear(visit, key) {
            val fresh = current() ?: return@eligibleAfterClear false
            val after = fresh.source
            after.gate == null && after.selection == source.selection && after.revision == source.revision &&
                after.occurrence == key.occurrence && fresh.key == observed.key && fresh.pack == observed.pack &&
                fresh.completed == observed.completed && fresh.key !in fresh.completed &&
                after.handover is EpisodeHandover.Available &&
                policy.access(fresh, current) == EpisodeAccess.Ready
        }
    }
}
