package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.StoryInstant

// No file or info pages are provided by the synthetic anchor host.
class FileDeclarations(val byId: Map<AssetId, Entry>)
class Entry(val link: FileLink, val details: StoryInstant)
class FileLink(val key: String, val value: String)
class DocBinding(val kind: String, val id: String, val block: BindingBlock, val info: Layout?)
class Layout(val created: Stamp, val members: List<Member>)
class Member(val added: Stamp, val removed: Stamp)
class Stamp(val dated: Boolean, val at: StoryInstant)
object InfoPages {
    fun rows(block: BindingBlock): Set<String> = error("Unexpected info page at ${block.ref}")
}
