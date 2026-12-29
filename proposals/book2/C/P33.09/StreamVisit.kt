package studio.apps.stream

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Host
import studio.engine.director.RealtimeRun.Reveal
import studio.engine.session.*
import studio.script.model.AppId
import studio.script.model.ir.StreamCueKind.Caption

/** Retain for one path and serialize calls on the session writer. A new path needs a fresh visit. */
internal class StreamVisit(private val selector: StreamSelector, private var run: RealtimeRun) {
    val opening = Opening(selector.stream.app, selector.stream.id)
    private val captions = selector.stream.cues.filter { it.kind == Caption }.map { it.item }.toSet()
    private val shown = mutableMapOf<Int, StreamReveal<Long>>()
    private var active: Host? = null
    private var retired = false

    fun attach(now: Long): Host? {
        if (retired) return null
        return run.restore(run.checkpoint(), now)?.also { active = it }
    }

    fun pause(host: Host, now: Long): Boolean {
        if (host !== active || host.pause(now) == null) return false
        active = null
        return true
    }

    /** One trusted atomic slot for this occurrence. Caption progress and notice identity stay with the visit. */
    fun replace(slot: RealtimeRun.Handoff): Boolean {
        if (retired || !run.handoff(run.checkpoint(), slot)) return false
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

    fun reveal(host: Host, item: Int, count: Int, inScene: Boolean = false): Boolean {
        if (host !== active || item !in captions || count < 0) return false
        val old = shown[item]
        if (old != null && (count < old.visibleBeats || inScene != old.inScene)) return false
        val event = reveals().firstOrNull { it.item == item } ?: return false
        val update = StreamReveal(item, count, event.activeMs, inScene)
        if (project() !is StreamProjection.Live || project(update) == StreamProjection.None) return false
        shown[item] = update
        return true
    }

    private fun reveals() = run.journal().filterIsInstance<Reveal>()

    private fun project(update: StreamReveal<Long>? = null) = selector.project(StreamPrefix(reveals().map {
        when {
            update != null && it.item == update.item -> update
            it.item in captions -> shown[it.item] ?: StreamReveal(it.item, 0, it.activeMs)
            it.item == selector.stream.cues.first().item -> StreamReveal(it.item, 1, it.activeMs)
            else -> StreamReveal(it.item, 0, it.activeMs)
        }
    }))

    fun current(): OnAir<AppId>? {
        if (retired) return null
        val live = project() as? StreamProjection.Live ?: return null
        return OnAir(opening, live.app, live.id, live.title, live.account, live.viewers, live.caption,
            live.reactions, live.effect)
    }
}
