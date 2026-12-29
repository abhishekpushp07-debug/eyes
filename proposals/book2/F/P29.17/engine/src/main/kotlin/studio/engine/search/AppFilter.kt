package studio.engine.search

import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.AppDef
import studio.script.model.ThreadDef

/** Sequence numbers restart in each episode. The index spans one season and one revealed branch. */
internal data class Conversation(val episode: Int, val thread: ThreadId)

internal data class AppHit(val app: AppDef, val hit: Hit<Conversation>) {
    fun message(): MessageRoute? {
        val (context, seq, field) = hit.entry.location
        if (field != SearchField.MESSAGE && field != SearchField.HISTORY) return null
        if (seq !in 0L..Int.MAX_VALUE.toLong()) return null
        return MessageRoute(app, PlayerPin(context.thread, seq.toInt(), context.episode))
    }
}

internal data class MessageRoute(val app: AppDef, val source: PlayerPin) {
    // A direct VM input has no episode field. Never reinterpret an archived sequence in the live episode.
    fun save(episode: Int): Input.SavePin? =
        if (episode == source.episode) Input.SavePin(source.thread, source.seq) else null

    fun answer(episode: Int, interaction: Int): Input.Submit? =
        if (episode == source.episode) Input.Submit(interaction, source.thread, source.seq) else null
}

/** Construct once from the validated cast. Service status belongs to the peer, even for a player's reply. */
internal class AppFilter(
    apps: List<AppDef>,
    threads: List<ThreadDef>,
    serviceThreads: Set<ThreadId> = emptySet(),
) {
    private val hosts = buildMap {
        val messengers = apps.filter { it.kind == "chat" || it.kind == "messages" }.associateBy { it.id }
        for (thread in threads) messengers[thread.host]?.let { put(thread.id, it) }
    }
    private val services = serviceThreads.toSet()

    fun query(
        index: SearchIndex<Conversation>,
        request: Query<Conversation>,
        app: AppId? = null,
    ): List<AppHit> = buildList {
        val byText = request.terms.isNotBlank()
        val deferred = mutableListOf<AppHit>()
        for (hit in index.query(request)) {
            val thread = hit.entry.location.context.thread
            val host = hosts[thread] ?: continue
            if (app != null && app != host.id) continue
            // The index already orders by quality and recency. Defer services only within the current rank.
            if (deferred.isNotEmpty() && hit.rank != deferred.last().hit.rank) {
                addAll(deferred)
                deferred.clear()
            }
            val result = AppHit(host, hit)
            if (byText && thread in services) deferred.add(result) else add(result)
        }
        addAll(deferred)
    }

    /** The board supplies only pins held in its current revealed view. */
    fun open(pin: PlayerPin, held: Set<PlayerPin>): MessageRoute? {
        if (pin !in held) return null
        return MessageRoute(hosts[pin.thread] ?: return null, pin)
    }
}
