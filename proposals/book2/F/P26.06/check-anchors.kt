package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId

// Isolated test host. Only the supplied physical choice is addressable.
class Anchors(private val current: Item.Choice, private val inferred: String? = null) {
    val items = listOf(current)
    val directory: Directory? = null
    val vocab = this
    val pins = PinTable()
    fun toolFor(prompt: String) = inferred.takeIf { prompt == current.prompt }
    class PinTable {
        val pins = mapOf(PinId("tag") to Unit)
    }
    val tree = this
    val resolved = this
    val apps = emptySet<AppId>()
    val threads = ThreadTable()

    class ThreadTable {
        val threads = emptyMap<ThreadId, Unit>()
    }

    fun choice(block: BindingBlock): Outcome<Item> =
        if (current.prompt.startsWith(block["at"].orEmpty())) Outcome.Ok(current)
        else Outcome.Err(listOf(invalid(block.ref, "Unresolved question")))

    fun at(key: String, ref: SourceRef): Outcome<Item> =
        Outcome.Err(listOf(invalid(ref, "No fixture anchor for $key")))
}

// No file or info pages are provided by the synthetic anchor host.
class Directory(val byId: Map<AssetId, Entry>)
class Entry(val link: FileLink, val details: StoryInstant)
class FileLink(val key: String, val value: String)
class DocBinding(val kind: String, val id: String, val block: BindingBlock, val info: Layout?)
class Layout(val created: Stamp, val members: List<Member>)
class Member(val added: Stamp, val removed: Stamp)
class Stamp(val dated: Boolean, val at: StoryInstant)
object InfoPages {
    fun rows(block: BindingBlock): Set<String> = error("Unexpected info page at ${block.ref}")
}
