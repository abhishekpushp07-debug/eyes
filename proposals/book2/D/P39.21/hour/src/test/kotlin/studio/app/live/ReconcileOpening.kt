package studio.app.live

import java.time.LocalTime
import java.time.ZoneId
import studio.app.live.ArrivalCoordinator.*
import studio.engine.director.GateControl
import studio.engine.director.GateControl.Saved
import studio.engine.director.GateControl.SetGate
import studio.services.core.access.CadenceMath
import studio.ui.hub.live.ChoiceCadence
import studio.ui.hub.live.LiveSettings.HourEdit
import studio.ui.hub.live.LiveSettings.HourJournal

/** A null reading means unknown. Only an exact key with a null wake confirms absence. */
internal data class Installation(val key: Key, val wake: Wake?)

internal interface OpeningJournal : HourJournal {
    /** Retain the earliest clock sample from both journals atomically with the authorized edit. */
    fun sampleAtEdit(key: Key, edit: HourEdit): Long?
}

/** Under the single writer. Null holds, a saved projection never grants play. */
internal fun ArrivalCoordinator.reconcileOpening(
    visit: Visit,
    edit: HourEdit,
    settings: OpeningJournal,
    cadence: ChoiceCadence,
    gate: GateControl.Journal,
    now: Long,
    zone: ZoneId,
    dayStart: LocalTime,
    read: () -> Installation?,
    replace: (Installation, Wake?) -> Boolean,
    openNow: Boolean = false,
): Saved? {
    val key = selectedKey(visit) ?: return null
    val choice = edit.after.selection
    if (choice.title != key.title || choice.occurrence != key.occurrence) return null
    if (!edit.current(settings, cadence)) return null
    val prior = gate.selected() ?: return null
    val saved = prior.current ?: return null // A spent release is terminal.
    val initial = SetGate(key.initialEnd, GateControl.Reason.NextDay)
    if (prior.initial != Saved(key.occurrence, initial) || prior.setAt != key.setAt ||
        saved.occurrence != key.occurrence || read()?.key != key) return null

    val owner = visit.owner
    val old = owner.record
    val from = CadenceMath.nextOpen(key.setAt, zone, edit.before.values.opening, dayStart)
    val to = CadenceMath.nextOpen(key.setAt, zone, edit.after.values.opening, dayStart)
    if (from <= key.setAt || to <= key.setAt || (old != null && old.nominalEnd != from && old.nominalEnd != to)) {
        return null
    }
    val cap = saved.gate ?: initial
    if (cap.reason != initial.reason || cap.untilEpochMs > key.initialEnd) return null
    // Keep the original interval in P39.05. Only this authorized edit changes the displayed opening.
    val gateSample = try {
        Math.subtractExact(cap.untilEpochMs, Math.subtractExact(key.initialEnd, key.setAt))
    } catch (_: ArithmeticException) {
        return null
    }
    val sample = settings.sampleAtEdit(key, edit) ?: return null
    if (sample > minOf(key.setAt, edit.at)) return null
    val earliest = minOf(gateSample, old?.earliest ?: key.setAt, sample, now)
    val nominal = if (owner.spent && old != null) old.nominalEnd else to
    val due = CadenceMath.effectiveEnd(key.setAt, nominal, earliest)
    val expired = edit.at >= CadenceMath.effectiveEnd(key.setAt, minOf(from, to), sample)
    val close = saved.gate == null || owner.closed || openNow || expired || now >= due
    val bound = CadenceMath.effectiveEnd(key.setAt, key.initialEnd, earliest)
    val adjusted = saved.copy(gate = if (close) null else initial.copy(untilEpochMs = bound))
    val committed = prior.copy(current = adjusted)
    fun authorized() = selectedKey(visit) == key && edit.current(settings, cadence)
    if (!authorized() || (committed != prior && !gate.replace(prior, committed))) return null
    if (gate.selected() != committed || !authorized()) return null

    if (close) {
        if (!owner.closed && !foreground(visit, openNow = true)) return null
    } else if (!owner.spent) {
        val record = old ?: return null
        if (record.nominalEnd != to || record.earliest != earliest) {
            val revised = record.copy(wake = Wake(key.title, due), nominalEnd = to, earliest = earliest)
            if (!owner.advance(revised)) return null
        }
    }
    val expected = if (close || owner.spent) null else owner.record?.wake ?: return null
    val installed = read() ?: return null
    if (installed.key != key || !authorized() || gate.selected() != committed) return null
    if (installed.wake !== expected && !replace(installed, expected)) return null
    if (read() != Installation(key, expected) || !authorized() || gate.selected() != committed) return null
    if (settings.pending() && !settings.settled(edit)) return null
    if (settings.pending() || !authorized() || gate.selected() != committed) return null
    return saved.copy(gate = if (close) null else initial.copy(untilEpochMs = due))
}
