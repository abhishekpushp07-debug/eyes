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
    alarm: () -> ArrivalCoordinator.Wake?,
    now: Long,
    intent: GateControl.OpenNow? = null,
    ownPace: () -> ArrivalCoordinator.OwnPaceState? = { null },
    reveal: () -> Unit,
): Result {
    val key = selectedKey(visit) ?: return Result.Held
    val source = observed.source
    if (source.occurrence != key.occurrence || observed.key.title.value != key.title ||
        observed.key.episode != key.episode || current() !== observed) return Result.Held
    val prior = journal.selected() ?: return Result.Held
    val original = GateControl.SetGate(key.initialEnd, GateControl.Reason.NextDay)
    if (prior.setAt != key.setAt || prior.initial != GateControl.Saved(key.occurrence, original)) return Result.Held
    val saved = prior.current ?: return Result.Held
    val gate = saved.gate
    val record = visit.owner.record
    val ready = ownPace()
    if (source.pace == Pace.Own) {
        if (ready == null || ready.edit.key != key || ready.installedFor != key ||
            ready.edit.revision !in 0 until Long.MAX_VALUE || ready.waiting || ready.alarm != null ||
            ready.posted || gate != null || !visit.owner.closed
        ) return Result.Held
    } else if (ready != null) return Result.Held
    if (record == null && gate != null) return Result.Held
    if (record != null && record.nominalEnd != key.initialEnd) return Result.Held
    if (source.gate != gate?.let { Gate(it.untilEpochMs, WaitReason.NextDay) }) return Result.Held
    // Either journal can have committed the earlier cap before a restart.
    val control = GateControl.recover(key.occurrence, journal, { now }, { start, end, sample ->
        minOf(record?.wake?.due ?: end, CadenceMath.effectiveEnd(start, end, sample))
    }, reveal) ?: return Result.Held
    val policy = AccessPolicy { now }
    val before = policy.access(observed, current) ?: return Result.Held
    if (intent != null && before !is EpisodeAccess.Waiting) return Result.Held
    if (selectedKey(visit) != key || journal.selected() != prior) return Result.Held
    val result = control.resume(saved, intent) {
        eligibleAfterClear(visit, key) {
            if (alarm() != null) return@eligibleAfterClear false
            val fresh = current() ?: return@eligibleAfterClear false
            val after = fresh.source
            after.gate == null && after.pace == source.pace && after.selection == source.selection &&
                after.revision == source.revision &&
                after.occurrence == key.occurrence && fresh.key == observed.key && fresh.pack == observed.pack &&
                fresh.completed == observed.completed && fresh.key !in fresh.completed &&
                after.handover is EpisodeHandover.Available &&
                policy.access(fresh, current) == EpisodeAccess.Ready && ownPace() == ready
        }
    }
    if (result != Result.Waiting) return result
    val adjusted = control.saved ?: return Result.Held
    val due = adjusted.gate?.untilEpochMs ?: return Result.Held
    val expected = prior.copy(current = adjusted)
    if (journal.selected() != expected || !reconcileWaiting(visit, key, due, alarm)) return Result.Held
    return if (journal.selected() == expected) Result.Waiting else Result.Held
}
