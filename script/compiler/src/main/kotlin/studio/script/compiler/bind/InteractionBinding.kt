package studio.script.compiler.bind

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.ResolveMode
import studio.script.model.ir.ActionGlyph
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

public data class OptionBinding(
    val overridesSay: Boolean,
    val say: String?,
    val targets: List<String>,
    val glyph: ActionGlyph? = null,
    internal val ref: SourceRef? = null,
)

@Suppress("LongParameterList")
public data class InteractionBinding(
    val item: Item.Choice,
    val present: Presentation?,
    val resolve: Resolution?,
    val options: Map<Int, OptionBinding>,
    val until: SourceRef?,
    val block: BindingBlock,
) {
    public val route: String? get() = block["route"]
    public val weight: String get() = block["weight"] ?: "normal"
    public val hints: List<String> get() = block.strings("hints")

    internal val effectMode: ResolveMode? get() = ResolveMode.entries.find { it.name == resolve?.name }

    /** The option that comes when the time is over. Where time runs, that is what it means to say [nothing]. */
    internal val onTimeout: Int?
        get() {
            val marker = marked() ?: return silent.firstOrNull().takeIf { runs }
            return item.option(marker["at"].orEmpty())
        }

    /** The options that are given by saying nothing. */
    internal val silent: List<Int>
        get() =
            options
                .filterValues { option -> option.targets.any { it.filterNot(Char::isWhitespace) == NOTHING } }
                .keys
                .sorted()

    /** A clock of its own. The time of an examination belongs to the phone in his hand. */
    internal val runs: Boolean get() = "deadline" in block.data

    private fun marked() = block.children("option").singleOrNull { it["onTimeout"] == "true" }

    public companion object {
        private const val NOTHING = "nothing()"

        public fun read(
            anchors: Anchors,
            block: BindingBlock,
        ): Outcome<InteractionBinding> =
            if (validTimeout(block)) {
                anchors.choice(block).flatMap { decode(anchors, block, it as Item.Choice) }.flatMap(::answered)
            } else {
                Outcome.Err(listOf(invalid(block.ref, "onTimeout needs one option and a deadline")))
            }

        private fun decode(
            anchors: Anchors,
            given: BindingBlock,
            item: Item.Choice,
        ): Outcome<InteractionBinding> {
            val block = given.inOneSpelling()
            val present = Presentation.entries.find { it.name.lowercase() == block["present"] }
            val resolve = Resolution.entries.find { it.name.lowercase() == block["resolve"] }
            val wrong =
                listOfNotNull(
                    "present".takeIf { present == null && it in block.data }?.to(Presentation.entries.words()),
                    "resolve".takeIf { resolve == null && it in block.data }?.to(Resolution.entries.words()),
                    "weight".takeIf { block[it] !in setOf(null, "normal", "heavy") }?.to("normal or heavy"),
                    "route".takeIf { !validRoute(anchors, block) }?.to("scene, app(id) or thread(id)"),
                ).firstOrNull()
            if (wrong != null) {
                val (key, words) = wrong
                val message = "Invalid choice: $key = \"${block[key]}\". Write $words"
                return Outcome.Err(listOf(invalid(block.ref, message)))
            }
            val until = block["until"]?.let { anchors.at(it, block.ref) }
            if (until is Outcome.Err) return until
            val end = until?.getOrNull()?.ref
            if (end != null &&
                end.line <= item.ref.line
            ) {
                return Outcome.Err(listOf(invalid(block.ref, "until must follow the choice")))
            }
            return options(item, block).map { InteractionBinding(item, present, resolve, it, end, block) }
        }

        /** Who asks to see a page can only be answered with one. */
        private fun answered(binding: InteractionBinding): Outcome<InteractionBinding> {
            val pages = (binding.present ?: Presentation.PROOF) == Presentation.PROOF
            if (binding.block["asked"] != "true" || (pages && binding.item.options.any { it.pins.isNotEmpty() })) {
                return Outcome.Ok(binding)
            }
            return Outcome.Err(
                listOf(invalid(binding.block.ref, "asked = true needs a question answered with [pin ...]")),
            )
        }

        private fun List<Enum<*>>.words(): String =
            dropLast(LAST).joinToString { it.name.lowercase() } + " or " + last().name.lowercase()

        private fun validRoute(
            anchors: Anchors,
            block: BindingBlock,
        ): Boolean {
            val route = block["route"] ?: return true
            return route == "scene" ||
                anchors.tree.apps.any { route == "app($it)" } ||
                anchors.tree.resolved.threads.threads.keys
                    .any { route == "thread($it)" }
        }

        /** Without a deadline of its own the option waits for the end of an examination, see `ExamCheck`. */
        private fun validTimeout(block: BindingBlock): Boolean =
            block.children("option").filter { it["onTimeout"] == "true" }.let {
                it.isEmpty() ||
                    it.singleOrNull() != null
            }

        private fun options(
            item: Item.Choice,
            block: BindingBlock,
        ): Outcome<Map<Int, OptionBinding>> {
            val result = mutableMapOf<Int, OptionBinding>()
            for (child in block.children("option")) {
                val start = child["at"].orEmpty()
                val index = item.option(start)
                if (index == null || index in result || start.isBlank()) {
                    val labels = item.options.joinToString { "\"${it.label}\"" }
                    val message = "Expected one unbound option starting with $start. The answers are $labels"
                    return Outcome.Err(listOf(invalid(child.ref, message, ProblemCode.BIND_OPTION_NOT_FOUND)))
                }
                when (val option = optionBinding(child, item.options[index].label)) {
                    is Outcome.Ok -> result[index] = option.value
                    is Outcome.Err -> return option
                }
            }
            return Outcome.Ok(result)
        }

        private fun optionBinding(
            child: BindingBlock,
            label: String,
        ): Outcome<OptionBinding> {
            val raw = child.data["say"] as? JsonPrimitive
            val say =
                when {
                    raw == null -> null
                    raw.isString -> raw.content
                    raw.content == "true" -> label
                    raw.content == "false" -> null
                    else -> return Outcome.Err(listOf(invalid(child.ref, "Expected say boolean or text")))
                }
            val mark = child["glyph"]
            val glyph = ActionGlyph.entries.find { it.name.equals(mark, ignoreCase = true) }
            if (mark != null && glyph == null) {
                return Outcome.Err(listOf(invalid(child.ref, "Unknown action glyph")))
            }
            return Outcome.Ok(OptionBinding(raw != null, say, child.strings("targets"), glyph, child.ref))
        }
    }
}

/** The option a row means by its first words. One that reads exactly so comes before a longer one that begins like it. */
internal fun Item.Choice.option(start: String): Int? =
    options.indices.singleOrNull { options[it].label == start }
        ?: options.indices.singleOrNull { options[it].label.startsWith(start) }

private const val LAST = 1
