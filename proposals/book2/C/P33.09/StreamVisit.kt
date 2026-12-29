package studio.apps.stream

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Host
import studio.engine.director.RealtimeRun.Reveal
import studio.engine.session.*
import studio.script.model.AppId

/** Retain for one path and serialize calls on the session writer. A new path needs a fresh visit. */
internal class StreamVisit(
    private val selector: StreamSelector,
    private var run: RealtimeRun,
    private val awayItem: Int? = null
) {
    val opening = Opening(selector.stream.app, selector.stream.id)
    private val notice = selector.stream.cues.first().item
    private val anchors = selector.stream.cues.map { it.item }.toSet() - notice
    private val shown = mutableMapOf<Int, StreamReveal<Long>>()
    private var active: Host? = null
    private var retired = false
    private var episodeEnd: Long? = null

    fun attach(now: Long): Host? {
        if (retired || episodeEnd != null) return null
        return run.restore(run.checkpoint(), now)?.also { active = it }
    }

    fun pause(host: Host, now: Long): Boolean {
        if (host !== active || host.pause(now) == null) return false
        active = null
        return true
    }

    /** One trusted atomic slot for this occurrence. Beat progress and notice identity stay with the visit. */
    fun replace(slot: RealtimeRun.Handoff): Boolean {
        if (retired || episodeEnd != null || !run.handoff(run.checkpoint(), slot)) return false
        active = null
        retired = true
        run = RealtimeRun.resume(slot) ?: return false
        retired = false
        return true
    }

    fun close(host: Host, now: Long): Boolean {
        if (!pause(host, now)) return false
        retired = true
        return true
    }

    /** Only the episode host signals this. Reaching the end of a real-time span is insufficient. */
    fun finishEpisode(host: Host, now: Long): Boolean {
        if (!pause(host, now)) return false
        episodeEnd = run.checkpoint().activeMs
        return true
    }

    fun reveal(host: Host, item: Int, count: Int, inScene: Boolean = false): Boolean {
        if (host !== active || item !in anchors || count <= 0) return false
        val old = shown[item]
        if (old != null && (count < old.visibleBeats || inScene != old.inScene)) return false
        val event = reveals().firstOrNull { it.item == item } ?: return false
        val update = StreamReveal(item, count, event.activeMs, inScene)
        if (project() !is StreamProjection.Live || project(update) == StreamProjection.None) return false
        shown[item] = update
        return true
    }

    private fun reveals() = run.journal().filterIsInstance<Reveal>()

    private fun project(update: StreamReveal<Long>? = null): StreamProjection<Long> {
        if (retired) return StreamProjection.None
        val items = reveals().map {
            if (update != null && it.item == update.item) update
            else shown[it.item] ?: StreamReveal(it.item, if (it.item == notice) 1 else 0, it.activeMs)
        }
        return selector.project(StreamPrefix(items, episodeEnd, awayItem))
    }

    fun state() = project()

    fun current(): OnAir<AppId>? {
        val live = state() as? StreamProjection.Live ?: return null
        return OnAir(opening, live.app, live.id, live.title, live.account, live.viewers, live.caption,
            live.reactions, live.effect)
    }
}
