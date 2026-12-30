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
    var retired = false
        private set
    var episodeEnd: Long? = null
        private set

    fun sample(host: Host): Checkpoint? =
        if (host === active && run.current(host)) run.checkpoint() else null

    /** Reads also work while paused and after episode end. Equal times can belong to different owners. */
    fun projectionSample(): Checkpoint? {
        if (retired) return null
        active?.let { return sample(it) }
        return run.checkpoint().takeIf { it === waiting || episodeEnd != null }
    }

    fun current(host: Host, sample: Checkpoint) = host === active && run.current(host, sample)
    fun reveals() = run.journal().filterIsInstance<Reveal>()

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
                // A refused slot must never retain a receipt the still-current host could spend.
                return slot.publish(snapshot.copy(
                    cues = snapshot.cues.toList(), history = snapshot.history.toList(),
                    events = snapshot.events.map { if (it is Decision) it.copy() else it }
                ))
            }
            override fun claim() = slot.claim()?.takeIf { it == expected }
        }
        // The run suspends its active host during publish. Hide a paused projection there too.
        waiting = null
        if (!run.handoff(saved, transfer)) {
            if (owner == null) waiting = saved
            return false
        }
        active = null
        retired = true
        run = RealtimeRun.resume(transfer) ?: return false
        waiting = run.checkpoint()
        retired = false
        return true
    }

    fun close(host: Host, now: Long): Boolean {
        if (!pause(host, now)) return false
        waiting = null
        retired = true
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
