package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.query.Selectors
import studio.kernel.AssetId
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory

/** A single revealed directory snapshot. The line loader is never called for a hidden file. */
public typealias FileSearch = Selectors.FileSearch

internal class BoundFileSearch(
    displayed: FileDirectory,
    lines: (FileDef) -> List<String>,
) : FileSearch {
    private val index = build(displayed, lines)

    override fun find(text: String): PersistentList<AssetId> = firstLines(text).keys.toPersistentList()

    override fun firstLines(text: String): PersistentMap<AssetId, Int> {
        val positions = linkedMapOf<AssetId, Int>()
        for (hit in index.query(Query(text))) {
            val address = hit.entry.location
            val line = address.seq.toInt()
            val earlier = positions[address.context]
            if (earlier == null || earlier == NAME.toInt() || (line > NAME && line < earlier)) {
                positions[address.context] = line
            }
        }
        return positions.toPersistentMap()
    }

    private fun build(
        directory: FileDirectory,
        lines: (FileDef) -> List<String>,
    ): SearchIndex<AssetId> {
        var built = SearchIndex.empty<AssetId>()
        for (file in directory.files) {
            val name = Location(file.id, NAME, SearchField.FILE_NAME)
            built = built.plus(SearchEntry(name, null), file.details.name)
            for ((index, text) in lines(file).withIndex()) {
                val line = Location(file.id, index.inc().toLong(), SearchField.DOCUMENT_LINE)
                built = built.plus(SearchEntry(line, null), text)
            }
        }
        return built
    }

    private companion object {
        const val NAME = 0L
    }
}
