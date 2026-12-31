package studio.engine.query

import studio.engine.director.RevealedWorld
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Photo
import java.util.IdentityHashMap

/** A picture that a revealed message brought. */
internal class ChatPicture(
    val asset: AssetId,
    val art: AssetRef,
    val kind: Photo.Kind,
    val thread: ThreadId,
    val message: Item.Bubble,
) {
    /** The words under it, if there are any. */
    val caption: String? get() = (message.body as? Body.Media)?.caption?.ifBlank { null }
}

/** Every picture that the messages of these conversations brought so far, in the order of each conversation. */
internal fun RevealedWorld.chatPictures(threads: Collection<ThreadId>): List<ChatPicture> {
    val pack = pack ?: return emptyList()
    val sources = pack.pictures()
    if (sources.isEmpty()) return emptyList()
    return threads.flatMap { thread ->
        items(OpContext.InThread(thread)).flatMap { row ->
            val body = (row as? Item.Bubble)?.body as? Body.Media ?: return@flatMap emptyList()
            val kind = if (body.kind == SCREENSHOT) Photo.Kind.SCREENSHOT else Photo.Kind.PHOTO
            sources[body].orEmpty().mapNotNull { art ->
                AssetId.of(art.id).getOrNull()?.let { ChatPicture(it, art, kind, thread, row) }
            }
        }
    }
}

/** A delivered message carries the very body of its operation, and the operation names the files. Equal words prove nothing. */
internal fun EpisodePack.pictures(): Map<Body, List<AssetRef>> {
    val found = IdentityHashMap<Body, List<AssetRef>>()
    for ((pc, files) in header.assetRefs.filter { it.kind == IMAGE }.groupBy { it.op }) {
        val body = (pc?.let(ops::getOrNull) as? Op.Say)?.body as? Body.Media ?: continue
        found[body] = files
    }
    return found
}

private const val IMAGE = "image"
private const val SCREENSHOT = "screenshot"
