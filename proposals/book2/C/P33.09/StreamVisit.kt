package studio.apps.stream

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Host
import studio.engine.session.*
import studio.script.model.AppId

/** Retain for one path and serialize calls on the session writer. A new path needs a fresh visit. */
internal class StreamVisit(
    private val selector: StreamSelector,
    run: RealtimeRun,
    private val awayItem: Int? = null
) {
    private val director = StreamDirector(run)
    private val notice = selector.stream.cues.first().item
    private val anchors = selector.stream.cues.map { it.item }.toSet() - notice
    private val shown = mutableMapOf<Int, StreamReveal<Long>>()
    private var latest: StreamReveal<Long>? = null
    private var issued: Pair<StreamReveal<Long>?, Int>? = null
    val opening = Opening(selector.stream.app, selector.stream.id) {
        issued?.takeIf {
            it.first === latest && director.episodeEnd == null && !director.retired &&
                it.second == director.reveals().size
        }
    }

    fun attach(now: Long) = director.attach(now)
    fun takeDecision(host: Host, item: Int) = director.takeDecision(host, item)
    fun pause(host: Host, now: Long) = director.pause(host, now)
    fun replace(owner: Host?, slot: RealtimeRun.Handoff) = director.replace(owner, slot)
    fun close(host: Host, now: Long) = director.close(host, now)
    fun finishEpisode(host: Host, now: Long) = director.finishEpisode(host, now)

    fun reveal(host: Host, item: Int, count: Int, inScene: Boolean = false): Boolean {
        if (item !in anchors || count <= 0) return false
        val sample = director.sample(host) ?: return false
        val prefix = latest
        val old = shown[item]
        // A repeated count has no new beat and must not invalidate an in-flight suffix.
        if (old != null && (count <= old.visibleBeats || inScene != old.inScene)) return false
        val event = director.reveals().firstOrNull { it.item == item } ?: return false
        val update = StreamReveal(item, count, event.activeMs, inScene)
        if (project() !is StreamProjection.Live || project(update) == StreamProjection.None) return false
        // A source lookup can re-enter the writer and replace the host, sample or visible prefix.
        if (!director.current(host, sample) || latest !== prefix) return false
        shown[item] = update
        latest = update
        return true
    }

    private fun project(update: StreamReveal<Long>? = null): StreamProjection<Long> {
        val sample = director.projectionSample() ?: return StreamProjection.None
        val prefix = latest
        val items = director.reveals().map {
            if (update != null && it.item == update.item) update
            else shown[it.item] ?: StreamReveal(it.item, if (it.item == notice) 1 else 0, it.activeMs)
        }
        val result = selector.project(StreamPrefix(items, director.episodeEnd, awayItem))
        if (latest !== prefix || director.projectionSample() !== sample) return StreamProjection.None
        return result
    }

    fun state() = project()

    fun current(): OnAir<AppId>? {
        val live = state() as? StreamProjection.Live ?: return null
        // Pause and transfer preserve both the committed beat and the append-only reveal count.
        val count = director.reveals().size
        if (issued?.first !== latest || issued?.second != count) issued = latest to count
        return OnAir(opening, live.app, live.id, live.title, live.account, live.viewers, live.caption,
            live.reactions, live.effect)
    }
}
