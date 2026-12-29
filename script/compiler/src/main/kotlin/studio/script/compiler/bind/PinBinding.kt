package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryDate
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.BranchBlock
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
            mistake(anchors, binding)?.let { return Outcome.Err(listOf(it)) }
            if (mode == GrantMode.MANUAL && !reachable(anchors, binding)) {
                val code = ProblemCode.BIND_PIN_SOURCE_UNREACHABLE
                return Outcome.Err(listOf(invalid(block.ref, "Source must precede this grant on every path", code)))
            }
            return Outcome.Ok(binding)
        }

        private fun mistake(
            anchors: Anchors,
            binding: PinBinding,
        ): Problem? {
            val source = binding.source ?: return null
            return when {
                source.startsWith("file(") && anchors.fileEntry(source) == null -> {
                    invalid(
                        binding.block.ref,
                        "Expected one declared source file",
                        ProblemCode.BIND_FILE_TARGET_MISSING,
                    )
                }

                source.startsWith("message(") && LABEL in source -> {
                    val text = "The phone shows no $LABEL] in a message, so this pin finds none. Leave it out of source"
                    invalid(binding.block.ref, text, ProblemCode.BIND_PIN_SOURCE_UNREACHABLE)
                }

                else -> {
                    null
                }
            }
        }

        private fun reachable(
            anchors: Anchors,
            binding: PinBinding,
        ): Boolean {
            val source = binding.source ?: return false
            val pin = binding.pin
            if (source.startsWith("file(")) return anchors.fileEntry(source)?.precedes(anchors, pin) == true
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
            return anchors.episode.branches.grantReachable(from, to)
        }
    }
}

private fun Anchors.fileEntry(source: String): FileEntry? {
    if (!source.endsWith(')')) return null
    val id = AssetId.of(source.removePrefix("file(").removeSuffix(")").trim()).getOrNull() ?: return null
    return directory?.byId?.get(id)
}

private fun FileEntry.precedes(
    anchors: Anchors,
    pin: Item.Pin,
): Boolean {
    if (gate == FileGate.Always) return true
    val origin = gate.episode(anchors) ?: return false
    if (origin > anchors.episode.number) return false
    val episode = anchors.tree.episodes.singleOrNull { it.number == origin } ?: return false
    val scope = Anchors(anchors.tree, episode)
    val item = gate.item(scope, pin) ?: return false
    val from = scope.items.indexOf(item)
    val to = if (origin == anchors.episode.number) scope.items.indexOf(pin) else scope.items.size
    return episode.branches.grantReachable(from, to)
}

/** A source in a conditional block is guaranteed only while granting inside that same block. */
internal fun List<BranchBlock>.grantReachable(
    from: Int,
    to: Int,
): Boolean =
    from >= FIRST_ITEM && from < to &&
        none {
            from in it.firstItem..it.lastItem && to !in it.firstItem..it.lastItem
        }

private const val FIRST_ITEM = 0
private const val LABEL = "[forwarded"

private fun FileGate.episode(anchors: Anchors): Int? =
    when (this) {
        is FileGate.Pin -> {
            anchors.tree.pins.pins[id]
                ?.episode
        }

        is FileGate.Point -> {
            episode
        }

        FileGate.Always -> {
            null
        }
    }

private fun FileGate.item(
    anchors: Anchors,
    pin: Item.Pin,
): Item? =
    when (this) {
        is FileGate.Pin -> {
            anchors.tree.pins.pins[id]
                ?.pin
        }

        is FileGate.Point -> {
            anchors.at(anchor, pin.ref).getOrNull()
        }

        FileGate.Always -> {
            null
        }
    }
