package studio.script.compiler.bind

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.compiler.ast.Item
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.messageWords
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.ir.Document

/** Supply every accepted PinBinding from the same resolution. Null blocks export, as does any failed table. */
internal fun reviewBoundPapers(
    episodes: List<SeasonEpisode>,
    bindings: List<PinBinding>,
    files: Map<String, Document>,
    release: Boolean,
    shared: Set<String> = emptySet(),
    directory: FileDeclarations? = null,
): List<PinSourcesBinding.Table>? {
    val pending = mutableMapOf<PinId, PinBinding>()
    for (binding in bindings) {
        if (pending.put(binding.pin.id, binding) != null) return null
    }
    val seen = mutableSetOf<Int>()
    val batch = episodes.map { episode ->
        val ast = episode.ast ?: return null
        if (ast.number != episode.number || !seen.add(episode.number)) return null
        val pins = mutableListOf<PinSourcesBinding.Pin>()
        val vocabulary = mutableListOf<String>()
        for (item in ast.items) {
            when (item) {
                is Item.Message -> vocabulary.addAll(episode.messageWords(item))
                is Item.Pin -> {
                    val binding = pending.remove(item.id) ?: return null
                    if (binding.pin !== item || binding.block["id"] != item.id.value) return null
                    val stack = "sources" in binding.block.data
                    val source = if ("source" in binding.block.data) {
                        val value = binding.block.data["source"] as? JsonPrimitive ?: return null
                        if (!value.isString) return null
                        value.content
                    } else null
                    val fileCall = source?.substringBefore('(')?.trim().equals("file", ignoreCase = true)
                    if (stack || fileCall) {
                        // PinBinding checks scalar grants only when the prefix starts at index zero.
                        if (source != null && !source.startsWith("file(")) return null
                        val entries = if (stack) {
                            val raw = binding.block.data["sources"] as? List<*> ?: return null
                            raw.map { (it as? JsonPrimitive)?.takeIf { s -> s.isString }?.content ?: return null }
                        } else null
                        pins.add(PinSourcesBinding.parseFiles(item.id.value, item.description, source, entries)
                            ?: return null)
                    } else {
                        Transcription.split(item.description).mapTo(vocabulary) { it.text }
                    }
                }
                else -> Unit
            }
        }
        PinSourcesBinding.Episode(episode.number.toString(), pins, vocabulary)
    }
    if (pending.isNotEmpty()) return null
    if (directory == null) return PinSourcesBinding.reviewSeason(batch, files, release, shared)

    // Read only original document keys. A file ID can also be a different document's ID.
    val papers = mutableMapOf<String, Document>()
    for (episode in batch) for (pin in episode.pins) for (id in pin.sources) {
        if (id in papers) continue
        val link = directory.byId[AssetId(id)]?.link ?: return null
        if (link.key != "doc") return null
        val document = files[link.value]?.takeIf { it.id == link.value } ?: return null
        // The compiler table and sharing policy address files, not document keys.
        papers[id] = document.copy(id = id)
    }
    return PinSourcesBinding.reviewSeason(batch, papers, release, shared)
}
