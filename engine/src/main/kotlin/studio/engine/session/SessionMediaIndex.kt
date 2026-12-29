package studio.engine.session

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import studio.engine.director.RevealedWorld
import studio.engine.vm.Emit
import studio.engine.vm.MediaOrigin
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/** Only the session owner writes. Snapshots hold operation addresses, never a world or a message body. */
internal class SessionMediaIndex : SessionIndex {
    @Volatile
    private var published: Index? = null

    override fun begin(
        playback: Long,
        step: Step,
        boot: Restored?,
    ) {
        published = Index(playback, boot?.media ?: persistentHashMapOf<Int, MediaOrigin>().recordMediaOrigins(step))
    }

    override fun append(step: Step) {
        val active = published ?: return
        val next = active.addresses.recordMediaOrigins(step)
        if (next !== active.addresses) published = Index(active.playback, next)
    }

    override fun clear() {
        published = null
    }

    fun visible(
        session: TitleSession,
        thread: ThreadId,
        item: Item,
    ): MediaOrigin? {
        val snapshot = session.state.value
        val index = published ?: return null
        val director = snapshot.director
        if (snapshot.status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
        if (index.playback != snapshot.playback || director.revealed != snapshot.view.revealed) return null
        val origin = index.lookup(snapshot.view, thread, item) ?: return null
        // A restart can race a read even when all authored values and sequence numbers are identical.
        return origin.takeIf { session.state.value === snapshot && published === index }
    }

    private class Index(
        val playback: Long,
        val addresses: PersistentMap<Int, MediaOrigin>,
    ) {
        fun lookup(
            view: RevealedWorld,
            thread: ThreadId,
            item: Item,
        ): MediaOrigin? {
            if (item !is Item.Bubble || item.seq > view.revealed) return null
            val items = view.items(OpContext.InThread(thread))
            if (items.getOrNull(items.binarySearchBy(item.seq) { it.seq }) !== item) return null
            val origin = addresses[item.seq] ?: return null
            val pack = view.pack ?: return null
            if (origin.episode != view.raw.episode || origin.contentHash != pack.header.contentHash) return null
            val op = pack.ops.getOrNull(origin.operation) as? Op.Say ?: return null
            return origin.takeIf { op.from == item.from && op.body === item.body }
        }
    }
}

internal fun PersistentMap<Int, MediaOrigin>.recordMediaOrigins(step: Step): PersistentMap<Int, MediaOrigin> {
    var next = this
    for (event in step.emits) {
        if (event !is Emit.ItemAdded || event.context !is OpContext.InThread) continue
        val origin = event.mediaOrigin ?: continue
        if (origin.operation == event.pc && origin.episode == step.world.episode) {
            next = next.putting(event.item.seq, origin)
        }
    }
    return next
}
