package studio.script.compiler.bind

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId

/** Call only for paper pins, with the resolved pin description and grant mode. */
internal fun <E : Any> BindingBlock.paperSources(
    description: String,
    manual: Boolean,
    lookup: (AssetId) -> E?,
    precedes: (E) -> Boolean,
): PinSourcesBinding.Read {
    val id = this["id"] ?: return PinSourcesBinding.Rejected("BIND_PIN_SOURCES_INVALID")
    return PinSourcesBinding.readPapers(
        id, description, data, manual,
        { (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content },
        lookup, precedes,
    )
}

internal fun String.isFileSelector(): Boolean = substringBefore('(').trim().equals("file", ignoreCase = true)
