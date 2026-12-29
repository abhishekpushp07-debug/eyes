package studio.engine.search

import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.AppDef
import studio.script.model.ThreadDef

internal data class Conversation(val episode: EpisodeKey, val thread: ThreadId)

internal class AppHit(val app: AppDef, val hit: Hit<Conversation>, private val visit: Any) {
    fun belongsTo(current: Any): Boolean = visit === current
}

internal class MessageRoute(val app: AppDef, val source: PlayerPin, private val visit: Any) {
    fun belongsTo(current: Any): Boolean = visit === current
}

/** Construct once from the validated cast. Service status belongs to the peer, even for a player's reply. */
internal class AppFilter(
    apps: List<AppDef>,
    threads: List<ThreadDef>,
    serviceThreads: Set<ThreadId> = emptySet(),
) {
    private data class Host(val app: AppDef, val service: Boolean)

    private val hosts = buildMap {
        val messengers = apps.filter { it.kind == "chat" || it.kind == "messages" }.associateBy { it.id }
        for (thread in threads) {
            val app = messengers[thread.host] ?: continue
            put(thread.id, Host(app, thread.id in serviceThreads))
        }
    }

    fun view(index: SearchIndex<Conversation>, world: World): View =
        View(index, world.episode, world.inventory, world.threads)

    /** A new publication retires old gestures even when restore reuses the exact same index and world. */
    inner class View(
        private val index: SearchIndex<Conversation>,
        private val current: EpisodeKey,
        private val inventory: Inventory,
        private val threads: Map<ThreadId, ThreadState>,
    ) {
        private val visit = Any()

        fun query(request: Query<Conversation>, app: AppId? = null): List<AppHit> {
            val hits = index.query(request)
            val byText = request.terms.isNotBlank()
            return buildList(if (app == null) hits.size else 0) {
                val deferred = mutableListOf<AppHit>()
                for (hit in hits) {
                    val (episode, thread) = hit.entry.location.context
                    if (episode.episode !in 1..current.episode) continue
                    if (episode.title != current.title || episode.season != current.season) continue
                    val host = hosts[thread] ?: continue
                    if (app != null && app != host.app.id) continue
                    // Defer services within a rank, preserving the index's order for time-only queries.
                    if (deferred.isNotEmpty() && hit.rank != deferred.last().hit.rank) {
                        addAll(deferred)
                        deferred.clear()
                    }
                    val result = AppHit(host.app, hit, visit)
                    if (byText && host.service) deferred.add(result) else add(result)
                }
                addAll(deferred)
            }
        }

        fun message(hit: AppHit): MessageRoute? {
            if (!hit.belongsTo(visit)) return null
            val (room, seq, field) = hit.hit.entry.location
            if (field != SearchField.MESSAGE && field != SearchField.HISTORY) return null
            if (seq !in 0L..Int.MAX_VALUE.toLong()) return null
            return route(PlayerPin(room.thread, seq.toInt(), room.episode.episode))
        }

        fun open(pin: PlayerPin): MessageRoute? = if (pin in inventory.playerPins) route(pin) else null

        private fun route(pin: PlayerPin): MessageRoute? {
            val host = hosts[pin.thread] ?: return null
            if (pin.episode !in 1..current.episode || pin.seq < 0) return null
            val room = Conversation(current.copy(episode = pin.episode), pin.thread)
            // Inventory can be ahead of the director. Require a unique published message in this branch.
            var matches = 0
            index.candidates("", false) { row ->
                val (context, seq, field) = row.entry.location
                if (context == room && seq == pin.seq.toLong() &&
                    (field == SearchField.MESSAGE || field == SearchField.HISTORY)
                ) matches++
            }
            if (matches != 1) return null
            if (pin.episode == current.episode) {
                val item = threads[pin.thread]?.items?.singleOrNull { it.seq == pin.seq }
                if (item !is Item.Bubble) return null
            }
            return MessageRoute(host.app, pin, visit)
        }

        // SavePin and direct Submit carry no episode. Archived routes are navigation only.
        private fun live(route: MessageRoute): PlayerPin? =
            route.source.takeIf { route.belongsTo(visit) && it.episode == current.episode }

        fun save(route: MessageRoute): Input.SavePin? {
            val pin = live(route) ?: return null
            return if (pin in inventory.playerPins) null else Input.SavePin(pin.thread, pin.seq)
        }

        fun answer(route: MessageRoute, interaction: Int): Input.Submit? {
            val pin = live(route) ?: return null
            return if (pin in inventory.playerPins) Input.Submit(interaction, pin)
            else Input.Submit(interaction, pin.thread, pin.seq)
        }

        fun present(route: MessageRoute, interaction: Int): Input.Present? {
            val pin = live(route) ?: return null
            return if (pin in inventory.playerPins) Input.Present(interaction, pin) else null
        }
    }
}
