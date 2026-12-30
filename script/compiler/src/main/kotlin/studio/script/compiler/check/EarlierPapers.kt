package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import studio.script.compiler.bind.FileEntry
import studio.script.compiler.bind.FileLink
import studio.script.compiler.bind.fileDeclarations
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.PackHeader
import studio.script.model.story.StoryTable
import studio.script.model.story.recordIn

/**
 * What he held on one evening he still has on the next, so every later pack has the pages of a document and the rows of a
 * register too. An earlier pack would give them away.
 */
internal object EarlierPapers : TableMaker {
    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val files =
            input.source
                .fileDeclarations()
                .getOrNull()
                ?.files
                .orEmpty()
        val packs = input.episodes.map { it.pack }
        for (paper in files.map(FileEntry::link).distinct().filter { it.key in setOf(DOCUMENT, REGISTER) }) {
            val home = packs.singleOrNull { paper.recordIn(it.header, it.header) in it.direction } ?: continue
            val page = home.direction.getValue(paper.recordIn(home.header, home.header))
            for (reader in packs.map { it.header }.filter { it.episode > home.header.episode }) {
                val table = StoryTable(paper.recordIn(reader, home.header), JsonObject.serializer(), picture = true)
                into.put(reader.episode, table, page)
            }
        }
    }

    private fun FileLink.recordIn(
        reader: PackHeader,
        home: PackHeader,
    ): String {
        val origin = FileOrigin(home.season, home.episode)
        return if (key == DOCUMENT) {
            FileContent.Document(value, origin, NOT_COUNTED).recordIn(reader)
        } else {
            FileContent.Log(value, origin).recordIn(reader)
        }
    }

    private const val DOCUMENT = "doc"
    private const val REGISTER = "log"
    private const val NOT_COUNTED = 0
}
