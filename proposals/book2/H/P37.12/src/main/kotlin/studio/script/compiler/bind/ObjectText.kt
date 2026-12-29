package studio.script.compiler.bind

import studio.kernel.AssetId

/** Validate one resolved model before adding any of its region text to the index. */
internal object ObjectText {
    data class Entry(val region: String, val words: String)

    data class ResolvedPin(
        val description: String?,
        val model: ModelBindingV2,
        val baseStills: List<ModelBindingV2.Still>,
        val writingStills: Set<AssetId>,
    )

    sealed interface Result
    enum class Error : Result {
        BIND_MODEL_PIN_MISSING,
        BIND_MODEL_STATE_STILLS,
        BIND_MODEL_REGION_MISSING,
        BIND_OBJECT_TEXT_NOT_IN_SCRIPT,
    }

    class Bound(
        val pin: String,
        private val entries: List<Entry>,
        val warnMissingText: Boolean,
    ) : Result {
        fun forIndex(heldPins: Set<String>): List<Entry> = if (pin in heldPins) entries else emptyList()
    }

    fun forIndex(models: Iterable<Bound>, heldPins: Set<String>): Map<String, List<Entry>> =
        buildMap<String, MutableList<Entry>> {
            for (model in models) {
                val visible = model.forIndex(heldPins)
                if (visible.isNotEmpty()) getOrPut(model.pin) { mutableListOf() }.addAll(visible)
            }
        }

    /** Use the same inspected image table as ModelBindingV2.validate, after its checks pass. */
    fun bindResolved(
        pin: String,
        pins: Map<String, ResolvedPin>,
        images: Map<AssetId, Set<String>>,
        scriptLines: List<String>,
        entries: List<Entry>,
    ): Result {
        val resolved = pins[pin] ?: return Error.BIND_MODEL_PIN_MISSING
        val stills = resolved.model.states?.flatMap { it.stills } ?: resolved.baseStills
        if (stills.isEmpty()) return Error.BIND_MODEL_STATE_STILLS
        val regions = mutableSetOf<String>()
        var writing = false
        for (still in stills) {
            regions.addAll(images[still.asset] ?: return Error.BIND_MODEL_STATE_STILLS)
            if (still.asset in resolved.writingStills) writing = true
        }
        return bind(pin, regions, resolved.description, scriptLines, writing, entries)
    }

    fun bind(
        pin: String,
        regions: Set<String>,
        description: String?,
        scriptLines: List<String>,
        stillsCarryWriting: Boolean,
        entries: List<Entry>,
    ): Result {
        if (pin.isBlank()) return Error.BIND_MODEL_PIN_MISSING
        val checked = buildList {
            for (entry in entries) {
                val (region, words) = entry
                if (region.isBlank() || region !in regions) return Error.BIND_MODEL_REGION_MISSING
                if (words.isBlank() || words !in description.orEmpty() && scriptLines.none { words in it }) {
                    return Error.BIND_OBJECT_TEXT_NOT_IN_SCRIPT
                }
                add(entry)
            }
        }
        return Bound(pin, checked, stillsCarryWriting && checked.isEmpty())
    }
}
