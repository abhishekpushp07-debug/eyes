package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.StoryDate
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.model.ir.GrantMode

public data class PinBinding(
    val pin: Item.Pin,
    val mode: GrantMode,
    val block: BindingBlock,
) {
    public val source: String? get() = block["source"]
    public val card: String? get() = block["card"]
    public val model: String? get() = block["model"]
    public val alt: String? get() = block["alt"]

    public companion object {
        private val archive = Regex("""message\(([^,]+),\s*([^,]+),\s*"(.+)"\)""")

        public fun read(
            anchors: Anchors,
            block: BindingBlock,
        ): Outcome<PinBinding> {
            val anchor = AnchorRef.Pin(PinId(block["id"].orEmpty()))
            val result = anchors.resolve(anchor, block.ref)
            val pin = result.getOrNull() as? Item.Pin ?: return Outcome.Err(result.problemsOrEmpty())
            val mode =
                GrantMode.entries.find { it.name.lowercase() == (block["grant"] ?: "auto") }
                    ?: return Outcome.Err(listOf(invalid(block.ref, "Expected auto or manual")))
            val binding = PinBinding(pin, mode, block)
            if (mode == GrantMode.MANUAL && !reachable(anchors, binding)) {
                val code = ProblemCode.BIND_PIN_SOURCE_UNREACHABLE
                return Outcome.Err(listOf(invalid(block.ref, "Source must precede this grant on every path", code)))
            }
            return Outcome.Ok(binding)
        }

        private fun reachable(
            anchors: Anchors,
            binding: PinBinding,
        ): Boolean {
            val source = binding.source ?: return false
            val pin = binding.pin
            val thread = (anchors.tree.resolved.contexts[pin.ref] as? Context.InThread)?.id?.value
            val match = archive.matchEntire(source)
            if (match != null) {
                val (name, date, prefix) = match.destructured
                if (StoryDate.parse(date).getOrNull() != null) {
                    return name == thread && pin.description.startsWith(date) && pin.description.contains("\"$prefix")
                }
            }
            if (source == "info($thread)" || source == "scene") return true
            val item = anchors.at(source, binding.block.ref).getOrNull() as? Item.Message ?: return false
            return delivered(anchors, item, pin)
        }

        private fun delivered(
            anchors: Anchors,
            item: Item.Message,
            pin: Item.Pin,
        ): Boolean {
            val from = anchors.items.indexOf(item)
            val to = anchors.items.indexOf(pin)
            return from < to &&
                anchors.episode.branches.none {
                    from in it.firstItem..it.lastItem && to !in it.firstItem..it.lastItem
                }
        }
    }
}
