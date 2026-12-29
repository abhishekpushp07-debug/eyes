package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.model.ir.Target

// Isolated test host. Only the supplied physical choice is addressable.
class Anchors(private val current: Item.Choice) {
    val tree = this
    val resolved = this
    val apps = emptySet<String>()
    val threads = ThreadTable()

    class ThreadTable {
        val threads = emptyMap<String, Unit>()
    }

    fun choice(block: BindingBlock): Outcome<Item> =
        if (current.prompt.startsWith(block["at"].orEmpty())) Outcome.Ok(current)
        else Outcome.Err(listOf(invalid(block.ref, "Unresolved question")))

    fun at(key: String, ref: SourceRef): Outcome<Item> =
        Outcome.Err(listOf(invalid(ref, "No fixture anchor for $key")))
}
