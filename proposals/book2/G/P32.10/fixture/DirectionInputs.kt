package studio.script.compiler.bind

import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.SourceRef

internal class InteractionBinding(val block: BindingBlock) {
    val until: SourceRef? = null
    val onTimeout: Int? = null
    val route: String? = null
}

internal class Entry(val block: BindingBlock) {
    val assets = emptyList<String>()
    val binding get() = this
    val source get() = this
    val asset: AssetId get() = error("unexpected model")
}

internal class Overrides(val stage: Map<SourceRef, Entry>) {
    val sounds: JsonObject? = null
    val documents = emptyList<DocumentInput>()
    val choices = emptyMap<SourceRef, InteractionBinding>()
    val art = emptyMap<SourceRef, Entry>()
    val pins = emptyMap<SourceRef, Entry>()
    val models = emptyMap<SourceRef, Entry>()
}

internal class DocumentInput(val kind: String, val id: String, val block: BindingBlock)
