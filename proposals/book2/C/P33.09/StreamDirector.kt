package studio.apps.stream

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Checkpoint
import studio.engine.director.RealtimeRun.Decision
import studio.engine.director.RealtimeRun.Host
import studio.engine.director.RealtimeRun.Reveal
import studio.engine.director.RealtimeRun.Snapshot

/** Serialize calls on the session writer. Own one fresh director for the lifetime of a stream opening. */
internal class StreamDirector(private var run: RealtimeRun) {
    private var active: Host? = null
    private var waiting: Checkpoint? = run.checkpoint()
    var episodeEnd: Long? = null
        private set
    val retired get() = active == null && waiting == null && episodeEnd == null

    fun sample(host: Host): Checkpoint? =
        if (host === active && run.current(host)) run.checkpoint() else null

    /** Reads also work while paused and after episode end. Equal times can belong to different owners. */
    fun projectionSample(): Checkpoint? {
        if (retired) return null
        active?.let { return sample(it) }
        return run.checkpoint().takeIf { it === waiting || episodeEnd != null }
    }

    fun current(host: Host, sample: Checkpoint) = host === active && run.current(host, sample)
    fun reveals() = if (projectionSample() == null) emptyList() else run.journal().filterIsInstance<Reveal>()

    /** The writer takes the next decision by item. Only the selected run can supply its receipt. */
    fun takeDecision(host: Host, item: Int): Decision? {
        if (host !== active || !run.current(host)) return null
        for (event in run.journal()) {
            if (event is Decision && event.item == item) return event.takeIf(host::consume)
        }
        return null
    }

    fun attach(now: Long): Host? {
        val saved = waiting ?: return null
        return run.restore(saved, now)?.also {
            waiting = null
            active = it
        }
    }

    fun pause(host: Host, now: Long): Boolean {
        if (host !== active) return false
        waiting = host.pause(now) ?: return false
        active = null
        return true
    }

    /** Only the writer can transfer a paused visit (null owner). A refused publish leaves it untouched. */
    fun replace(owner: Host?, slot: RealtimeRun.Handoff): Boolean {
        val saved = (if (owner == null) waiting else sample(owner)) ?: return false
        val transfer = object : RealtimeRun.Handoff {
            lateinit var expected: Snapshot
            override fun publish(snapshot: Snapshot): Boolean {
                expected = snapshot
                // A refused slot must never retain a live stage event or spendable decision.
                return slot.publish(snapshot.copy(
                    cues = snapshot.cues.toList(), history = snapshot.history.toList(),
                    events = snapshot.events.map {
                        when (it) {
                            is Decision -> it.copy()
                            is Reveal -> it.copy()
                        }
                    }
                ))
            }
            override fun claim(): Snapshot? {
                if (expected != slot.claim()) return null
                // Resume verified values only. The engine renews decisions, the stage needs fresh reveals too.
                return expected.copy(events = expected.events.map { if (it is Reveal) it.copy() else it })
            }
        }
        // Close both read paths before storage can re-enter. Only a definite refusal restores the old owner.
        active = null
        waiting = null
        if (!run.handoff(saved, transfer)) {
            active = owner
            if (owner == null) waiting = saved
            return false
        }
        run = RealtimeRun.resume(transfer) ?: return false
        waiting = run.checkpoint()
        return true
    }

    fun close(host: Host, now: Long): Boolean {
        if (!pause(host, now)) return false
        waiting = null
        return true
    }

    /** Only the episode host signals this. Reaching the end of a real-time span is insufficient. */
    fun finishEpisode(host: Host, now: Long): Boolean {
        if (!pause(host, now)) return false
        episodeEnd = checkNotNull(waiting).activeMs
        waiting = null
        return true
    }
}
